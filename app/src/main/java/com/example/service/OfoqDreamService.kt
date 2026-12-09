package com.example.service

import android.service.dreams.DreamService
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.data.local.CustomNoteEntity
import com.example.data.local.OfoqDatabase
import com.example.data.local.SharedMediaEntity
import com.example.data.local.TvDashboardConfig
import com.example.domain.PrayerSchedule
import com.example.domain.PrayerTimeEngine
import com.example.ui.theme.OfoqTvTheme
import com.example.ui.tv.TvCinematicScreensaver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Official Android System Screensaver (DreamService) for Ofoq TV.
 * Users can select "أفق TV" in Android System Screensaver settings so the exact same
 * cinematic Ken Burns gallery, clock, prayer countdown, and phone photos run automatically.
 */
class OfoqDreamService : DreamService(), LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val configFlow = MutableStateFlow(TvDashboardConfig())
    private val notesFlow = MutableStateFlow<List<CustomNoteEntity>>(emptyList())
    private val mediaFlow = MutableStateFlow<List<SharedMediaEntity>>(emptyList())
    private val nowMillisFlow = MutableStateFlow(System.currentTimeMillis())
    private val prayerFlow = MutableStateFlow(PrayerTimeEngine.calculateToday("riyadh", "UMM_AL_QURA", 0))

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = store

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performAttach()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

        val dao = OfoqDatabase.getInstance(applicationContext).ofoqDao()
        serviceScope.launch {
            dao.observeConfig().collect { cfg ->
                if (cfg != null) {
                    configFlow.value = cfg
                    refreshClockAndPrayer(cfg)
                }
            }
        }
        serviceScope.launch {
            dao.observeNotes().collect { notesFlow.value = it }
        }
        serviceScope.launch {
            dao.observeSharedMedia().collect { mediaFlow.value = it }
        }
        serviceScope.launch {
            while (isActive) {
                refreshClockAndPrayer(configFlow.value)
                delay(15_000L)
            }
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = true
        isFullscreen = true
        isScreenBright = true

        window?.decorView?.let { decor ->
            decor.setViewTreeLifecycleOwner(this)
            decor.setViewTreeSavedStateRegistryOwner(this)
            decor.setViewTreeViewModelStoreOwner(this)
        }

        val composeView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@OfoqDreamService)
            setViewTreeSavedStateRegistryOwner(this@OfoqDreamService)
            setViewTreeViewModelStoreOwner(this@OfoqDreamService)
            setContent {
                val cfg by configFlow.collectAsStateWithLifecycle()
                val notes by notesFlow.collectAsStateWithLifecycle()
                val media by mediaFlow.collectAsStateWithLifecycle()
                val nowMs by nowMillisFlow.collectAsStateWithLifecycle()
                val prayer by prayerFlow.collectAsStateWithLifecycle()

                OfoqTvTheme(
                    languageCode = cfg.languageCode,
                    accentKey = cfg.accentKey
                ) {
                    TvCinematicScreensaver(
                        config = cfg,
                        prayerSchedule = prayer,
                        nowMillis = nowMs,
                        notes = notes,
                        sharedMedia = media,
                        onExit = { finish() }
                    )
                }
            }
        }
        setContentView(composeView)
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    override fun onDreamingStopped() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        super.onDreamingStopped()
    }

    override fun onDestroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        serviceScope.cancel()
        store.clear()
        super.onDestroy()
    }

    private fun refreshClockAndPrayer(cfg: TvDashboardConfig) {
        val effectiveNow = System.currentTimeMillis() + cfg.clockOffsetMs
        nowMillisFlow.value = effectiveNow
        prayerFlow.value = if (cfg.useCustomGpsLocation) {
            PrayerTimeEngine.calculateToday(
                cityKey = cfg.cityKey,
                methodKey = cfg.calculationMethod,
                hijriOffsetDays = cfg.hijriOffsetDays,
                nowMillis = effectiveNow,
                customLat = cfg.customLatitude,
                customLon = cfg.customLongitude,
                customTzHours = cfg.customTimezoneHours
            )
        } else {
            PrayerTimeEngine.calculateToday(
                cityKey = cfg.cityKey,
                methodKey = cfg.calculationMethod,
                hijriOffsetDays = cfg.hijriOffsetDays,
                nowMillis = effectiveNow
            )
        }
    }
}
