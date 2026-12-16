package com.quietpulse.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.quietpulse.data.local.dao.BatchScheduleDao
import com.quietpulse.data.local.dao.BatchedNotificationDao
import com.quietpulse.data.local.dao.NotificationLogDao
import com.quietpulse.data.local.dao.RuleDao
import com.quietpulse.data.local.dao.SnoozedNotificationDao
import com.quietpulse.data.local.entity.BatchScheduleEntity
import com.quietpulse.data.local.entity.BatchedNotificationEntity
import com.quietpulse.data.local.entity.NotificationLogEntity
import com.quietpulse.data.local.entity.RuleEntity
import com.quietpulse.data.local.entity.SnoozedNotificationEntity
import com.quietpulse.domain.model.LogicalOperator
import com.quietpulse.domain.model.RuleAction

class QuietPulseConverters {
    @TypeConverter
    fun fromLogicalOperator(value: LogicalOperator): String = value.name

    @TypeConverter
    fun toLogicalOperator(value: String): LogicalOperator = LogicalOperator.valueOf(value)

    @TypeConverter
    fun fromRuleAction(value: RuleAction): String = value.name

    @TypeConverter
    fun toRuleAction(value: String): RuleAction = RuleAction.valueOf(value)
}

@Database(
    entities = [
        RuleEntity::class,
        NotificationLogEntity::class,
        SnoozedNotificationEntity::class,
        BatchScheduleEntity::class,
        BatchedNotificationEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(QuietPulseConverters::class)
abstract class QuietPulseDatabase : RoomDatabase() {
    abstract fun ruleDao(): RuleDao
    abstract fun notificationLogDao(): NotificationLogDao
    abstract fun snoozedNotificationDao(): SnoozedNotificationDao
    abstract fun batchScheduleDao(): BatchScheduleDao
    abstract fun batchedNotificationDao(): BatchedNotificationDao

    companion object {
        @Volatile
        private var INSTANCE: QuietPulseDatabase? = null

        fun getInstance(context: Context): QuietPulseDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    QuietPulseDatabase::class.java,
                    "quietpulse.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
