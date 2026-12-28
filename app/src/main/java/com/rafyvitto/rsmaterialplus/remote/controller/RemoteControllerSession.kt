package com.rafyvitto.rsmaterialplus.remote.controller

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.util.Log
import android.view.Surface
import com.rafyvitto.rsmaterialplus.remote.network.ConnectedControllerSession
import com.rafyvitto.rsmaterialplus.remote.protocol.MessageProto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

data class ControllerSessionState(
    val targetId: String = "",
    val peerName: String = "",
    val peerPlatform: String = "Android",
    val secured: Boolean = false,
    val directLan: Boolean = false,
    val videoWidth: Int = 720,
    val videoHeight: Int = 1280,
    val hasFirstFrame: Boolean = false,
    val fps: Int = 0,
    val codecLabel: String = "H.264",
    val latencyMs: Long? = null,
    val disconnectedReason: String? = null,
    val lastClipboardReceived: String? = null,
)

/**
 * Active remote control session from the Controller side:
 * - Feeds hardware low-latency [RemoteVideoDecoder] without triggering per-frame Compose recompositions
 * - Publishes live FPS / codec / latency stats at 1 Hz
 * - Coalesces rapid `LEFT_MOVE` pointer events to 60 Hz while keeping taps/releases instant
 */
class RemoteControllerSession(
    private val context: Context,
    private val connected: ConnectedControllerSession,
    private val onClosed: (String?) -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val outgoing = Channel<MessageProto.RustDeskMessage>(capacity = 128)
    private val primaryDisplay = connected.peerInfo.displays.getOrNull(connected.peerInfo.currentDisplay)
        ?: connected.peerInfo.displays.firstOrNull()

    private val frameCounter = AtomicLong(0L)
    @Volatile
    private var lastCodec: MessageProto.VideoCodec = MessageProto.VideoCodec.H264
    @Volatile
    private var lastMoveSentMs: Long = 0L

    private val _state = MutableStateFlow(
        ControllerSessionState(
            targetId = connected.targetId,
            peerName = connected.peerInfo.hostname.ifBlank { connected.peerInfo.username.ifBlank { connected.targetId } },
            peerPlatform = connected.peerInfo.platform.ifBlank { "Android" },
            secured = connected.secured,
            directLan = connected.directLan,
            videoWidth = (primaryDisplay?.width ?: 720).coerceAtLeast(320),
            videoHeight = (primaryDisplay?.height ?: 1280).coerceAtLeast(320),
        ),
    )
    val state: StateFlow<ControllerSessionState> = _state.asStateFlow()

    val decoder = RemoteVideoDecoder { w, h ->
        _state.update { it.copy(videoWidth = w, videoHeight = h) }
    }

    private var closed = false
    private var readerJob: Job? = null

    fun start() {
        // Outgoing command writer
        scope.launch {
            for (msg in outgoing) {
                runCatching { connected.stream.sendMessage(msg) }.onFailure {
                    closeInternal("Connection lost")
                    return@launch
                }
            }
        }

        // 1 Hz stats ticker (avoids 30-60 Hz Compose recompositions on the UI thread!)
        scope.launch {
            var prevFrames = 0L
            while (isActive && !closed) {
                delay(1_000L)
                val nowFrames = frameCounter.get()
                val fps = (nowFrames - prevFrames).toInt().coerceAtLeast(0)
                prevFrames = nowFrames
                val codecName = when (lastCodec) {
                    MessageProto.VideoCodec.H265 -> "H.265"
                    MessageProto.VideoCodec.H264 -> "H.264"
                    MessageProto.VideoCodec.VP9 -> "VP9"
                    MessageProto.VideoCodec.VP8 -> "VP8"
                    else -> "Video"
                }
                _state.update {
                    if (it.fps != fps || it.codecLabel != codecName) {
                        it.copy(fps = fps, codecLabel = codecName)
                    } else it
                }
            }
        }

        // Periodic latency ping (every 3s)
        scope.launch {
            while (isActive && !closed) {
                delay(3_000L)
                outgoing.trySend(
                    MessageProto.RustDeskMessage.OfTestDelay(
                        MessageProto.TestDelay(time = System.currentTimeMillis(), fromClient = true),
                    ),
                )
            }
        }

        // Incoming stream reader
        readerJob = scope.launch {
            var reason: String? = null
            try {
                while (isActive && !closed) {
                    val msg = connected.stream.readMessage() ?: break
                    when (msg) {
                        is MessageProto.RustDeskMessage.OfVideoFrame -> {
                            val vf = msg.msg
                            lastCodec = vf.codec
                            for (frame in vf.frames) {
                                decoder.decodeFrame(vf.codec, frame)
                                val total = frameCounter.incrementAndGet()
                                if (total == 1L) {
                                    _state.update { it.copy(hasFirstFrame = true) }
                                }
                            }
                        }
                        is MessageProto.RustDeskMessage.OfTestDelay -> {
                            val td = msg.msg
                            if (td.fromClient && td.time > 0L) {
                                val rtt = (System.currentTimeMillis() - td.time).coerceIn(1L, 9999L)
                                _state.update { it.copy(latencyMs = rtt) }
                            } else {
                                outgoing.trySend(msg)
                            }
                        }
                        is MessageProto.RustDeskMessage.OfClipboard -> {
                            if (msg.msg.format == 0 && !msg.msg.compress) {
                                val text = msg.msg.content.toString(Charsets.UTF_8)
                                if (text.isNotEmpty()) {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("Remote Device", text))
                                    _state.update { it.copy(lastClipboardReceived = text) }
                                }
                            }
                        }
                        is MessageProto.RustDeskMessage.OfMisc -> {
                            if (msg.msg is MessageProto.Misc.CloseReason) {
                                reason = msg.msg.reason.ifBlank { "Session ended by remote device" }
                                break
                            }
                        }
                        else -> Unit
                    }
                }
            } catch (e: Exception) {
                if (!closed) {
                    Log.i(TAG, "Controller read loop ended: ${e.message}")
                    reason = e.message ?: "Disconnected"
                }
            } finally {
                closeInternal(reason)
            }
        }
    }

    fun attachSurface(surface: Surface) {
        val s = _state.value
        decoder.attachSurface(surface, s.videoWidth, s.videoHeight)
        requestRefreshVideo()
    }

    fun detachSurface() {
        decoder.detachSurface()
    }

    fun sendTouchDown(x: Int, y: Int) {
        lastMoveSentMs = System.currentTimeMillis()
        outgoing.trySend(
            MessageProto.RustDeskMessage.OfMouseEvent(
                MessageProto.MouseEvent(MessageProto.MouseEvent.LEFT_DOWN, x, y),
            ),
        )
    }

    fun sendTouchMove(x: Int, y: Int) {
        // Coalesce high-refresh (120-240 Hz) pointer samples to ~60 Hz to avoid clogging TCP
        val now = System.currentTimeMillis()
        if (now - lastMoveSentMs < 16L) return
        lastMoveSentMs = now
        outgoing.trySend(
            MessageProto.RustDeskMessage.OfMouseEvent(
                MessageProto.MouseEvent(MessageProto.MouseEvent.LEFT_MOVE, x, y),
            ),
        )
    }

    fun sendTouchUp(x: Int, y: Int) {
        outgoing.trySend(
            MessageProto.RustDeskMessage.OfMouseEvent(
                MessageProto.MouseEvent(MessageProto.MouseEvent.LEFT_UP, x, y),
            ),
        )
    }

    fun sendLongPress(x: Int, y: Int) {
        outgoing.trySend(
            MessageProto.RustDeskMessage.OfMouseEvent(
                MessageProto.MouseEvent(MessageProto.MouseEvent.RIGHT_UP, x, y),
            ),
        )
    }

    fun sendScroll(deltaY: Int) {
        outgoing.trySend(
            MessageProto.RustDeskMessage.OfMouseEvent(
                MessageProto.MouseEvent(MessageProto.MouseEvent.MOUSE_TYPE_WHEEL, 0, deltaY),
            ),
        )
    }

    fun sendControlKey(key: MessageProto.ControlKey) {
        outgoing.trySend(
            MessageProto.RustDeskMessage.OfKeyEvent(
                MessageProto.KeyEvent(down = true, press = true, controlKey = key),
            ),
        )
    }

    fun sendText(text: String) {
        if (text.isEmpty()) return
        outgoing.trySend(
            MessageProto.RustDeskMessage.OfKeyEvent(
                MessageProto.KeyEvent(down = true, press = true, seq = text),
            ),
        )
    }

    fun sendClipboard(text: String) {
        if (text.isEmpty()) return
        outgoing.trySend(
            MessageProto.RustDeskMessage.OfClipboard(
                MessageProto.Clipboard(compress = false, content = text.toByteArray(Charsets.UTF_8), format = 0),
            ),
        )
    }

    fun requestRefreshVideo() {
        outgoing.trySend(MessageProto.RustDeskMessage.OfMisc(MessageProto.Misc.RefreshVideo))
    }

    fun disconnect() {
        outgoing.trySend(MessageProto.RustDeskMessage.OfMisc(MessageProto.Misc.CloseReason("Disconnected by controller")))
        closeInternal(null)
    }

    private fun closeInternal(reason: String?) {
        if (closed) return
        closed = true
        _state.update { it.copy(disconnectedReason = reason) }
        decoder.release()
        outgoing.close()
        connected.stream.close()
        readerJob?.cancel()
        scope.cancel()
        onClosed(reason)
    }

    companion object {
        private const val TAG = "RemoteControllerSess"
    }
}
