package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.local.PendingVisitorDao
import com.example.data.local.PendingVisitorDatabase
import com.example.data.local.PendingVisitorEntity
import com.example.data.model.PgSettings
import com.example.data.model.VisitorEntry
import com.example.data.remote.AppsScriptClient
import com.example.data.remote.OperationType
import com.example.data.remote.QrServerHealthResult
import com.example.data.remote.handleFirestoreError
import com.example.domain.IstTimeFormatter
import com.example.domain.ValidatedVisitorForm
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

data class SubmitOutcome(
    val entryId: String,
    val duplicatePrevented: Boolean = false,
    val storedInCloud: Boolean = true,
    val syncedToSheets: Boolean = false
)

class PgRepository(
    private val db: FirebaseFirestore,
    private val pendingDao: PendingVisitorDao,
    private val appsScriptClient: AppsScriptClient = AppsScriptClient(),
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        pendingDao = PendingVisitorDatabase.getInstance(context).pendingVisitorDao()
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Owner must be signed in with Google before accessing Firestore.")
    }

    fun observePendingVisitors(): Flow<List<PendingVisitorEntity>> = pendingDao.observeAll()

    fun observeSettings(userId: String): Flow<PgSettings?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user settings read." }
        val docRef = db.collection("users").document(uid)
            .collection("settings").document("config")
        val path = docRef.path
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            PgSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureDefaultSettings(userId: String, defaultEmail: String): Result<Unit> {
        var docPath = "users/$userId/settings/config"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val docRef = db.collection("users").document(uid)
                .collection("settings").document("config")
            docPath = docRef.path
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "pgName" to com.example.domain.PgQrConfig.DEFAULT_PG_NAME,
                    "ownerEmails" to defaultEmail.take(300),
                    "dailySummaryTime" to "21:00",
                    "timeZone" to IstTimeFormatter.DEFAULT_TIMEZONE_ID,
                    "dailyEmailEnabled" to true,
                    "sendSummaryWhenNoVisitors" to true,
                    "webAppUrl" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else if (snap.getString("pgName")?.trim().equals(com.example.domain.PgQrConfig.LEGACY_PLACEHOLDER_PG_NAME, ignoreCase = true)) {
                docRef.update(
                    mapOf(
                        "pgName" to com.example.domain.PgQrConfig.DEFAULT_PG_NAME,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveSettings(
        userId: String,
        pgName: String,
        ownerEmails: String,
        dailySummaryTime: String,
        timeZone: String,
        dailyEmailEnabled: Boolean,
        sendSummaryWhenNoVisitors: Boolean,
        webAppUrl: String
    ): Result<Unit> {
        var docPath = "users/$userId/settings/config"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }

            val cleanPgName = pgName.trim()
            require(cleanPgName.length in 2..100) { "PG Name must be between 2 and 100 characters." }
            val cleanEmails = ownerEmails.trim()
            require(cleanEmails.length <= 300) { "Owner emails must be 300 characters or fewer." }
            val cleanTime = dailySummaryTime.trim().ifEmpty { "21:00" }
            require(cleanTime.length in 1..20) { "Invalid summary time." }
            val cleanTz = timeZone.trim().ifEmpty { IstTimeFormatter.DEFAULT_TIMEZONE_ID }
            require(cleanTz.length in 1..50) { "Invalid timezone." }
            val cleanUrl = webAppUrl.trim()
            require(cleanUrl.length <= 500) { "Web App URL must be 500 characters or fewer." }

            val docRef = db.collection("users").document(uid)
                .collection("settings").document("config")
            docPath = docRef.path
            val exists = docRef.get().await().exists()
            if (exists) {
                docRef.update(
                    mapOf(
                        "pgName" to cleanPgName,
                        "ownerEmails" to cleanEmails,
                        "dailySummaryTime" to cleanTime,
                        "timeZone" to cleanTz,
                        "dailyEmailEnabled" to dailyEmailEnabled,
                        "sendSummaryWhenNoVisitors" to sendSummaryWhenNoVisitors,
                        "webAppUrl" to cleanUrl,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "pgName" to cleanPgName,
                        "ownerEmails" to cleanEmails,
                        "dailySummaryTime" to cleanTime,
                        "timeZone" to cleanTz,
                        "dailyEmailEnabled" to dailyEmailEnabled,
                        "sendSummaryWhenNoVisitors" to sendSummaryWhenNoVisitors,
                        "webAppUrl" to cleanUrl,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeVisitors(userId: String): Flow<List<VisitorEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user visitor list." }
        val colRef = db.collection("users").document(uid).collection("visitors")
        val path = colRef.path
        emitAll(
            colRef.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        VisitorEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.submittedAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun submitVisitorToFirestore(
        userId: String,
        form: ValidatedVisitorForm,
        requestId: String,
        channel: String = "KIOSK",
        webAppUrl: String = ""
    ): Result<SubmitOutcome> {
        var docPath = "users/$userId/visitors/$requestId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            require(requestId.length in 8..64) { "Invalid requestId." }
            val entryId = "PGV-${requestId.replace("-", "").take(8).uppercase()}"

            val docRef = db.collection("users").document(uid)
                .collection("visitors").document(requestId)
            docPath = docRef.path

            if (docRef.get().await().exists()) {
                return Result.success(
                    SubmitOutcome(
                        entryId = entryId,
                        duplicatePrevented = true,
                        storedInCloud = true
                    )
                )
            }

            // Never include "id" in Map payload because VisitorEntry uses @DocumentId; omit checkedOutAt on check-in
            val payload = mapOf(
                "userId" to uid,
                "entryId" to entryId,
                "visitorName" to form.visitorName,
                "purpose" to form.purpose,
                "residentRoom" to form.residentRoom,
                "mobileNumber" to form.mobileNumber,
                "visitorCount" to form.visitorCount,
                "vehicleNumber" to form.vehicleNumber,
                "remarks" to form.remarks,
                "submissionChannel" to channel,
                "privacyAcknowledged" to true,
                "visitStatus" to VisitorEntry.STATUS_CHECKED_IN,
                "requestId" to requestId,
                "submittedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()

            var syncedToSheets = false
            if (webAppUrl.isNotBlank()) {
                syncedToSheets = appsScriptClient.postVisitorEntry(
                    webAppUrl = webAppUrl,
                    entryId = entryId,
                    requestId = requestId,
                    visitorName = form.visitorName,
                    purpose = form.purpose,
                    residentRoom = form.residentRoom,
                    mobileNumber = form.mobileNumber,
                    visitorCount = form.visitorCount,
                    vehicleNumber = form.vehicleNumber,
                    remarks = form.remarks,
                    channel = channel
                ).isSuccess
            }

            Result.success(
                SubmitOutcome(
                    entryId = entryId,
                    duplicatePrevented = false,
                    storedInCloud = true,
                    syncedToSheets = syncedToSheets
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun checkOutVisitor(userId: String, docId: String): Result<Unit> {
        var docPath = "users/$userId/visitors/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            require(docId.isNotBlank()) { "Document ID cannot be blank." }
            val docRef = db.collection("users").document(uid)
                .collection("visitors").document(docId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "visitStatus" to VisitorEntry.STATUS_CHECKED_OUT,
                    "checkedOutAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitVisitorOfflineOrExternal(
        form: ValidatedVisitorForm,
        requestId: String,
        channel: String = "QR",
        webAppUrl: String = ""
    ): Result<SubmitOutcome> {
        return try {
            val entryId = "PGV-${requestId.replace("-", "").take(8).uppercase()}"
            var syncedToSheets = false
            if (webAppUrl.isNotBlank()) {
                val remoteResult = appsScriptClient.postVisitorEntry(
                    webAppUrl = webAppUrl,
                    entryId = entryId,
                    requestId = requestId,
                    visitorName = form.visitorName,
                    purpose = form.purpose,
                    residentRoom = form.residentRoom,
                    mobileNumber = form.mobileNumber,
                    visitorCount = form.visitorCount,
                    vehicleNumber = form.vehicleNumber,
                    remarks = form.remarks,
                    channel = channel
                )
                syncedToSheets = remoteResult.isSuccess
            }

            if (!syncedToSheets) {
                val inserted = pendingDao.insertIfAbsent(
                    PendingVisitorEntity(
                        requestId = requestId,
                        entryId = entryId,
                        visitorName = form.visitorName,
                        purpose = form.purpose,
                        residentRoom = form.residentRoom,
                        mobileNumber = form.mobileNumber,
                        visitorCount = form.visitorCount,
                        vehicleNumber = form.vehicleNumber,
                        remarks = form.remarks,
                        submissionChannel = channel
                    )
                )
                Result.success(
                    SubmitOutcome(
                        entryId = entryId,
                        duplicatePrevented = inserted == -1L,
                        storedInCloud = false,
                        syncedToSheets = false
                    )
                )
            } else {
                Result.success(
                    SubmitOutcome(
                        entryId = entryId,
                        duplicatePrevented = false,
                        storedInCloud = false,
                        syncedToSheets = true
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncPendingEntries(userId: String): Result<Int> {
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val pendingList = pendingDao.getAllOnce()
            var syncedCount = 0
            for (item in pendingList) {
                val form = ValidatedVisitorForm(
                    visitorName = item.visitorName,
                    purpose = item.purpose,
                    residentRoom = item.residentRoom,
                    mobileNumber = item.mobileNumber,
                    visitorCount = item.visitorCount,
                    vehicleNumber = item.vehicleNumber,
                    remarks = item.remarks
                )
                val res = submitVisitorToFirestore(
                    userId = uid,
                    form = form,
                    requestId = item.requestId,
                    channel = item.submissionChannel
                )
                if (res.isSuccess) {
                    pendingDao.deleteByRequestId(item.requestId)
                    syncedCount++
                }
            }
            val pendingResidents = pendingDao.getAllResidentMovementsOnce()
            for (item in pendingResidents) {
                val form = com.example.domain.ValidatedResidentMovementForm(
                    studentName = item.studentName,
                    roomNumber = item.roomNumber,
                    mobileNumber = item.mobileNumber,
                    residentId = item.residentId,
                    purpose = item.purpose,
                    timeOutIst = item.timeOutIst,
                    timeInIst = item.timeInIst,
                    expectedReturnTime = item.expectedReturnTime
                )
                val res = submitResidentMovementToFirestore(
                    userId = uid,
                    form = form,
                    requestId = item.requestId,
                    channel = item.submissionChannel
                )
                if (res.isSuccess) {
                    pendingDao.deleteResidentMovementByRequestId(item.requestId)
                    syncedCount++
                }
            }
            Result.success(syncedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observePendingResidentMovements(): Flow<List<com.example.data.local.PendingResidentMovementEntity>> =
        pendingDao.observeAllResidentMovements()

    fun observeResidentMovements(userId: String): Flow<List<com.example.data.model.ResidentMovement>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user resident movement list." }
        val colRef = db.collection("users").document(uid).collection("resident_movements")
        val path = colRef.path
        emitAll(
            colRef.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        com.example.data.model.ResidentMovement::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.submittedAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun submitResidentMovementToFirestore(
        userId: String,
        form: com.example.domain.ValidatedResidentMovementForm,
        requestId: String,
        channel: String = "QR",
        webAppUrl: String = ""
    ): Result<SubmitOutcome> {
        var docPath = "users/$userId/resident_movements/$requestId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            require(requestId.length in 8..64) { "Invalid requestId." }
            val entryId = "PGR-${requestId.replace("-", "").take(8).uppercase()}"

            val docRef = db.collection("users").document(uid)
                .collection("resident_movements").document(requestId)
            docPath = docRef.path

            if (docRef.get().await().exists()) {
                return Result.success(
                    SubmitOutcome(
                        entryId = entryId,
                        duplicatePrevented = true,
                        storedInCloud = true
                    )
                )
            }

            val payload = mapOf(
                "userId" to uid,
                "entryId" to entryId,
                "studentName" to form.studentName,
                "roomNumber" to form.roomNumber,
                "mobileNumber" to form.mobileNumber,
                "residentId" to form.residentId,
                "purpose" to form.purpose,
                "timeOutIst" to form.timeOutIst,
                "timeInIst" to form.timeInIst,
                "expectedReturnTime" to form.expectedReturnTime,
                "submissionChannel" to channel,
                "privacyAcknowledged" to true,
                "movementStatus" to com.example.data.model.ResidentMovement.STATUS_OUT,
                "requestId" to requestId,
                "submittedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()

            var syncedToSheets = false
            if (webAppUrl.isNotBlank()) {
                syncedToSheets = appsScriptClient.postResidentMovement(
                    webAppUrl = webAppUrl,
                    entryId = entryId,
                    requestId = requestId,
                    studentName = form.studentName,
                    roomNumber = form.roomNumber,
                    mobileNumber = form.mobileNumber,
                    residentId = form.residentId,
                    purpose = form.purpose,
                    timeOutIst = form.timeOutIst,
                    timeInIst = form.timeInIst,
                    expectedReturnTime = form.expectedReturnTime,
                    channel = channel
                ).isSuccess
            }

            Result.success(
                SubmitOutcome(
                    entryId = entryId,
                    duplicatePrevented = false,
                    storedInCloud = true,
                    syncedToSheets = syncedToSheets
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitResidentMovementOfflineOrExternal(
        form: com.example.domain.ValidatedResidentMovementForm,
        requestId: String,
        channel: String = "QR",
        webAppUrl: String = ""
    ): Result<SubmitOutcome> {
        return try {
            val entryId = "PGR-${requestId.replace("-", "").take(8).uppercase()}"
            var syncedToSheets = false
            if (webAppUrl.isNotBlank()) {
                val remoteResult = appsScriptClient.postResidentMovement(
                    webAppUrl = webAppUrl,
                    entryId = entryId,
                    requestId = requestId,
                    studentName = form.studentName,
                    roomNumber = form.roomNumber,
                    mobileNumber = form.mobileNumber,
                    residentId = form.residentId,
                    purpose = form.purpose,
                    timeOutIst = form.timeOutIst,
                    timeInIst = form.timeInIst,
                    expectedReturnTime = form.expectedReturnTime,
                    channel = channel
                )
                syncedToSheets = remoteResult.isSuccess
            }

            if (!syncedToSheets) {
                val inserted = pendingDao.insertResidentMovementIfAbsent(
                    com.example.data.local.PendingResidentMovementEntity(
                        requestId = requestId,
                        entryId = entryId,
                        studentName = form.studentName,
                        roomNumber = form.roomNumber,
                        mobileNumber = form.mobileNumber,
                        residentId = form.residentId,
                        purpose = form.purpose,
                        timeOutIst = form.timeOutIst,
                        timeInIst = form.timeInIst,
                        expectedReturnTime = form.expectedReturnTime,
                        submissionChannel = channel
                    )
                )
                Result.success(
                    SubmitOutcome(
                        entryId = entryId,
                        duplicatePrevented = inserted == -1L,
                        storedInCloud = false,
                        syncedToSheets = false
                    )
                )
            } else {
                Result.success(
                    SubmitOutcome(
                        entryId = entryId,
                        duplicatePrevented = false,
                        storedInCloud = false,
                        syncedToSheets = true
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markResidentReturned(
        userId: String,
        docId: String,
        timeInIst: String = IstTimeFormatter.formatInputDateTimeIst()
    ): Result<Unit> {
        var docPath = "users/$userId/resident_movements/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            require(docId.isNotBlank()) { "Document ID cannot be blank." }
            val docRef = db.collection("users").document(uid)
                .collection("resident_movements").document(docId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "movementStatus" to com.example.data.model.ResidentMovement.STATUS_RETURNED,
                    "timeInIst" to timeInIst.take(40),
                    "returnedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteResidentMovement(userId: String, docId: String): Result<Unit> {
        var docPath = "users/$userId/resident_movements/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            require(docId.isNotBlank()) { "Document ID cannot be blank." }
            val docRef = db.collection("users").document(uid)
                .collection("resident_movements").document(docId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteVisitorEntry(userId: String, docId: String): Result<Unit> {
        var docPath = "users/$userId/visitors/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            require(docId.isNotBlank()) { "Document ID cannot be blank." }
            val docRef = db.collection("users").document(uid)
                .collection("visitors").document(docId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun checkQrServerHealth(url: String): QrServerHealthResult {
        return appsScriptClient.checkQrServerHealth(url)
    }
}
