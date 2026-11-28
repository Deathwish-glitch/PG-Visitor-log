package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppPreferences
import com.example.data.model.DashboardMetrics
import com.example.data.model.PgSettings
import com.example.data.model.PurposeStat
import com.example.data.model.ResidentMovement
import com.example.data.model.VisitorEntry
import com.example.data.remote.QrServerHealthResult
import com.example.data.repository.PgRepository
import com.example.domain.DailyReportFormatter
import com.example.domain.DailySummaryReport
import com.example.domain.IstTimeFormatter
import com.example.domain.PgQrConfig
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class DateFilter(val label: String) {
    ALL("All Time"),
    TODAY("Today"),
    THIS_MONTH("This Month")
}

enum class StatusFilter(val label: String) {
    ALL("All Status"),
    CHECKED_IN("Checked In"),
    CHECKED_OUT("Checked Out")
}

sealed interface QrServerCheckUi {
    data object Checking : QrServerCheckUi
    data class Complete(val result: QrServerHealthResult) : QrServerCheckUi
}

class AdminDashboardViewModel(
    private val repository: PgRepository,
    private val preferences: AppPreferences,
    private val currentUserId: String,
    private val ownerEmail: String
) : ViewModel() {

    private companion object {
        const val TAG = "AdminDashboardVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _purposeFilter = MutableStateFlow<String?>(null)
    val purposeFilter: StateFlow<String?> = _purposeFilter.asStateFlow()

    private val _dateFilter = MutableStateFlow(DateFilter.ALL)
    val dateFilter: StateFlow<DateFilter> = _dateFilter.asStateFlow()

    private val _statusFilter = MutableStateFlow(StatusFilter.ALL)
    val statusFilter: StateFlow<StatusFilter> = _statusFilter.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isSavingSettings = MutableStateFlow(false)
    val isSavingSettings: StateFlow<Boolean> = _isSavingSettings.asStateFlow()

    private val _isSyncingPending = MutableStateFlow(false)
    val isSyncingPending: StateFlow<Boolean> = _isSyncingPending.asStateFlow()

    private val _qrServerHealth = MutableStateFlow<QrServerCheckUi>(QrServerCheckUi.Checking)
    val qrServerHealth: StateFlow<QrServerCheckUi> = _qrServerHealth.asStateFlow()

    val settingsState: StateFlow<UiState<PgSettings>> = repository.observeSettings(currentUserId)
        .map<PgSettings?, UiState<PgSettings>> { loaded ->
            val effective = loaded ?: PgSettings(
                userId = currentUserId,
                pgName = PgQrConfig.DEFAULT_PG_NAME,
                ownerEmails = ownerEmail,
                dailySummaryTime = "21:00",
                timeZone = IstTimeFormatter.DEFAULT_TIMEZONE_ID,
                dailyEmailEnabled = true,
                sendSummaryWhenNoVisitors = true,
                webAppUrl = ""
            )
            preferences.updateCachedSettings(effective.pgName, effective.webAppUrl)
            UiState.Success(effective)
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing PG settings", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load PG settings"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val visitorsState: StateFlow<UiState<List<VisitorEntry>>> = repository.observeVisitors(currentUserId)
        .map<List<VisitorEntry>, UiState<List<VisitorEntry>>> { entries ->
            UiState.Success(entries)
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing visitor entries", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load visitor entries"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val residentMovementsState: StateFlow<UiState<List<ResidentMovement>>> =
        repository.observeResidentMovements(currentUserId)
            .map<List<ResidentMovement>, UiState<List<ResidentMovement>>> { entries ->
                UiState.Success(entries)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing resident movements", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load resident movements"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val pendingCount: StateFlow<Int> = combine(
        repository.observePendingVisitors(),
        repository.observePendingResidentMovements()
    ) { pendingVisitors, pendingMovements ->
        pendingVisitors.size + pendingMovements.size
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = 0
    )

    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(
        visitorsState,
        residentMovementsState,
        settingsState
    ) { visState, resState, setState ->
        val entries = (visState as? UiState.Success)?.data ?: emptyList()
        val movements = (resState as? UiState.Success)?.data ?: emptyList()
        val tzId = (setState as? UiState.Success)?.data?.timeZone?.ifBlank {
            IstTimeFormatter.DEFAULT_TIMEZONE_ID
        } ?: IstTimeFormatter.DEFAULT_TIMEZONE_ID

        val todayList = entries.filter { IstTimeFormatter.isTodayIst(it.submittedAt, tzId) }
        val monthList = entries.filter { IstTimeFormatter.isThisMonthIst(it.submittedAt, tzId) }

        val todayCheckedIn = todayList.count { it.visitStatus != VisitorEntry.STATUS_CHECKED_OUT }
        val todayCheckedOut = todayList.count { it.visitStatus == VisitorEntry.STATUS_CHECKED_OUT }

        val todayMovements = movements.filter { IstTimeFormatter.isTodayIst(it.submittedAt, tzId) }
        val todayResidentsOut = todayMovements.count { it.movementStatus != ResidentMovement.STATUS_RETURNED }
        val todayResidentsReturned = todayMovements.count { it.movementStatus == ResidentMovement.STATUS_RETURNED }

        val totalEntries = entries.size.coerceAtLeast(1)
        val grouped = entries.groupBy { it.purpose }
            .map { (purpose, list) ->
                PurposeStat(
                    purpose = purpose,
                    registrationCount = list.size,
                    visitorCount = list.sumOf { it.visitorCount.toInt() },
                    percentage = (list.size.toFloat() / totalEntries.toFloat()) * 100f
                )
            }
            .sortedByDescending { it.registrationCount }

        DashboardMetrics(
            todayRegistrations = todayList.size,
            todayVisitors = todayList.sumOf { it.visitorCount.toInt() },
            monthRegistrations = monthList.size,
            monthVisitors = monthList.sumOf { it.visitorCount.toInt() },
            todayCheckedInCount = todayCheckedIn,
            todayCheckedOutCount = todayCheckedOut,
            todayResidentsOutCount = todayResidentsOut,
            todayResidentsReturnedCount = todayResidentsReturned,
            purposeBreakdown = grouped,
            recentEntries = entries.take(10),
            recentResidentMovements = movements.take(10)
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = DashboardMetrics()
    )

    private val filterCriteria = combine(
        _searchQuery,
        _purposeFilter,
        _dateFilter,
        _statusFilter
    ) { query, purpose, dateFilter, statusFilter ->
        QuadFilterCriteria(query, purpose, dateFilter, statusFilter)
    }

    val filteredVisitors: StateFlow<List<VisitorEntry>> = combine(
        visitorsState,
        settingsState,
        filterCriteria
    ) { visState, setState, criteria ->
        val entries = (visState as? UiState.Success)?.data ?: emptyList()
        val tzId = (setState as? UiState.Success)?.data?.timeZone?.ifBlank {
            IstTimeFormatter.DEFAULT_TIMEZONE_ID
        } ?: IstTimeFormatter.DEFAULT_TIMEZONE_ID

        val trimmedQuery = criteria.query.trim().lowercase()
        entries.filter { entry ->
            val matchesQuery = trimmedQuery.isEmpty() ||
                entry.visitorName.lowercase().contains(trimmedQuery) ||
                entry.residentRoom.lowercase().contains(trimmedQuery) ||
                entry.entryId.lowercase().contains(trimmedQuery) ||
                (entry.mobileNumber?.contains(trimmedQuery) == true) ||
                (entry.vehicleNumber?.lowercase()?.contains(trimmedQuery) == true)

            val matchesPurpose = criteria.purpose == null || entry.purpose == criteria.purpose

            val matchesDate = when (criteria.dateFilter) {
                DateFilter.ALL -> true
                DateFilter.TODAY -> IstTimeFormatter.isTodayIst(entry.submittedAt, tzId)
                DateFilter.THIS_MONTH -> IstTimeFormatter.isThisMonthIst(entry.submittedAt, tzId)
            }

            val matchesStatus = when (criteria.statusFilter) {
                StatusFilter.ALL -> true
                StatusFilter.CHECKED_IN -> entry.visitStatus != VisitorEntry.STATUS_CHECKED_OUT
                StatusFilter.CHECKED_OUT -> entry.visitStatus == VisitorEntry.STATUS_CHECKED_OUT
            }

            matchesQuery && matchesPurpose && matchesDate && matchesStatus
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    private data class QuadFilterCriteria(
        val query: String,
        val purpose: String?,
        val dateFilter: DateFilter,
        val statusFilter: StatusFilter
    )

    init {
        viewModelScope.launch {
            repository.ensureDefaultSettings(currentUserId, ownerEmail)
            syncPendingEntries()
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updatePurposeFilter(purpose: String?) {
        _purposeFilter.value = purpose
    }

    fun updateDateFilter(filter: DateFilter) {
        _dateFilter.value = filter
    }

    fun updateStatusFilter(filter: StatusFilter) {
        _statusFilter.value = filter
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun syncPendingEntries() {
        if (_isSyncingPending.value) return
        viewModelScope.launch {
            _isSyncingPending.value = true
            val res = repository.syncPendingEntries(currentUserId)
            res.onSuccess { count ->
                if (count > 0) {
                    _statusMessage.value = "Synced $count offline ${if (count == 1) "entry" else "entries"} to cloud."
                }
            }.onFailure { err ->
                _statusMessage.value = "Pending sync paused: ${err.localizedMessage ?: "Check connection"}"
            }
            _isSyncingPending.value = false
        }
    }

    fun saveSettings(
        pgName: String,
        ownerEmails: String,
        dailySummaryTime: String,
        timeZone: String,
        dailyEmailEnabled: Boolean,
        sendSummaryWhenNoVisitors: Boolean,
        webAppUrl: String
    ) {
        if (_isSavingSettings.value) return
        viewModelScope.launch {
            _isSavingSettings.value = true
            val result = repository.saveSettings(
                userId = currentUserId,
                pgName = pgName,
                ownerEmails = ownerEmails,
                dailySummaryTime = dailySummaryTime,
                timeZone = timeZone,
                dailyEmailEnabled = dailyEmailEnabled,
                sendSummaryWhenNoVisitors = sendSummaryWhenNoVisitors,
                webAppUrl = webAppUrl
            )
            result.fold(
                onSuccess = {
                    preferences.updateCachedSettings(pgName.trim(), webAppUrl.trim())
                    _statusMessage.value = "Settings saved successfully."
                },
                onFailure = { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to save settings."
                }
            )
            _isSavingSettings.value = false
        }
    }

    fun checkOutVisitor(docId: String) {
        viewModelScope.launch {
            repository.checkOutVisitor(currentUserId, docId).fold(
                onSuccess = { _statusMessage.value = "Visitor checked out." },
                onFailure = { err -> _statusMessage.value = err.localizedMessage ?: "Unable to check out visitor." }
            )
        }
    }

    fun markResidentReturned(docId: String) {
        val tzId = (settingsState.value as? UiState.Success)?.data?.timeZone
            ?: IstTimeFormatter.DEFAULT_TIMEZONE_ID
        val returnIst = IstTimeFormatter.formatInputDateTimeIst(tzId = tzId)
        viewModelScope.launch {
            repository.markResidentReturned(currentUserId, docId, returnIst).fold(
                onSuccess = { _statusMessage.value = "Resident marked returned ($returnIst)." },
                onFailure = { err -> _statusMessage.value = err.localizedMessage ?: "Unable to update resident return." }
            )
        }
    }

    fun deleteResidentMovement(docId: String) {
        viewModelScope.launch {
            repository.deleteResidentMovement(currentUserId, docId).fold(
                onSuccess = { _statusMessage.value = "Resident log removed." },
                onFailure = { err -> _statusMessage.value = err.localizedMessage ?: "Unable to delete resident log." }
            )
        }
    }

    fun deleteEntry(docId: String) {
        viewModelScope.launch {
            repository.deleteVisitorEntry(currentUserId, docId).fold(
                onSuccess = { _statusMessage.value = "Entry removed." },
                onFailure = { err -> _statusMessage.value = err.localizedMessage ?: "Unable to delete entry." }
            )
        }
    }

    fun buildDailySummaryReport(): DailySummaryReport {
        val settings = (settingsState.value as? UiState.Success)?.data ?: PgSettings(
            userId = currentUserId,
            pgName = PgQrConfig.DEFAULT_PG_NAME,
            ownerEmails = ownerEmail
        )
        val entries = (visitorsState.value as? UiState.Success)?.data ?: emptyList()
        return DailyReportFormatter.buildTodayReport(settings, entries)
    }

    fun isValidExternalWebUrl(url: String): Boolean = PgQrConfig.isValidPublicHttpsUrl(url)

    fun hasConfiguredWebPortal(settings: PgSettings? = (settingsState.value as? UiState.Success)?.data): Boolean {
        return PgQrConfig.isValidPublicHttpsUrl(settings?.webAppUrl)
    }

    fun saveWebAppUrl(webAppUrl: String) {
        val current = (settingsState.value as? UiState.Success)?.data ?: PgSettings(
            userId = currentUserId,
            pgName = PgQrConfig.DEFAULT_PG_NAME,
            ownerEmails = ownerEmail
        )
        val trimmed = webAppUrl.trim()
        if (trimmed.isNotEmpty() && !PgQrConfig.isValidPublicHttpsUrl(trimmed)) {
            _statusMessage.value = "Enter a valid public https:// Web App or Form URL."
            return
        }
        saveSettings(
            pgName = current.pgName,
            ownerEmails = current.ownerEmails,
            dailySummaryTime = current.dailySummaryTime,
            timeZone = current.timeZone,
            dailyEmailEnabled = current.dailyEmailEnabled,
            sendSummaryWhenNoVisitors = current.sendSummaryWhenNoVisitors,
            webAppUrl = trimmed
        )
    }

    fun resolveQrTargetUrl(): String {
        val settings = (settingsState.value as? UiState.Success)?.data
        return PgQrConfig.resolveCanonicalQrUrl(settings?.webAppUrl)
    }

    fun verifyQrServerHealth(url: String = resolveQrTargetUrl()) {
        viewModelScope.launch {
            _qrServerHealth.value = QrServerCheckUi.Checking
            val result = repository.checkQrServerHealth(url)
            _qrServerHealth.value = QrServerCheckUi.Complete(result)
        }
    }
}
