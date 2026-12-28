package com.rafyvitto.rsmaterialplus.remote.controller

import android.media.MediaCodec
import android.media.MediaCodecList
import android.media.MediaFormat
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.util.Log
import android.view.Surface
import com.rafyvitto.rsmaterialplus.remote.protocol.MessageProto
import java.util.ArrayDeque
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Low-latency asynchronous hardware `MediaCodec` decoder supporting H.265 (HEVC), H.264, VP8, and VP9.
 * Enables `KEY_LOW_LATENCY`, realtime priority, and high operating rate to eliminate Qualcomm/MediaTek
 * multi-frame reorder buffering, and immediately renders decoded frames via `MediaCodec.Callback`.
 */
class RemoteVideoDecoder(
    private val onVideoSizeChanged: (width: Int, height: Int) -> Unit,
) {
    private val lock = Any()
    private val released = AtomicBoolean(false)

    private var surface: Surface? = null
    private var codec: MediaCodec? = null
    private var activeCodecType: MessageProto.VideoCodec? = null
    private var configuredWidth = 720
    private var configuredHeight = 1280
    private var lastKeyFrame: Pair<MessageProto.VideoCodec, MessageProto.EncodedVideoFrame>? = null

    private var callbackThread: HandlerThread? = null
    private val availableInputBuffers = ArrayDeque<Int>()
    private val pendingFrames = ArrayDeque<MessageProto.EncodedVideoFrame>()

    fun attachSurface(newSurface: Surface, initialWidth: Int, initialHeight: Int) {
        synchronized(lock) {
            if (released.get()) return
            configuredWidth = initialWidth.coerceAtLeast(320)
            configuredHeight = initialHeight.coerceAtLeast(320)
            surface = newSurface
            val pending = lastKeyFrame
            if (pending != null) {
                startCodecLocked(pending.first, newSurface)
                enqueueFrameLocked(pending.second)
            }
        }
    }

    fun detachSurface() {
        synchronized(lock) {
            stopCodecLocked()
            surface = null
        }
    }

    fun decodeFrame(codecType: MessageProto.VideoCodec, frame: MessageProto.EncodedVideoFrame) {
        if (frame.data.isEmpty() || released.get()) return
        synchronized(lock) {
            if (frame.key) {
                lastKeyFrame = codecType to frame
            }
            val currentSurface = surface ?: return
            if (codec == null || activeCodecType != codecType) {
                startCodecLocked(codecType, currentSurface)
            }
            enqueueFrameLocked(frame)
        }
    }

    private fun startCodecLocked(codecType: MessageProto.VideoCodec, targetSurface: Surface) {
        stopCodecLocked()
        val mime = when (codecType) {
            MessageProto.VideoCodec.H264 -> MediaFormat.MIMETYPE_VIDEO_AVC
            MessageProto.VideoCodec.H265 -> MediaFormat.MIMETYPE_VIDEO_HEVC
            MessageProto.VideoCodec.VP8 -> MediaFormat.MIMETYPE_VIDEO_VP8
            MessageProto.VideoCodec.VP9 -> MediaFormat.MIMETYPE_VIDEO_VP9
            else -> MediaFormat.MIMETYPE_VIDEO_AVC
        }
        val cbThread = HandlerThread("RS-Decoder-CB", Process.THREAD_PRIORITY_URGENT_DISPLAY).apply { start() }
        val cbHandler = Handler(cbThread.looper)

        val attempts = listOf(
            buildDecoderFormat(mime, aggressiveLowLatency = true),
            buildDecoderFormat(mime, aggressiveLowLatency = false),
        )
        for (format in attempts) {
            var dec: MediaCodec? = null
            try {
                dec = MediaCodec.createDecoderByType(mime)
                dec.setCallback(decoderCallback, cbHandler)
                dec.configure(format, targetSurface, null, 0)
                dec.start()
                codec = dec
                activeCodecType = codecType
                callbackThread = cbThread
                Log.i(TAG, "Started low-latency ${codecType.name} decoder ${configuredWidth}x${configuredHeight}")
                return
            } catch (e: Exception) {
                Log.w(TAG, "Decoder config attempt failed for $mime: ${e.message}")
                runCatching { dec?.release() }
            }
        }
        runCatching { cbThread.quitSafely() }
    }

    private fun buildDecoderFormat(mime: String, aggressiveLowLatency: Boolean): MediaFormat =
        MediaFormat.createVideoFormat(mime, configuredWidth, configuredHeight).apply {
            setInteger(MediaFormat.KEY_PRIORITY, 0) // Realtime priority
            if (aggressiveLowLatency) {
                setInteger(MediaFormat.KEY_OPERATING_RATE, Short.MAX_VALUE.toInt())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    // Eliminates 3-6 frame hardware reorder buffer lag on Snapdragon / Exynos / MediaTek
                    setInteger(MediaFormat.KEY_LOW_LATENCY, 1)
                }
            }
        }

    private fun enqueueFrameLocked(frame: MessageProto.EncodedVideoFrame) {
        // Keep queue short for live control: if a fresh keyframe arrives while backed up, drop stale frames
        if (frame.key && pendingFrames.size > 2) {
            pendingFrames.clear()
        } else if (pendingFrames.size >= MAX_PENDING_FRAMES) {
            // Never accumulate multi-second decoder lag
            return
        }
        pendingFrames.addLast(frame)
        drainInputQueueLocked()
    }

    private fun drainInputQueueLocked() {
        val dec = codec ?: return
        while (availableInputBuffers.isNotEmpty() && pendingFrames.isNotEmpty()) {
            val idx = availableInputBuffers.removeFirst()
            val frame = pendingFrames.removeFirst()
            try {
                val buf = dec.getInputBuffer(idx)
                if (buf != null && frame.data.size <= buf.capacity()) {
                    buf.clear()
                    buf.put(frame.data)
                    val flags = if (frame.key) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
                    dec.queueInputBuffer(idx, 0, frame.data.size, frame.pts * 1000L, flags)
                } else {
                    dec.queueInputBuffer(idx, 0, 0, 0L, 0)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Decoder queueInputBuffer error: ${e.message}")
                break
            }
        }
    }

    private val decoderCallback = object : MediaCodec.Callback() {
        override fun onInputBufferAvailable(mc: MediaCodec, index: Int) {
            synchronized(lock) {
                if (released.get() || codec !== mc) return
                availableInputBuffers.addLast(index)
                drainInputQueueLocked()
            }
        }

        override fun onOutputBufferAvailable(mc: MediaCodec, index: Int, info: MediaCodec.BufferInfo) {
            try {
                // Render immediately onto the SurfaceView without pacing delay
                mc.releaseOutputBuffer(index, true)
            } catch (_: IllegalStateException) {
                // Codec already stopped/released
            }
        }

        override fun onError(mc: MediaCodec, e: MediaCodec.CodecException) {
            Log.e(TAG, "Decoder runtime error: ${e.message}")
        }

        override fun onOutputFormatChanged(mc: MediaCodec, format: MediaFormat) {
            val w = if (format.containsKey(MediaFormat.KEY_WIDTH)) format.getInteger(MediaFormat.KEY_WIDTH) else 0
            val h = if (format.containsKey(MediaFormat.KEY_HEIGHT)) format.getInteger(MediaFormat.KEY_HEIGHT) else 0
            if (w > 0 && h > 0) {
                configuredWidth = w
                configuredHeight = h
                onVideoSizeChanged(w, h)
            }
        }
    }

    private fun stopCodecLocked() {
        val old = codec
        codec = null
        activeCodecType = null
        availableInputBuffers.clear()
        pendingFrames.clear()
        runCatching { old?.stop() }
        runCatching { old?.release() }
        runCatching { callbackThread?.quitSafely() }
        callbackThread = null
    }

    fun release() {
        if (!released.compareAndSet(false, true)) return
        synchronized(lock) {
            stopCodecLocked()
            surface = null
            lastKeyFrame = null
        }
    }

    companion object {
        private const val TAG = "RemoteVideoDecoder"
        private const val MAX_PENDING_FRAMES = 8

        fun hasHardwareDecoder(mime: String): Boolean {
            val list = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
            return list.any { info ->
                if (info.isEncoder) return@any false
                if (!info.supportedTypes.any { it.equals(mime, ignoreCase = true) }) return@any false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    info.isHardwareAccelerated
                } else {
                    !info.name.startsWith("OMX.google.", ignoreCase = true) &&
                        !info.name.startsWith("c2.android.", ignoreCase = true)
                }
            }
        }
    }
}
