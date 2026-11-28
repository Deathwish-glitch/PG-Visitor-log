package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class PgSettings(
    val userId: String = "",
    val pgName: String = "Shri Ganesh Boys PG",
    val ownerEmails: String = "",
    val dailySummaryTime: String = "21:00",
    val timeZone: String = "Asia/Kolkata",
    val dailyEmailEnabled: Boolean = true,
    val sendSummaryWhenNoVisitors: Boolean = true,
    val webAppUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VisitorEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val entryId: String = "",
    val visitorName: String = "",
    val purpose: String = "",
    val residentRoom: String = "",
    val mobileNumber: String? = null,
    val visitorCount: Long = 1L,
    val vehicleNumber: String? = null,
    val remarks: String? = null,
    val submissionChannel: String = "KIOSK",
    val privacyAcknowledged: Boolean = true,
    val visitStatus: String = STATUS_CHECKED_IN,
    val requestId: String = "",
    @ServerTimestamp val submittedAt: Timestamp? = null,
    val checkedOutAt: Timestamp? = null
) {
    companion object {
        const val STATUS_CHECKED_IN = "CHECKED_IN"
        const val STATUS_CHECKED_OUT = "CHECKED_OUT"
    }
}

@Keep
@IgnoreExtraProperties
data class ResidentMovement(
    @DocumentId val id: String = "",
    val userId: String = "",
    val entryId: String = "",
    val studentName: String = "",
    val roomNumber: String = "",
    val mobileNumber: String = "",
    val residentId: String = "",
    val purpose: String = "",
    val timeOutIst: String = "",
    val timeInIst: String = "",
    val expectedReturnTime: String = "",
    val submissionChannel: String = "QR",
    val privacyAcknowledged: Boolean = true,
    val movementStatus: String = STATUS_OUT,
    val requestId: String = "",
    @ServerTimestamp val submittedAt: Timestamp? = null,
    val returnedAt: Timestamp? = null
) {
    companion object {
        const val STATUS_OUT = "OUT"
        const val STATUS_RETURNED = "RETURNED"
    }
}

data class PurposeStat(
    val purpose: String,
    val registrationCount: Int,
    val visitorCount: Int,
    val percentage: Float
)

data class DashboardMetrics(
    val todayRegistrations: Int = 0,
    val todayVisitors: Int = 0,
    val monthRegistrations: Int = 0,
    val monthVisitors: Int = 0,
    val todayCheckedInCount: Int = 0,
    val todayCheckedOutCount: Int = 0,
    val todayResidentsOutCount: Int = 0,
    val todayResidentsReturnedCount: Int = 0,
    val purposeBreakdown: List<PurposeStat> = emptyList(),
    val recentEntries: List<VisitorEntry> = emptyList(),
    val recentResidentMovements: List<ResidentMovement> = emptyList()
)
