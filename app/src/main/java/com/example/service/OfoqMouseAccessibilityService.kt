package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.app.UiModeManager
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.LinearLayout
import android.widget.TextView
import com.example.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

private const val TAG = "OfoqMouseService"

class OfoqMouseAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var windowManager: WindowManager? = null
    private var cursorView: CursorOverlayView? = null
    private var cursorParams: WindowManager.LayoutParams? = null

    // Floating Over-App Prayer / Pre-Adhan Banner (shown above YouTube, Chrome, etc.)
    private var prayerBannerView: View? = null
    private var prayerBannerDismissRunnable: Runnable? = null

    // Global Room-Friendly Night Dimming Filter (non-touchable warm amber-obsidian scrim)
    private var nightDimOverlayView: View? = null

    // YouTube Official Ad Auto-Skip & Auto-Mute Guard state
    private var ytAdBadgeView: View? = null
    private var ytAdMutedByGuard = false
    private var lastYtAdScanMs = 0L
    private var lastYtAdSkipClickMs = 0L
    private var consecutiveCleanYtScans = 0

    // Wake / Standby Receiver to reopen Ofoq TV cleanly when TV wakes from standby
    private var wakeReceiverRegistered = false
    private var lastAutoBringToFrontMs = 0L

    private val screenWakeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            if (action == Intent.ACTION_SCREEN_ON || action == Intent.ACTION_USER_PRESENT) {
                if (isTvHardware() && isWakeAndScreensaverGuardEnabled() && !MouseControlBus.isOriginalOsEscapeActive()) {
                    mainHandler.postDelayed({ bringOfoqTvToFront("screen_wake:$action") }, 650L)
                }
            }
        }
    }

    private var cursorX = 640f
    private var cursorY = 360f
    private var screenW = 1280
    private var screenH = 720
    private var holdStreak = 0
    private var lastMoveTimeMs = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        MouseControlBus.loadSettings(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        updateScreenBounds()
        cursorX = screenW / 2f
        cursorY = screenH / 2f
        MouseControlBus.setServiceRunning(true)
        registerWakeReceiver()

        serviceScope.launch {
            MouseControlBus.actions.collect { event ->
                when (event) {
                    is MouseActionEvent.Toggle -> {
                        MouseControlBus.notifyUserInteraction()
                        toggleMouseOverlay()
                    }
                    is MouseActionEvent.Move -> {
                        MouseControlBus.notifyUserInteraction()
                        if (!MouseControlBus.isGlobalMouseActive.value) showCursorOverlay()
                        moveCursor(event.dx, event.dy)
                    }
                    is MouseActionEvent.Click -> {
                        MouseControlBus.notifyUserInteraction()
                        if (!MouseControlBus.isGlobalMouseActive.value) showCursorOverlay()
                        performTouchClick(cursorX, cursorY)
                    }
                    is MouseActionEvent.Scroll -> {
                        MouseControlBus.notifyUserInteraction()
                        if (!MouseControlBus.isGlobalMouseActive.value) showCursorOverlay()
                        performScrollGesture(event.scrollDown)
                    }
                    is MouseActionEvent.GlobalAction -> {
                        MouseControlBus.notifyUserInteraction()
                        performGlobalAction(event.actionId)
                    }
                    is MouseActionEvent.InjectText -> {
                        MouseControlBus.notifyUserInteraction()
                        injectTextIntoFocusedExternalNode(event.mode, event.text)
                    }
                    is MouseActionEvent.ShowFloatingPrayerBanner -> {
                        showFloatingPrayerBanner(event.title, event.subtitle, event.duaa, event.durationMs)
                    }
                    is MouseActionEvent.HideFloatingPrayerBanner -> {
                        hideFloatingPrayerBanner()
                    }
                    is MouseActionEvent.SetGlobalNightDim -> {
                        updateGlobalNightDim(event.active, event.alpha)
                    }
                }
            }
        }
        Log.d(TAG, "Ofoq TV Accessibility Service connected (Mouse + Wake/Screensaver Guard + Overlays).")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString().orEmpty()

        // 1. YouTube Official Ad Auto-Skip & Auto-Mute Guard (throttled, zero overhead outside YouTube)
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        ) {
            if (isYoutubePackage(pkg)) {
                handleYoutubeAdGuardScan()
            } else if (ytAdMutedByGuard && pkg.isNotBlank() && pkg != packageName) {
                restoreYoutubeAdMute()
            }
        }

        // 2. Old Factory Screensaver / DreamService blocker
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        if (!isTvHardware() || !isWakeAndScreensaverGuardEnabled() || MouseControlBus.isOriginalOsEscapeActive()) return

        val cls = event.className?.toString().orEmpty()
        if (pkg.isBlank() || pkg == packageName) return

        // Detect old factory TV screensavers / Android DreamService / Backdrop windows and smoothly restore Ofoq TV
        val looksLikeOldScreensaver =
            cls.contains("Dream", ignoreCase = true) ||
                cls.contains("ScreenSaver", ignoreCase = true) ||
                cls.contains("Screensaver", ignoreCase = true) ||
                cls.contains("Daydream", ignoreCase = true) ||
                cls.contains("Backdrop", ignoreCase = true) ||
                pkg.contains("screensaver", ignoreCase = true) ||
                pkg.contains("backdrop", ignoreCase = true) ||
                pkg.contains("dreams", ignoreCase = true)

        if (looksLikeOldScreensaver) {
            Log.d(TAG, "Blocked old factory screensaver window ($pkg / $cls) -> restoring Ofoq TV")
            bringOfoqTvToFront("blocked_old_screensaver:$pkg")
        }
    }

    override fun onInterrupt() {
        restoreYoutubeAdMute()
        hideCursorOverlay()
        hideFloatingPrayerBanner()
        updateGlobalNightDim(active = false, alpha = 0f)
    }

    override fun onDestroy() {
        unregisterWakeReceiver()
        restoreYoutubeAdMute()
        hideCursorOverlay()
        hideFloatingPrayerBanner()
        updateGlobalNightDim(active = false, alpha = 0f)
        MouseControlBus.setServiceRunning(false)
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onKeyEvent(event: KeyEvent?): Boolean {
        if (event == null) return false
        MouseControlBus.notifyUserInteraction()

        // Pause interception while the user is recording a new button inside Ofoq TV Settings!
        if (MouseControlBus.isCapturingKey.value) return false

        val code = event.keyCode
        val mouseKey = MouseControlBus.mouseToggleKeyCode.value
        val netKey = MouseControlBus.networkShortcutKeyCode.value

        // 1. Custom Remote Button -> Toggle Virtual Mouse globally (blocks original TV action!)
        if (mouseKey > 0 && code == mouseKey) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                toggleMouseOverlay()
            }
            return true
        }

        // 2. Custom Remote Button -> Open Network/Wi-Fi Settings directly (blocks original action!)
        if (netKey > 0 && code == netKey) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                openNetworkSettings()
            }
            return true
        }

        // 3. When Global Virtual Mouse is active, convert TV D-Pad into full cursor + click + scroll for ANY app!
        if (!MouseControlBus.isGlobalMouseActive.value) return false

        val baseStep = 16f + (MouseControlBus.mouseSpeed.value * 10f)
        return when (code) {
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (event.action == KeyEvent.ACTION_DOWN) {
                    val now = System.currentTimeMillis()
                    holdStreak = if (now - lastMoveTimeMs < 260L) (holdStreak + 1).coerceAtMost(9) else 0
                    lastMoveTimeMs = now
                    val step = baseStep * (1f + holdStreak * 0.28f)
                    when (code) {
                        KeyEvent.KEYCODE_DPAD_UP -> moveCursor(0f, -step)
                        KeyEvent.KEYCODE_DPAD_DOWN -> moveCursor(0f, step)
                        KeyEvent.KEYCODE_DPAD_LEFT -> moveCursor(-step, 0f)
                        KeyEvent.KEYCODE_DPAD_RIGHT -> moveCursor(step, 0f)
                    }
                }
                true
            }

            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 8) {
                    performScrollGesture(scrollDown = true)
                } else if (event.action == KeyEvent.ACTION_UP && event.repeatCount == 0) {
                    performTouchClick(cursorX, cursorY)
                }
                true
            }

            KeyEvent.KEYCODE_CHANNEL_UP,
            KeyEvent.KEYCODE_PAGE_UP -> {
                if (event.action == KeyEvent.ACTION_DOWN) {
                    performScrollGesture(scrollDown = false)
                }
                true
            }

            KeyEvent.KEYCODE_CHANNEL_DOWN,
            KeyEvent.KEYCODE_PAGE_DOWN -> {
                if (event.action == KeyEvent.ACTION_DOWN) {
                    performScrollGesture(scrollDown = true)
                }
                true
            }

            else -> false
        }
    }

    private fun isTvHardware(): Boolean {
        val uiMode = getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        return uiMode?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
            MouseControlBus.loadLastAppMode(this) == "TV"
    }

    private fun isYoutubePackage(pkg: String): Boolean {
        if (pkg.isBlank()) return false
        return pkg == "com.google.android.youtube.tv" ||
            pkg == "com.google.android.youtube" ||
            pkg == "com.google.android.apps.youtube.kids" ||
            pkg == "com.google.android.youtube.googletv" ||
            pkg == "com.amazon.firetv.youtube"
    }

    private fun handleYoutubeAdGuardScan() {
        val autoSkip = MouseControlBus.ytAdAutoSkipEnabled.value
        val autoMute = MouseControlBus.ytAdAutoMuteEnabled.value
        if (!autoSkip && !autoMute) {
            if (ytAdMutedByGuard) restoreYoutubeAdMute()
            return
        }

        val now = System.currentTimeMillis()
        if (now - lastYtAdScanMs < 380L) return
        lastYtAdScanMs = now

        val root = rootInActiveWindow ?: return
        var skipNode: AccessibilityNodeInfo? = null
        var adIndicatorFound = false
        var visited = 0
        val maxNodes = 95

        fun traverse(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || visited >= maxNodes || depth > 14) return
            visited++

            val resId = node.viewIdResourceName?.lowercase().orEmpty()
            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            val combined = "$text $desc".lowercase()

            // Detect Skip Ad button (Arabic & English + official resource IDs)
            if (skipNode == null) {
                val isSkipId = resId.contains("skip_ad_button") ||
                    resId.contains("modern_skip_ad") ||
                    resId.contains("skip_button")
                val isExplicitSkipText = combined.contains("تخطي الإعلان") ||
                    combined.contains("تخطي الاعلان") ||
                    combined.contains("تخطي الإعلانات") ||
                    combined.contains("skip ad") ||
                    combined.contains("skip ads")
                val isShortSkipLabel = (text.equals("تخطي", ignoreCase = true) ||
                    text.equals("skip", ignoreCase = true)) &&
                    (node.isClickable || node.parent?.isClickable == true)

                if (isSkipId || isExplicitSkipText || isShortSkipLabel) {
                    if (node.isEnabled && node.isVisibleToUser) {
                        skipNode = node
                        adIndicatorFound = true
                    }
                }
            }

            // Detect active unskippable ad badge / countdown
            if (!adIndicatorFound) {
                val isAdId = resId.contains("ad_badge") ||
                    resId.contains("ad_progress_text") ||
                    resId.contains("ad_countdown") ||
                    resId.contains("ad_overlay") ||
                    resId.contains("visit_advertiser") ||
                    resId.contains("player_learn_more")
                val isAdText = combined.contains("إعلان ·") ||
                    combined.contains("اعلان ·") ||
                    combined.contains("إعلان 1") ||
                    combined.contains("إعلان 2") ||
                    combined.contains("سينتهي الإعلان") ||
                    combined.contains("يمكنك التخطي خلال") ||
                    combined.contains("تخطي خلال") ||
                    combined.contains("مُموَّل") ||
                    combined.contains("ممول") ||
                    combined.contains("ad ·") ||
                    combined.contains("ad 1 of") ||
                    combined.contains("ad 2 of") ||
                    combined.contains("sponsored") ||
                    combined.contains("video will play after ad") ||
                    combined.contains("skip in ") ||
                    combined.contains("you can skip")
                if ((isAdId || isAdText) && node.isVisibleToUser) {
                    adIndicatorFound = true
                }
            }

            for (i in 0 until node.childCount) {
                if (visited >= maxNodes) break
                traverse(node.getChild(i), depth + 1)
            }
        }

        runCatching { traverse(root, 0) }

        // 1. Auto-Skip immediately if Skip button is active
        val targetSkip = skipNode
        if (autoSkip && targetSkip != null && now - lastYtAdSkipClickMs >= 1_200L) {
            val clicked = performClickOnSkipNode(targetSkip)
            if (clicked) {
                lastYtAdSkipClickMs = now
                MouseControlBus.incrementYoutubeAdsSkipped(this)
                Log.d(TAG, "Auto-skipped YouTube ad (#${MouseControlBus.ytAdsSkippedCount.value})")
                // Schedule clean unmute shortly after skip completes
                mainHandler.postDelayed({ restoreYoutubeAdMute() }, 450L)
                return
            }
        }

        // 2. Auto-Mute during unskippable countdown & restore automatically when video resumes
        if (adIndicatorFound) {
            consecutiveCleanYtScans = 0
            if (autoMute && !ytAdMutedByGuard) {
                muteYoutubeAdAudio()
            }
        } else if (ytAdMutedByGuard) {
            consecutiveCleanYtScans++
            if (consecutiveCleanYtScans >= 2) {
                restoreYoutubeAdMute()
            }
        }
    }

    private fun performClickOnSkipNode(node: AccessibilityNodeInfo): Boolean {
        // Walk up to the nearest clickable parent if the text node itself is not clickable
        var current: AccessibilityNodeInfo? = node
        var hops = 0
        while (current != null && hops < 4) {
            if (current.isClickable && current.isEnabled) {
                if (current.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    return true
                }
            }
            current = current.parent
            hops++
        }
        // Fallback: dispatch an accurate tap gesture at the Skip button's screen center (for YouTube TV WebView/Leanback overlays)
        val bounds = Rect()
        node.getBoundsInScreen(bounds)
        if (!bounds.isEmpty && bounds.centerX() > 0 && bounds.centerY() > 0) {
            val path = Path().apply { moveTo(bounds.centerX().toFloat(), bounds.centerY().toFloat()) }
            val stroke = GestureDescription.StrokeDescription(path, 0L, 45L)
            val gesture = GestureDescription.Builder().addStroke(stroke).build()
            return dispatchGesture(gesture, null, null)
        }
        return false
    }

    private fun muteYoutubeAdAudio() {
        runCatching {
            val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && am.isStreamMute(AudioManager.STREAM_MUSIC)) {
                // Respect user's own mute state
                return
            }
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0)
            ytAdMutedByGuard = true
            MouseControlBus.setYoutubeAdMutedNow(true)
            showYoutubeAdMutedPill()
        }
    }

    private fun restoreYoutubeAdMute() {
        consecutiveCleanYtScans = 0
        if (!ytAdMutedByGuard) {
            hideYoutubeAdMutedPill()
            return
        }
        runCatching {
            val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            am?.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
        }
        ytAdMutedByGuard = false
        MouseControlBus.setYoutubeAdMutedNow(false)
        hideYoutubeAdMutedPill()
    }

    private fun showYoutubeAdMutedPill() {
        mainHandler.post {
            if (ytAdBadgeView != null) return@post
            val wm = windowManager ?: return@post
            val density = resources.displayMetrics.density
            val bg = GradientDrawable().apply {
                setColor(Color.parseColor("#D90A1220"))
                cornerRadius = 20f * density
                setStroke((1.5f * density).toInt(), Color.parseColor("#38BDF8"))
            }
            val tv = TextView(this).apply {
                text = "🔇 تم كتم إعلان يوتيوب — بانتظار التخطي..."
                setTextColor(Color.parseColor("#F8FAFC"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setTypeface(Typeface.DEFAULT_BOLD)
                background = bg
                setPadding((14 * density).toInt(), (8 * density).toInt(), (14 * density).toInt(), (8 * density).toInt())
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.END
                x = (24 * density).toInt()
                y = (22 * density).toInt()
            }
            runCatching {
                wm.addView(tv, params)
                ytAdBadgeView = tv
            }
        }
    }

    private fun hideYoutubeAdMutedPill() {
        mainHandler.post {
            val view = ytAdBadgeView ?: return@post
            runCatching { windowManager?.removeView(view) }
            ytAdBadgeView = null
        }
    }

    private fun isWakeAndScreensaverGuardEnabled(): Boolean {
        val prefs = getSharedPreferences(MouseControlBus.BOOT_PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(MouseControlBus.KEY_GUARD_WAKE_SCREENSAVER, true)
    }

    private fun bringOfoqTvToFront(reason: String) {
        val now = System.currentTimeMillis()
        if (now - lastAutoBringToFrontMs < 1_800L) return
        lastAutoBringToFrontMs = now
        runCatching {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
            }
            startActivity(intent)
            Log.d(TAG, "Brought Ofoq TV to foreground ($reason)")
        }.onFailure {
            Log.w(TAG, "Could not bring Ofoq TV to foreground ($reason)", it)
        }
    }

    private fun registerWakeReceiver() {
        if (wakeReceiverRegistered) return
        runCatching {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(screenWakeReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(screenWakeReceiver, filter)
            }
            wakeReceiverRegistered = true
        }
    }

    private fun unregisterWakeReceiver() {
        if (!wakeReceiverRegistered) return
        runCatching { unregisterReceiver(screenWakeReceiver) }
        wakeReceiverRegistered = false
    }

    private fun showFloatingPrayerBanner(
        title: String,
        subtitle: String,
        duaa: String,
        durationMs: Long
    ) {
        mainHandler.post {
            hideFloatingPrayerBannerImmediate()
            val wm = windowManager ?: return@post
            val density = resources.displayMetrics.density
            val padH = (24 * density).toInt()
            val padV = (16 * density).toInt()

            val bg = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(
                    Color.parseColor("#F0081120"),
                    Color.parseColor("#F0132238")
                )
            ).apply {
                cornerRadius = 22f * density
                setStroke((2 * density).toInt(), Color.parseColor("#F59E0B"))
            }

            val container = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = bg
                setPadding(padH, padV, padH, padV)
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }

            val titleTv = TextView(this).apply {
                text = title
                setTextColor(Color.parseColor("#FBBF24"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
                setTypeface(Typeface.DEFAULT_BOLD)
                gravity = Gravity.CENTER_HORIZONTAL
            }
            container.addView(titleTv)

            if (subtitle.isNotBlank()) {
                val subTv = TextView(this).apply {
                    text = subtitle
                    setTextColor(Color.WHITE)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                    gravity = Gravity.CENTER_HORIZONTAL
                    setPadding(0, (6 * density).toInt(), 0, 0)
                }
                container.addView(subTv)
            }

            if (duaa.isNotBlank()) {
                val duaaTv = TextView(this).apply {
                    text = duaa
                    setTextColor(Color.parseColor("#E2E8F0"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                    gravity = Gravity.CENTER_HORIZONTAL
                    setPadding(0, (8 * density).toInt(), 0, 0)
                }
                container.addView(duaaTv)
            }

            updateScreenBounds()
            val maxW = (screenW * 0.72f).toInt().coerceAtMost((680 * density).toInt())
            val params = WindowManager.LayoutParams(
                maxW,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = (28 * density).toInt()
            }

            runCatching {
                wm.addView(container, params)
                prayerBannerView = container
                val dismissTask = Runnable { hideFloatingPrayerBannerImmediate() }
                prayerBannerDismissRunnable = dismissTask
                mainHandler.postDelayed(dismissTask, durationMs.coerceIn(6_000L, 45_000L))
            }.onFailure {
                Log.w(TAG, "Failed to display floating prayer banner overlay", it)
            }
        }
    }

    private fun hideFloatingPrayerBanner() {
        mainHandler.post { hideFloatingPrayerBannerImmediate() }
    }

    private fun hideFloatingPrayerBannerImmediate() {
        prayerBannerDismissRunnable?.let { mainHandler.removeCallbacks(it) }
        prayerBannerDismissRunnable = null
        val view = prayerBannerView
        if (view != null) {
            runCatching { windowManager?.removeView(view) }
            prayerBannerView = null
        }
    }

    private fun updateGlobalNightDim(active: Boolean, alpha: Float) {
        mainHandler.post {
            val wm = windowManager ?: return@post
            if (!active || alpha <= 0.01f) {
                nightDimOverlayView?.let { v ->
                    runCatching { wm.removeView(v) }
                }
                nightDimOverlayView = null
                return@post
            }

            val clampedAlphaInt = (alpha.coerceIn(0.05f, 0.70f) * 255f).toInt()
            // Warm eye-comfort amber-obsidian tint (blocks harsh blue glare at night)
            val tintColor = Color.argb(clampedAlphaInt, 22, 10, 2)

            val existing = nightDimOverlayView
            if (existing != null) {
                existing.setBackgroundColor(tintColor)
                return@post
            }

            val scrim = View(this).apply {
                setBackgroundColor(tintColor)
            }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            )
            runCatching {
                wm.addView(scrim, params)
                nightDimOverlayView = scrim
            }.onFailure {
                Log.w(TAG, "Could not attach global night dim filter", it)
            }
        }
    }

    private fun openNetworkSettings() {
        runCatching {
            val intent = Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        }.onFailure {
            runCatching {
                startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    private fun toggleMouseOverlay() {
        if (MouseControlBus.isGlobalMouseActive.value) {
            hideCursorOverlay()
        } else {
            showCursorOverlay()
        }
    }

    private fun updateScreenBounds() {
        val dm = resources.displayMetrics
        screenW = dm.widthPixels.coerceAtLeast(320)
        screenH = dm.heightPixels.coerceAtLeast(240)
    }

    @Suppress("RtlHardcoded")
    private fun showCursorOverlay() {
        mainHandler.post {
            if (cursorView != null) {
                MouseControlBus.setGlobalMouseActive(true)
                return@post
            }
            updateScreenBounds()
            cursorX = cursorX.coerceIn(24f, (screenW - 24).toFloat())
            cursorY = cursorY.coerceIn(24f, (screenH - 24).toFloat())
            val wm = windowManager ?: return@post
            val view = CursorOverlayView(this)
            val sizePx = (48 * resources.displayMetrics.density).toInt()
            val params = WindowManager.LayoutParams(
                sizePx,
                sizePx,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            ).apply {
                // CRITICAL: Always use Gravity.LEFT (NOT Gravity.START) so RTL Arabic TVs never invert or push the cursor off-screen!
                gravity = Gravity.TOP or Gravity.LEFT
                x = cursorX.toInt() - sizePx / 2
                y = cursorY.toInt() - sizePx / 2
            }
            runCatching {
                wm.addView(view, params)
                cursorView = view
                cursorParams = params
                MouseControlBus.setGlobalMouseActive(true)
            }.onFailure {
                Log.e(TAG, "Failed to attach virtual mouse overlay", it)
            }
        }
    }

    private fun hideCursorOverlay() {
        mainHandler.post {
            val wm = windowManager
            val view = cursorView
            if (wm != null && view != null) {
                runCatching { wm.removeView(view) }
            }
            cursorView = null
            cursorParams = null
            MouseControlBus.setGlobalMouseActive(false)
        }
    }

    private fun moveCursor(dx: Float, dy: Float) {
        mainHandler.post {
            updateScreenBounds()
            cursorX = (cursorX + dx).coerceIn(8f, (screenW - 8).toFloat())
            cursorY = (cursorY + dy).coerceIn(8f, (screenH - 8).toFloat())
            val view = cursorView ?: return@post
            val params = cursorParams ?: return@post
            params.x = (cursorX - params.width / 2f).toInt()
            params.y = (cursorY - params.height / 2f).toInt()
            runCatching { windowManager?.updateViewLayout(view, params) }
        }
    }

    private fun performTouchClick(x: Float, y: Float) {
        cursorView?.flashClick()
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 45L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        dispatchGesture(gesture, null, null)
    }

    private fun performScrollGesture(scrollDown: Boolean) {
        updateScreenBounds()
        val startX = cursorX.coerceIn(screenW * 0.2f, screenW * 0.8f)
        val startY = if (scrollDown) screenH * 0.70f else screenH * 0.30f
        val endY = if (scrollDown) screenH * 0.25f else screenH * 0.75f
        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(startX, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 260L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        dispatchGesture(gesture, null, null)
    }

    /**
     * Injects Arabic or English text directly into the currently focused editable field
     * inside ANY external TV app (YouTube, SmartTube, Chrome, Settings, etc.).
     */
    private fun injectTextIntoFocusedExternalNode(mode: String, text: String) {
        mainHandler.post {
            runCatching {
                val target = findFocusedEditableNode() ?: return@post
                when (mode.uppercase()) {
                    "SET" -> applyTextToNode(target, text)
                    "CLEAR" -> applyTextToNode(target, "")
                    "BACKSPACE" -> {
                        val existing = target.text?.toString().orEmpty()
                        val next = if (existing.isNotEmpty()) existing.dropLast(1) else ""
                        applyTextToNode(target, next)
                    }
                    "SUBMIT" -> {
                        if (text.isNotEmpty()) {
                            applyTextToNode(target, text)
                        }
                        var submitted = false
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            submitted = target.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
                        }
                        if (!submitted) {
                            target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                        }
                    }
                }
            }.onFailure {
                Log.w(TAG, "External text injection failed", it)
            }
        }
    }

    private fun applyTextToNode(node: AccessibilityNodeInfo, value: String): Boolean {
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value)
        }
        if (node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
            return true
        }
        return runCatching {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
            cm.setPrimaryClip(ClipData.newPlainText("OfoqKeyboard", value))
            val curLen = node.text?.length ?: 0
            if (curLen > 0) {
                val selArgs = Bundle().apply {
                    putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, 0)
                    putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, curLen)
                }
                node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, selArgs)
            }
            if (value.isEmpty()) {
                node.performAction(AccessibilityNodeInfo.ACTION_CUT)
            } else {
                node.performAction(AccessibilityNodeInfo.ACTION_PASTE)
            }
        }.getOrDefault(false)
    }

    private fun findFocusedEditableNode(): AccessibilityNodeInfo? {
        val direct = findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        if (direct != null && (direct.isEditable || direct.actionList.any { it.id == AccessibilityNodeInfo.ACTION_SET_TEXT })) {
            return direct
        }
        val root = rootInActiveWindow ?: return direct
        return searchEditableNode(root, preferFocused = true)
            ?: searchEditableNode(root, preferFocused = false)
            ?: direct
    }

    private fun searchEditableNode(node: AccessibilityNodeInfo?, preferFocused: Boolean): AccessibilityNodeInfo? {
        if (node == null) return null
        val isEditable = node.isEditable ||
            node.className?.toString()?.contains("EditText", ignoreCase = true) == true
        if (isEditable && (!preferFocused || node.isFocused)) {
            return node
        }
        for (i in 0 until node.childCount) {
            val found = searchEditableNode(node.getChild(i), preferFocused)
            if (found != null) return found
        }
        return null
    }

    private class CursorOverlayView(context: Context) : View(context) {
        private var isFlashing = false
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#38BDF8")
            style = Paint.Style.STROKE
            strokeWidth = 5f
        }
        private val outerWhitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F5FFFFFF")
            style = Paint.Style.FILL
        }
        private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5538BDF8")
            style = Paint.Style.FILL
        }

        fun flashClick() {
            isFlashing = true
            invalidate()
            postDelayed({
                isFlashing = false
                invalidate()
            }, 160L)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val r = (minOf(width, height) / 2f) - 4f
            canvas.drawCircle(cx, cy, if (isFlashing) r else r * 0.84f, haloPaint)
            canvas.drawCircle(cx, cy, r * 0.62f, ringPaint)
            canvas.drawCircle(cx, cy, r * 0.68f, outerWhitePaint)
            canvas.drawCircle(cx, cy, r * 0.26f, fillPaint)
        }
    }
}
