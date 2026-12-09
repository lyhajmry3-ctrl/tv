package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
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

    private var cursorX = 640f
    private var cursorY = 360f
    private var screenW = 1280
    private var screenH = 720
    private var holdStreak = 0
    private var lastMoveTimeMs = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        // Hydrate saved custom remote key mappings immediately (works even after TV reboot!)
        MouseControlBus.loadSettings(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        updateScreenBounds()
        cursorX = screenW / 2f
        cursorY = screenH / 2f
        MouseControlBus.setServiceRunning(true)

        serviceScope.launch {
            MouseControlBus.actions.collect { event ->
                MouseControlBus.notifyUserInteraction()
                when (event) {
                    is MouseActionEvent.Toggle -> toggleMouseOverlay()
                    is MouseActionEvent.Move -> {
                        if (!MouseControlBus.isGlobalMouseActive.value) showCursorOverlay()
                        moveCursor(event.dx, event.dy)
                    }
                    is MouseActionEvent.Click -> {
                        if (!MouseControlBus.isGlobalMouseActive.value) showCursorOverlay()
                        performTouchClick(cursorX, cursorY)
                    }
                    is MouseActionEvent.Scroll -> {
                        if (!MouseControlBus.isGlobalMouseActive.value) showCursorOverlay()
                        performScrollGesture(event.scrollDown)
                    }
                    is MouseActionEvent.GlobalAction -> {
                        performGlobalAction(event.actionId)
                    }
                    is MouseActionEvent.InjectText -> {
                        injectTextIntoFocusedExternalNode(event.mode, event.text)
                    }
                }
            }
        }
        Log.d(TAG, "Ofoq Virtual Mouse Accessibility Service connected.")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Not needed; we intercept hardware remote keys and inject touch gestures on demand.
    }

    override fun onInterrupt() {
        hideCursorOverlay()
    }

    override fun onDestroy() {
        hideCursorOverlay()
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
                    "SET" -> {
                        applyTextToNode(target, text)
                    }
                    "CLEAR" -> {
                        applyTextToNode(target, "")
                    }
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
        // Fallback for WebViews & legacy Chinese TV apps: select all + clipboard paste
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
