package com.example.selftimer.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProfileEntity::class,
        SleepScheduleEntity::class,
        AlarmConfigEntity::class,
        AppLimitRuleEntity::class,
        WhitelistAppEntity::class,
        UsageStatEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class SelfTimerDatabase : RoomDatabase() {
    abstract fun selfTimerDao(): SelfTimerDao

    companion object {
        fun create(context: Context): SelfTimerDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                SelfTimerDatabase::class.java,
                "self_timer.db",
            ).build()
    }
}
