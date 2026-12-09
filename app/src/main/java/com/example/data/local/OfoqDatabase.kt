package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TvDashboardConfig::class,
        WidgetConfigEntity::class,
        CustomNoteEntity::class,
        AppPreferenceEntity::class,
        DailyScheduleEntity::class,
        PairedTvEntity::class,
        SharedMediaEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class OfoqDatabase : RoomDatabase() {
    abstract fun ofoqDao(): OfoqDao

    companion object {
        @Volatile
        private var INSTANCE: OfoqDatabase? = null

        fun getInstance(context: Context): OfoqDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    OfoqDatabase::class.java,
                    "ofoq_tv_db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
