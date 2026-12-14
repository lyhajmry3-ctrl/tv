package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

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
    version = 7,
    exportSchema = false
)
abstract class OfoqDatabase : RoomDatabase() {
    abstract fun ofoqDao(): OfoqDao

    companion object {
        @Volatile
        private var INSTANCE: OfoqDatabase? = null

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tv_dashboard_config ADD COLUMN blockOldScreensaverAndGuardWake INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE tv_dashboard_config ADD COLUMN adhanAlertEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE tv_dashboard_config ADD COLUMN preAdhanReminderMinutes INTEGER NOT NULL DEFAULT 10")
                db.execSQL("ALTER TABLE tv_dashboard_config ADD COLUMN khushuAutoDuckEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE tv_dashboard_config ADD COLUMN floatingAdhanOverlayEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE tv_dashboard_config ADD COLUMN autoNightDimEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE tv_dashboard_config ADD COLUMN manualNightDimActive INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE tv_dashboard_config ADD COLUMN nightDimStartHour INTEGER NOT NULL DEFAULT 22")
                db.execSQL("ALTER TABLE tv_dashboard_config ADD COLUMN nightDimEndHour INTEGER NOT NULL DEFAULT 5")
                db.execSQL("ALTER TABLE tv_dashboard_config ADD COLUMN nightDimStrength INTEGER NOT NULL DEFAULT 2")
                db.execSQL("ALTER TABLE tv_dashboard_config ADD COLUMN autoMorningEveningAzkar INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE tv_dashboard_config ADD COLUMN azkarVoiceEnabled INTEGER NOT NULL DEFAULT 1")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tv_dashboard_config ADD COLUMN ambientGlowLevel INTEGER NOT NULL DEFAULT 2")
                db.execSQL("ALTER TABLE tv_dashboard_config ADD COLUMN ambientGlowAnimated INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE tv_dashboard_config ADD COLUMN ytAdAutoSkipEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE tv_dashboard_config ADD COLUMN ytAdAutoMuteEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE tv_dashboard_config ADD COLUMN dnsLocalAdBlockEnabled INTEGER NOT NULL DEFAULT 1")
            }
        }

        fun getInstance(context: Context): OfoqDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    OfoqDatabase::class.java,
                    "ofoq_tv_db"
                ).addMigrations(MIGRATION_5_6, MIGRATION_6_7)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
