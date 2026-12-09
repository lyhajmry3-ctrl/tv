package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface OfoqDao {
    @Query("SELECT * FROM tv_dashboard_config WHERE id = 1")
    fun observeConfig(): Flow<TvDashboardConfig?>

    @Query("SELECT * FROM tv_dashboard_config WHERE id = 1")
    suspend fun getConfigOnce(): TvDashboardConfig?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConfig(config: TvDashboardConfig)

    @Query("SELECT * FROM widget_configs ORDER BY sortOrder ASC")
    fun observeWidgets(): Flow<List<WidgetConfigEntity>>

    @Query("SELECT * FROM widget_configs ORDER BY sortOrder ASC")
    suspend fun getWidgetsOnce(): List<WidgetConfigEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWidgets(widgets: List<WidgetConfigEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWidget(widget: WidgetConfigEntity)

    @Query("SELECT * FROM custom_notes ORDER BY isPinned DESC, createdAtMs DESC")
    fun observeNotes(): Flow<List<CustomNoteEntity>>

    @Query("SELECT * FROM custom_notes ORDER BY isPinned DESC, createdAtMs DESC")
    suspend fun getNotesOnce(): List<CustomNoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: CustomNoteEntity): Long

    @Query("DELETE FROM custom_notes WHERE id = :id")
    suspend fun deleteNote(id: Long)

    @Query("SELECT * FROM app_preferences")
    fun observeAppPreferences(): Flow<List<AppPreferenceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppPreference(pref: AppPreferenceEntity)

    @Query("SELECT * FROM daily_schedules ORDER BY id ASC")
    fun observeSchedules(): Flow<List<DailyScheduleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSchedules(schedules: List<DailyScheduleEntity>)

    @Query("DELETE FROM daily_schedules")
    suspend fun clearSchedules()

    @Query("SELECT * FROM paired_tvs ORDER BY lastConnectedMs DESC")
    fun observePairedTvs(): Flow<List<PairedTvEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPairedTv(tv: PairedTvEntity)

    @Query("SELECT * FROM shared_media ORDER BY receivedAtMs DESC")
    fun observeSharedMedia(): Flow<List<SharedMediaEntity>>

    @Query("SELECT * FROM shared_media ORDER BY receivedAtMs DESC")
    suspend fun getSharedMediaOnce(): List<SharedMediaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSharedMedia(media: SharedMediaEntity): Long

    @Query("DELETE FROM shared_media WHERE id = :id")
    suspend fun deleteSharedMedia(id: Long)
}
