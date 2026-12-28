package com.rafyvitto.rsmaterialplus.remote.host

import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.media.projection.MediaProjection
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.Process
import android.util.Log
import android.view.Surface
import com.rafyvitto.rsmaterialplus.data.StreamQuality
import com.rafyvitto.rsmaterialplus.remote.protocol.MessageProto
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Low-latency hardware screen encoder (`MediaProjection` -> `VirtualDisplay` -> `MediaCodec`)
 * supporting both HEVC (H.265) and AVC (H.264) with zero B-frames, realtime priority, scaled DPI,
 * BT.709 full-range color, async callback output, and runtime adaptive bitrate control.
 */
class ScreenCaptureEncoder(
    private val mediaProjection: MediaProjection,
    val physicalWidth: Int,
    val physicalHeight: Int,
    private val densityDpi: Int,
    private val quality: StreamQuality,
    private val preferHevc: Boolean = true,
    private val onStopped: () -> Unit,
) {
    val encodeWidth: Int
    val encodeHeight: Int
    private val scaledDpi: Int

    @Volatile
    var activeCodec: MessageProto.VideoCodec = MessageProto.VideoCodec.H264
        private set

    @Volatile
    var currentBitrateBps: Int = quality.bitrateBps
        private set

    init {
        val ratio = quality.maxWidth.toFloat() / physicalWidth.coerceAtLeast(1).toFloat()
        val scale = ratio.coerceAtMost(1f)
        // Multiple of 16 ensures compatibility across all Qualcomm/Exynos/MediaTek hardware encoders
        encodeWidth = (((physicalWidth * scale).toInt() / 16) * 16).coerceAtLeast(320)
        encodeHeight = (((physicalHeight * scale).toInt() / 16) * 16).coerceAtLeast(320)
        scaledDpi = (densityDpi * scale).toInt().coerceIn(120, densityDpi.coerceAtLeast(160))
    }

    private val running = AtomicBoolean(false)
    private val listeners = CopyOnWriteArrayList<(MessageProto.EncodedVideoFrame) -> Unit>()

    private var codec: MediaCodec? = null
    private var inputSurface: Surface? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var callbackThread: HandlerThread? = null

    @Volatile
    private var csdConfig: ByteArray? = null

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            Log.i(TAG, "MediaProjection stopped by system/user")
            stop()
            onStopped()
        }
    }

    fun addFrameListener(listener: (MessageProto.EncodedVideoFrame) -> Unit) {
        listeners.add(listener)
        requestKeyFrame()
    }

    fun removeFrameListener(listener: (MessageProto.EncodedVideoFrame) -> Unit) {
        listeners.remove(listener)
    }

    fun start() {
        if (!running.compareAndSet(false, true)) return

        mediaProjection.registerCallback(projectionCallback, Handler(Looper.getMainLooper()))

        val useHevc = preferHevc && hasHardwareEncoder(MediaFormat.MIMETYPE_VIDEO_HEVC)
        val mime = if (useHevc) MediaFormat.MIMETYPE_VIDEO_HEVC else MediaFormat.MIMETYPE_VIDEO_AVC
        activeCodec = if (useHevc) MessageProto.VideoCodec.H265 else MessageProto.VideoCodec.H264

        val cbThread = HandlerThread("RS-Encoder-CB", Process.THREAD_PRIORITY_URGENT_DISPLAY).apply { start() }
        callbackThread = cbThread
        val cbHandler = Handler(cbThread.looper)

        val enc = configureEncoderWithFallback(mime, cbHandler)
            ?: if (useHevc) {
                Log.w(TAG, "HEVC encoder configuration failed; falling back to H.264")
                activeCodec = MessageProto.VideoCodec.H264
                configureEncoderWithFallback(MediaFormat.MIMETYPE_VIDEO_AVC, cbHandler)
            } else {
                null
            }
            ?: error("Unable to configure hardware video encoder")

        val surface = enc.createInputSurface()
        enc.start()

        val vd = mediaProjection.createVirtualDisplay(
            "RSMaterialPlus-Display",
            encodeWidth,
            encodeHeight,
            scaledDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            surface,
            null,
            null,
        )

        codec = enc
        inputSurface = surface
        virtualDisplay = vd
        Log.i(TAG, "Started ${activeCodec.name} encoder ${encodeWidth}x${encodeHeight}@${quality.fps}fps (${quality.bitrateBps / 1000} kbps, dpi=$scaledDpi)")
    }

    private fun configureEncoderWithFallback(mime: String, cbHandler: Handler): MediaCodec? {
        val attempts = listOf(
            buildMediaFormat(mime, aggressiveLowLatency = true),
            buildMediaFormat(mime, aggressiveLowLatency = false),
        )
        for (format in attempts) {
            var enc: MediaCodec? = null
            try {
                enc = MediaCodec.createEncoderByType(mime)
                enc.setCallback(encoderCallback, cbHandler)
                enc.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                return enc
            } catch (e: Exception) {
                Log.w(TAG, "Encoder config attempt failed for $mime: ${e.message}")
                runCatching { enc?.release() }
            }
        }
        return null
    }

    private fun buildMediaFormat(mime: String, aggressiveLowLatency: Boolean): MediaFormat =
        MediaFormat.createVideoFormat(mime, encodeWidth, encodeHeight).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, quality.bitrateBps)
            setInteger(MediaFormat.KEY_FRAME_RATE, quality.fps)
            // Long keyframe interval over reliable TCP avoids 2-second bitrate spikes & gives ~35% more
            // steady-state bits to sharp UI text; fresh IDR frames are requested on-demand on connect/recovery.
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 15)
            setInteger(MediaFormat.KEY_REPEAT_PREVIOUS_FRAME_AFTER, 500_000)
            setInteger(MediaFormat.KEY_PRIORITY, 0) // Realtime priority
            setInteger(MediaFormat.KEY_COLOR_RANGE, MediaFormat.COLOR_RANGE_FULL)
            setInteger(MediaFormat.KEY_COLOR_STANDARD, MediaFormat.COLOR_STANDARD_BT709)

            if (aggressiveLowLatency) {
                setInteger(MediaFormat.KEY_BITRATE_MODE, MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_CBR)
                setInteger(MediaFormat.KEY_OPERATING_RATE, quality.fps * 2)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    setInteger(MediaFormat.KEY_MAX_B_FRAMES, 0)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    setInteger(MediaFormat.KEY_LOW_LATENCY, 1)
                }
            }
        }

    private val encoderCallback = object : MediaCodec.Callback() {
        override fun onInputBufferAvailable(codec: MediaCodec, index: Int) = Unit

        override fun onOutputBufferAvailable(codec: MediaCodec, index: Int, info: MediaCodec.BufferInfo) {
            if (!running.get()) {
                runCatching { codec.releaseOutputBuffer(index, false) }
                return
            }
            try {
                val buf = codec.getOutputBuffer(index)
                if (buf != null && info.size > 0) {
                    buf.position(info.offset)
                    buf.limit(info.offset + info.size)
                    val raw = ByteArray(info.size)
                    buf.get(raw)

                    val isConfig = (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                    val isKey = (info.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME) != 0

                    if (isConfig) {
                        csdConfig = raw
                    } else if (listeners.isNotEmpty()) {
                        val cfg = csdConfig
                        val payload = if (isKey && cfg != null) {
                            ByteArray(cfg.size + raw.size).also {
                                System.arraycopy(cfg, 0, it, 0, cfg.size)
                                System.arraycopy(raw, 0, it, cfg.size, raw.size)
                            }
                        } else {
                            raw
                        }
                        val frame = MessageProto.EncodedVideoFrame(
                            data = payload,
                            key = isKey,
                            pts = info.presentationTimeUs / 1000L,
                        )
                        for (listener in listeners) {
                            runCatching { listener(frame) }
                        }
                    }
                }
            } catch (e: Exception) {
                if (running.get()) Log.w(TAG, "Encoder output error: ${e.message}")
            } finally {
                runCatching { codec.releaseOutputBuffer(index, false) }
            }
        }

        override fun onError(codec: MediaCodec, e: MediaCodec.CodecException) {
            Log.e(TAG, "Encoder runtime error: ${e.message}")
        }

        override fun onOutputFormatChanged(codec: MediaCodec, format: MediaFormat) = Unit
    }

    fun requestKeyFrame() {
        val enc = codec ?: return
        runCatching {
            val params = Bundle().apply { putInt(MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME, 0) }
            enc.setParameters(params)
        }
    }

    /** Dynamically adjusts hardware encoder bitrate based on live network RTT / congestion. */
    fun updateBitrate(targetBitrateBps: Int) {
        val enc = codec ?: return
        val clamped = targetBitrateBps.coerceIn(MIN_BITRATE_BPS, MAX_BITRATE_BPS)
        if (kotlin.math.abs(clamped - currentBitrateBps) < 150_000) return
        runCatching {
            val params = Bundle().apply { putInt(MediaCodec.PARAMETER_KEY_VIDEO_BITRATE, clamped) }
            enc.setParameters(params)
            currentBitrateBps = clamped
            Log.d(TAG, "Adjusted encoder bitrate to ${clamped / 1000} kbps")
        }
    }

    fun stop() {
        if (!running.compareAndSet(true, false)) return
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        runCatching { inputSurface?.release() }
        inputSurface = null
        runCatching { codec?.stop() }
        runCatching { codec?.release() }
        codec = null
        runCatching { callbackThread?.quitSafely() }
        callbackThread = null
        runCatching { mediaProjection.unregisterCallback(projectionCallback) }
        runCatching { mediaProjection.stop() }
        listeners.clear()
    }

    companion object {
        private const val TAG = "ScreenCaptureEncoder"
        private const val MIN_BITRATE_BPS = 600_000
        private const val MAX_BITRATE_BPS = 12_000_000

        fun hasHardwareEncoder(mime: String): Boolean {
            val list = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
            return list.any { info ->
                if (!info.isEncoder) return@any false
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
