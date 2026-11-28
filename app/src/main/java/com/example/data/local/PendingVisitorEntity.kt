package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "pending_visitors")
data class PendingVisitorEntity(
    @PrimaryKey val requestId: String,
    val entryId: String,
    val visitorName: String,
    val purpose: String,
    val residentRoom: String,
    val mobileNumber: String?,
    val visitorCount: Int,
    val vehicleNumber: String?,
    val remarks: String?,
    val submissionChannel: String,
    val recordedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "pending_resident_movements")
data class PendingResidentMovementEntity(
    @PrimaryKey val requestId: String,
    val entryId: String,
    val studentName: String,
    val roomNumber: String,
    val mobileNumber: String,
    val residentId: String,
    val purpose: String,
    val timeOutIst: String,
    val timeInIst: String,
    val expectedReturnTime: String,
    val submissionChannel: String,
    val recordedAtMillis: Long = System.currentTimeMillis()
)
