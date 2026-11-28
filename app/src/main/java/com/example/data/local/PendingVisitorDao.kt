package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PendingVisitorDao {
    @Query("SELECT * FROM pending_visitors ORDER BY recordedAtMillis DESC")
    fun observeAll(): Flow<List<PendingVisitorEntity>>

    @Query("SELECT * FROM pending_visitors ORDER BY recordedAtMillis ASC")
    suspend fun getAllOnce(): List<PendingVisitorEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(entity: PendingVisitorEntity): Long

    @Query("DELETE FROM pending_visitors WHERE requestId = :requestId")
    suspend fun deleteByRequestId(requestId: String)

    @Query("SELECT * FROM pending_resident_movements ORDER BY recordedAtMillis DESC")
    fun observeAllResidentMovements(): Flow<List<PendingResidentMovementEntity>>

    @Query("SELECT * FROM pending_resident_movements ORDER BY recordedAtMillis ASC")
    suspend fun getAllResidentMovementsOnce(): List<PendingResidentMovementEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertResidentMovementIfAbsent(entity: PendingResidentMovementEntity): Long

    @Query("DELETE FROM pending_resident_movements WHERE requestId = :requestId")
    suspend fun deleteResidentMovementByRequestId(requestId: String)
}
