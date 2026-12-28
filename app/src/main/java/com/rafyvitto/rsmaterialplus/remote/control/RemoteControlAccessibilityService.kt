package com.rafyvitto.rsmaterialplus.remote.control

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.rafyvitto.rsmaterialplus.remote.protocol.MessageProto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

/**
 * Full-control Android AccessibilityService modeled on RustDesk's `InputService.kt`.
 * Executes remote touches, drags, long-presses, scroll swipes, text input, volume keys,
 * and Android system navigation actions (Back, Home, Recents, Notifications, Lock, Power).
 */
class RemoteControlAccessibilityService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager by lazy { getSystemService(AUDIO_SERVICE) as AudioManager }

    private var pointerDown = false
    private var lastX = 0f
    private var lastY = 0f
    private var downStartTimeMs = 0L
    private var dragPath: Path? = null
    private var dragStarted = false
    private var activeStroke: GestureDescription.StrokeDescription? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
        Log.i(TAG, "RemoteControlAccessibilityService connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instance === this) instance = null
        _isConnected.value = false
        super.onDestroy()
    }

    /**
     * Dispatches a RustDesk `MouseEvent` translated from encoded video coordinates into physical screen pixels.
     */
    fun handleMouseEvent(event: MessageProto.MouseEvent, scaleX: Float, scaleY: Float) {
        mainHandler.post {
            val sx = (event.x * scaleX).coerceAtLeast(0f)
            val sy = (event.y * scaleY).coerceAtLeast(0f)
            val mask = event.mask

            when (mask) {
                MessageProto.MouseEvent.MOUSE_TYPE_WHEEL -> {
                    if (event.y != 0) {
                        val deltaY = if (event.y < 0) -SCROLL_STEP_PX else SCROLL_STEP_PX
                        val startY = lastY.coerceAtLeast(SCROLL_STEP_PX + 20f)
                        dispatchSwipe(lastX.coerceAtLeast(100f), startY, lastX.coerceAtLeast(100f), (startY + deltaY).coerceAtLeast(10f), 90L)
                    }
                }
                MessageProto.MouseEvent.RIGHT_UP -> {
                    dispatchTap(sx, sy, durationMs = 650L)
                }
                MessageProto.MouseEvent.BACK_UP -> {
                    performGlobalAction(GLOBAL_ACTION_BACK)
                }
                MessageProto.MouseEvent.WHEEL_BUTTON_UP -> {
                    performGlobalAction(GLOBAL_ACTION_HOME)
                }
                MessageProto.MouseEvent.LEFT_DOWN -> {
                    pointerDown = true
                    dragStarted = false
                    downStartTimeMs = System.currentTimeMillis()
                    lastX = sx
                    lastY = sy
                    activeStroke = null
                    dragPath = Path().apply { moveTo(sx, sy) }
                }
                0, MessageProto.MouseEvent.LEFT_MOVE -> {
                    if (pointerDown) {
                        val dx = abs(sx - lastX)
                        val dy = abs(sy - lastY)
                        if (dx > 2f || dy > 2f) {
                            if (!dragStarted && (dx > 8f || dy > 8f)) {
                                dragStarted = true
                                startContinuingStroke(lastX, lastY, sx, sy)
                            } else if (dragStarted) {
                                continueStroke(lastX, lastY, sx, sy)
                            }
                            lastX = sx
                            lastY = sy
                        }
                    } else {
                        lastX = sx
                        lastY = sy
                    }
                }
                MessageProto.MouseEvent.LEFT_UP -> {
                    if (pointerDown) {
                        pointerDown = false
                        val heldMs = (System.currentTimeMillis() - downStartTimeMs).coerceIn(40L, 1200L)
                        if (dragStarted) {
                            endContinuingStroke(lastX, lastY, sx, sy)
                        } else {
                            dispatchTap(sx, sy, durationMs = if (heldMs > 380L) heldMs else 55L)
                        }
                        dragStarted = false
                        dragPath = null
                    }
                }
                else -> {
                    // Legacy RustDesk wheel masks
                    if (mask == 523331) {
                        val y0 = lastY.coerceAtLeast(150f)
                        dispatchSwipe(lastX.coerceAtLeast(100f), y0, lastX.coerceAtLeast(100f), (y0 - SCROLL_STEP_PX).coerceAtLeast(10f), 90L)
                    } else if (mask == 963) {
                        val y0 = lastY.coerceAtLeast(150f)
                        dispatchSwipe(lastX.coerceAtLeast(100f), y0, lastX.coerceAtLeast(100f), y0 + SCROLL_STEP_PX, 90L)
                    }
                }
            }
        }
    }

    /**
     * Dispatches a RustDesk `KeyEvent` (system navigation, volume, lock, backspace, enter, or Unicode text).
     */
    fun handleKeyEvent(event: MessageProto.KeyEvent) {
        if (!event.down && !event.press) return
        mainHandler.post {
            event.controlKey?.let { key ->
                when (key) {
                    MessageProto.ControlKey.ESCAPE -> performGlobalAction(GLOBAL_ACTION_BACK)
                    MessageProto.ControlKey.HOME -> performGlobalAction(GLOBAL_ACTION_HOME)
                    MessageProto.ControlKey.META -> performGlobalAction(GLOBAL_ACTION_RECENTS)
                    MessageProto.ControlKey.LOCK_SCREEN -> {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
                        }
                    }
                    MessageProto.ControlKey.POWER -> performGlobalAction(GLOBAL_ACTION_POWER_DIALOG)
                    MessageProto.ControlKey.VOLUME_UP -> {
                        audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                    }
                    MessageProto.ControlKey.VOLUME_DOWN -> {
                        audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                    }
                    MessageProto.ControlKey.VOLUME_MUTE -> {
                        audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_TOGGLE_MUTE, AudioManager.FLAG_SHOW_UI)
                    }
                    MessageProto.ControlKey.BACKSPACE -> deleteBackwardChar()
                    MessageProto.ControlKey.SPACE -> commitText(" ")
                    MessageProto.ControlKey.RETURN -> commitNewlineOrImeAction()
                    MessageProto.ControlKey.TAB -> commitText("\t")
                    else -> Unit
                }
                return@post
            }

            event.seq?.takeIf { it.isNotEmpty() }?.let { seq ->
                commitText(seq)
                return@post
            }

            event.unicode?.takeIf { it > 0 }?.let { cp ->
                val str = runCatching { String(Character.toChars(cp)) }.getOrNull()
                if (!str.isNullOrEmpty()) commitText(str)
                return@post
            }

            event.chr?.takeIf { it in 32..126 }?.let { ch ->
                commitText(ch.toChar().toString())
            }
        }
    }

    fun performSystemAction(action: Int): Boolean = performGlobalAction(action)

    private fun startContinuingStroke(x0: Float, y0: Float, x1: Float, y1: Float) {
        val path = Path().apply {
            moveTo(x0, y0)
            lineTo(x1, y1)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 40L, true)
        activeStroke = stroke
        dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    private fun continueStroke(x0: Float, y0: Float, x1: Float, y1: Float) {
        val prev = activeStroke ?: return startContinuingStroke(x0, y0, x1, y1)
        val path = Path().apply {
            moveTo(x0, y0)
            lineTo(x1, y1)
        }
        val next = prev.continueStroke(path, 0L, 40L, true)
        activeStroke = next
        dispatchGesture(GestureDescription.Builder().addStroke(next).build(), null, null)
    }

    private fun endContinuingStroke(x0: Float, y0: Float, x1: Float, y1: Float) {
        val prev = activeStroke
        activeStroke = null
        val path = Path().apply {
            moveTo(x0, y0)
            lineTo(x1, y1)
        }
        val finalStroke = if (prev != null) {
            prev.continueStroke(path, 0L, 30L, false)
        } else {
            GestureDescription.StrokeDescription(path, 0L, 40L)
        }
        dispatchGesture(GestureDescription.Builder().addStroke(finalStroke).build(), null, null)
    }

    private fun dispatchTap(x: Float, y: Float, durationMs: Long) {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceAtLeast(25L))
        dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    private fun dispatchSwipe(x0: Float, y0: Float, x1: Float, y1: Float, durationMs: Long) {
        val path = Path().apply {
            moveTo(x0, y0)
            lineTo(x1, y1)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs)
        dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    private fun commitText(text: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val ic = inputMethod?.currentInputConnection
            if (ic != null) {
                ic.commitText(text, 1, null)
                return
            }
        }
        val node = findFocusedEditableNode() ?: return
        val existing = node.text?.toString().orEmpty()
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, existing + text)
        }
        node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private fun deleteBackwardChar() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val ic = inputMethod?.currentInputConnection
            if (ic != null) {
                ic.deleteSurroundingText(1, 0)
                return
            }
        }
        val node = findFocusedEditableNode() ?: return
        val existing = node.text?.toString().orEmpty()
        if (existing.isEmpty()) return
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, existing.dropLast(1))
        }
        node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private fun commitNewlineOrImeAction() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val ic = inputMethod?.currentInputConnection
            if (ic != null) {
                ic.performEditorAction(android.view.inputmethod.EditorInfo.IME_ACTION_DONE)
                return
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            findFocusedEditableNode()?.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
        } else {
            commitText("\n")
        }
    }

    private fun findFocusedEditableNode(): AccessibilityNodeInfo? {
        val focused = findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        if (focused != null && focused.isEditable) return focused
        return rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.takeIf { it.isEditable }
    }

    companion object {
        private const val TAG = "RemoteControlA11y"
        private const val SCROLL_STEP_PX = 140f

        @Volatile
        var instance: RemoteControlAccessibilityService? = null
            private set

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun isEnabledInSettings(context: Context): Boolean {
            if (_isConnected.value) return true
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ).orEmpty()
            val expected = "${context.packageName}/${RemoteControlAccessibilityService::class.java.name}"
            val shortExpected = "${context.packageName}/.remote.control.RemoteControlAccessibilityService"
            return enabled.contains(expected) || enabled.contains(shortExpected)
        }
    }
}
