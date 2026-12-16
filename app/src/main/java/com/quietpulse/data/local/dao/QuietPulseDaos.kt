package com.quietpulse.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.quietpulse.data.local.entity.BatchScheduleEntity
import com.quietpulse.data.local.entity.BatchedNotificationEntity
import com.quietpulse.data.local.entity.NotificationLogEntity
import com.quietpulse.data.local.entity.RuleEntity
import com.quietpulse.data.local.entity.SnoozedNotificationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RuleDao {
    @Query("SELECT * FROM rules ORDER BY priority ASC, id ASC")
    fun observeAllRules(): Flow<List<RuleEntity>>

    @Query("SELECT * FROM rules WHERE enabled = 1 ORDER BY priority ASC, id ASC")
    suspend fun getEnabledRulesOrdered(): List<RuleEntity>

    @Query("SELECT * FROM rules ORDER BY priority ASC, id ASC")
    suspend fun getAllRulesOrdered(): List<RuleEntity>

    @Query("SELECT COALESCE(MAX(priority), -1) + 1 FROM rules")
    suspend fun getNextPriority(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRule(rule: RuleEntity): Long

    @Update
    suspend fun updateRule(rule: RuleEntity)

    @Update
    suspend fun updateRules(rules: List<RuleEntity>)

    @Delete
    suspend fun deleteRule(rule: RuleEntity)
}

@Dao
interface NotificationLogDao {
    @Query("SELECT * FROM notification_logs ORDER BY receivedAtMillis DESC LIMIT 150")
    fun observeRecentLogs(): Flow<List<NotificationLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: NotificationLogEntity): Long

    @Query("DELETE FROM notification_logs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM notification_logs WHERE isSeedData = 1")
    suspend fun deleteSeedLogs()

    @Query("SELECT COUNT(*) FROM notification_logs")
    suspend fun countLogs(): Int
}

@Dao
interface SnoozedNotificationDao {
    @Query("SELECT * FROM snoozed_notifications ORDER BY wakeUpAtMillis ASC")
    fun observeAllSnoozed(): Flow<List<SnoozedNotificationEntity>>

    @Query("SELECT * FROM snoozed_notifications ORDER BY wakeUpAtMillis ASC")
    suspend fun getAllSnoozed(): List<SnoozedNotificationEntity>

    @Query("SELECT * FROM snoozed_notifications WHERE id = :id")
    suspend fun getById(id: Long): SnoozedNotificationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnoozed(item: SnoozedNotificationEntity): Long

    @Query("DELETE FROM snoozed_notifications WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM snoozed_notifications WHERE isSeedData = 1")
    suspend fun deleteSeedSnoozed()
}

@Dao
interface BatchScheduleDao {
    @Query("SELECT * FROM batch_schedules ORDER BY hourOfDay ASC, minute ASC")
    fun observeSchedules(): Flow<List<BatchScheduleEntity>>

    @Query("SELECT * FROM batch_schedules WHERE enabled = 1 ORDER BY hourOfDay ASC, minute ASC")
    suspend fun getEnabledSchedules(): List<BatchScheduleEntity>

    @Query("SELECT * FROM batch_schedules WHERE id = :id")
    suspend fun getById(id: Long): BatchScheduleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSchedule(schedule: BatchScheduleEntity): Long

    @Update
    suspend fun updateSchedule(schedule: BatchScheduleEntity)

    @Delete
    suspend fun deleteSchedule(schedule: BatchScheduleEntity)

    @Query("SELECT COUNT(*) FROM batch_schedules")
    suspend fun countSchedules(): Int
}

@Dao
interface BatchedNotificationDao {
    @Query("SELECT * FROM batched_notifications ORDER BY receivedAtMillis DESC")
    fun observeAllBatched(): Flow<List<BatchedNotificationEntity>>

    @Query("SELECT * FROM batched_notifications WHERE scheduleId = :scheduleId AND isRead = 0 ORDER BY receivedAtMillis DESC")
    suspend fun getUnreadForSchedule(scheduleId: Long): List<BatchedNotificationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBatched(item: BatchedNotificationEntity): Long

    @Query("UPDATE batched_notifications SET isRead = 1 WHERE scheduleId = :scheduleId")
    suspend fun markScheduleRead(scheduleId: Long)

    @Query("DELETE FROM batched_notifications WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM batched_notifications WHERE scheduleId = :scheduleId")
    suspend fun clearSchedule(scheduleId: Long)

    @Query("DELETE FROM batched_notifications")
    suspend fun clearAll()

    @Query("DELETE FROM batched_notifications WHERE isSeedData = 1")
    suspend fun deleteSeedBatched()
}
