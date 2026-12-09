package com.example.data.local

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

object WidgetIds {
    const val CLOCK_WEATHER = "CLOCK_WEATHER"
    const val PRAYER = "PRAYER"
    const val APPS = "APPS"
    const val AZKAR_NOTES = "AZKAR_NOTES"
    const val DEVICE = "DEVICE"
    const val MEDIA = "MEDIA"

    val defaultOrder = listOf(
        CLOCK_WEATHER,
        PRAYER,
        APPS,
        AZKAR_NOTES,
        DEVICE,
        MEDIA
    )
}

class OfoqRepository(private val dao: OfoqDao) {
    val configFlow: Flow<TvDashboardConfig> = dao.observeConfig().map { it ?: TvDashboardConfig() }
    val widgetsFlow: Flow<List<WidgetConfigEntity>> = dao.observeWidgets()
    val notesFlow: Flow<List<CustomNoteEntity>> = dao.observeNotes()
    val appPrefsFlow: Flow<List<AppPreferenceEntity>> = dao.observeAppPreferences()
    val schedulesFlow: Flow<List<DailyScheduleEntity>> = dao.observeSchedules()
    val pairedTvsFlow: Flow<List<PairedTvEntity>> = dao.observePairedTvs()
    val sharedMediaFlow: Flow<List<SharedMediaEntity>> = dao.observeSharedMedia()

    suspend fun ensureSeeded() {
        if (dao.getConfigOnce() == null) {
            dao.upsertConfig(TvDashboardConfig())
        }
        val existingWidgets = dao.getWidgetsOnce()
        if (existingWidgets.isEmpty()) {
            dao.upsertWidgets(
                WidgetIds.defaultOrder.mapIndexed { index, id ->
                    WidgetConfigEntity(widgetId = id, enabled = true, sortOrder = index)
                }
            )
        }
        val existingNotes = dao.getNotesOnce()
        if (existingNotes.isEmpty()) {
            dao.insertNote(
                CustomNoteEntity(
                    title = "أهلاً بك في أفق TV",
                    body = "يمكنك تخصيص القوائم وإرسال الصور والملاحظات من هاتفك بدون إنترنت.",
                    isPhoneNote = true,
                    isPinned = true
                )
            )
            dao.insertNote(
                CustomNoteEntity(
                    title = "ذكر اليوم",
                    body = "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، سُبْحَانَ اللَّهِ الْعَظِيمِ — ألا بذكر الله تطمئن القلوب.",
                    isPhoneNote = false,
                    isPinned = false
                )
            )
            dao.insertNote(
                CustomNoteEntity(
                    title = "أذكار الصباح والمساء",
                    body = "اللَّهُمَّ بِكَ أَصْبَحْنَا وَبِكَ أَمْسَيْنَا، وَبِكَ نَحْيَا وَبِكَ نَمُوتُ وَإِلَيْكَ النُّشُورُ.",
                    isPhoneNote = false,
                    isPinned = false
                )
            )
        }
    }

    suspend fun getConfig(): TvDashboardConfig = dao.getConfigOnce() ?: TvDashboardConfig()

    suspend fun updateConfig(transform: (TvDashboardConfig) -> TvDashboardConfig) {
        val updated = transform(getConfig())
        dao.upsertConfig(updated)
    }

    suspend fun getWidgets(): List<WidgetConfigEntity> = dao.getWidgetsOnce()

    suspend fun setWidgetEnabled(widgetId: String, enabled: Boolean) {
        val current = dao.getWidgetsOnce()
        val found = current.find { it.widgetId == widgetId }
        if (found != null) {
            dao.upsertWidget(found.copy(enabled = enabled))
        } else {
            dao.upsertWidget(WidgetConfigEntity(widgetId = widgetId, enabled = enabled, sortOrder = current.size))
        }
    }

    suspend fun setWidgetsState(enabledIds: Set<String>?, orderedIds: List<String>?) {
        val current = dao.getWidgetsOnce().ifEmpty {
            WidgetIds.defaultOrder.mapIndexed { i, id -> WidgetConfigEntity(id, true, i) }
        }
        val orderList = if (!orderedIds.isNullOrEmpty()) {
            val normalized = orderedIds.map { it.uppercase() }.filter { it in WidgetIds.defaultOrder }
            normalized + WidgetIds.defaultOrder.filter { it !in normalized }
        } else {
            current.sortedBy { it.sortOrder }.map { it.widgetId }
        }

        val currentMap = current.associateBy { it.widgetId }
        val updated = orderList.mapIndexed { index, id ->
            val enabled = enabledIds?.contains(id) ?: (currentMap[id]?.enabled ?: true)
            WidgetConfigEntity(widgetId = id, enabled = enabled, sortOrder = index)
        }
        dao.upsertWidgets(updated)
    }

    suspend fun moveWidget(widgetId: String, moveUp: Boolean) {
        val list = dao.getWidgetsOnce().sortedBy { it.sortOrder }.toMutableList()
        val index = list.indexOfFirst { it.widgetId == widgetId }
        if (index == -1) return
        val targetIndex = if (moveUp) index - 1 else index + 1
        if (targetIndex !in list.indices) return
        val item = list.removeAt(index)
        list.add(targetIndex, item)
        dao.upsertWidgets(list.mapIndexed { i, w -> w.copy(sortOrder = i) })
    }

    suspend fun addNote(title: String, body: String, isPhoneNote: Boolean = true, isPinned: Boolean = true): Long {
        return dao.insertNote(
            CustomNoteEntity(
                title = title.trim(),
                body = body.trim(),
                isPhoneNote = isPhoneNote,
                isPinned = isPinned
            )
        )
    }

    suspend fun deleteNote(id: Long) = dao.deleteNote(id)

    suspend fun toggleFavoriteApp(
        packageName: String,
        currentlyFavorite: Boolean,
        currentlyLocked: Boolean = false
    ) {
        dao.upsertAppPreference(
            AppPreferenceEntity(
                packageName = packageName,
                isFavorite = !currentlyFavorite,
                isLocked = currentlyLocked
            )
        )
    }

    suspend fun toggleLockedApp(
        packageName: String,
        currentlyFavorite: Boolean,
        currentlyLocked: Boolean
    ) {
        dao.upsertAppPreference(
            AppPreferenceEntity(
                packageName = packageName,
                isFavorite = currentlyFavorite,
                isLocked = !currentlyLocked
            )
        )
    }

    suspend fun replaceSchedules(schedules: List<DailyScheduleEntity>) {
        dao.clearSchedules()
        if (schedules.isNotEmpty()) {
            dao.insertSchedules(schedules)
        }
    }

    suspend fun savePairedTv(hostIp: String, tvName: String, port: Int = 8765) {
        dao.upsertPairedTv(PairedTvEntity(hostIp = hostIp, tvName = tvName, port = port))
    }

    suspend fun addSharedMedia(
        fileName: String,
        localPath: String,
        mimeType: String,
        sizeBytes: Long
    ): Long {
        return dao.insertSharedMedia(
            SharedMediaEntity(
                fileName = fileName,
                localPath = localPath,
                mimeType = mimeType,
                sizeBytes = sizeBytes
            )
        )
    }

    suspend fun deleteSharedMedia(id: Long) = dao.deleteSharedMedia(id)

    suspend fun getSharedMediaOnce(): List<SharedMediaEntity> = dao.getSharedMediaOnce()

    suspend fun getNotesOnce(): List<CustomNoteEntity> = dao.getNotesOnce()
}
