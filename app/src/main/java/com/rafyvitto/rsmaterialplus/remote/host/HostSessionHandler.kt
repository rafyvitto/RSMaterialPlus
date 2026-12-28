package com.rafyvitto.rsmaterialplus.remote.host

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.util.Log
import com.rafyvitto.rsmaterialplus.BuildConfig
import com.rafyvitto.rsmaterialplus.data.AppSettings
import com.rafyvitto.rsmaterialplus.data.PasswordMode
import com.rafyvitto.rsmaterialplus.remote.control.RemoteControlAccessibilityService
import com.rafyvitto.rsmaterialplus.remote.network.FramedTcpSocket
import com.rafyvitto.rsmaterialplus.remote.network.HostIdentity
import com.rafyvitto.rsmaterialplus.remote.network.RustDeskConfig
import com.rafyvitto.rsmaterialplus.remote.protocol.AppVersionCheck
import com.rafyvitto.rsmaterialplus.remote.protocol.MessageProto
import com.rafyvitto.rsmaterialplus.remote.protocol.RendezvousProto
import com.rafyvitto.rsmaterialplus.remote.protocol.RustDeskCrypto
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

data class ActiveHostSession(
    val sessionId: String,
    val remotePeerId: String,
    val remotePeerName: String,
    val remotePlatform: String,
    val connectedAtMs: Long,
    val secured: Boolean,
)

data class PendingApproval(
    val sessionId: String,
    val remotePeerId: String,
    val remotePeerName: String,
    val decision: CompletableDeferred<Boolean>,
)

/**
 * Serves one incoming RustDesk remote support controller over an established relay or direct LAN socket.
 * Uses a bounded frame buffer with clean IDR recovery on congestion (never silently dropping P-frames)
 * and adaptive bitrate scaling driven by real-time TCP send timing.
 */
class HostSessionHandler(
    private val context: Context,
    private val stream: FramedTcpSocket,
    private val identity: HostIdentity,
    private val settingsProvider: () -> AppSettings,
    private val oneTimePasswordProvider: () -> String,
    private val encoderProvider: () -> ScreenCaptureEncoder?,
    private val requestUserApproval: suspend (PendingApproval) -> Boolean,
    private val onSessionAuthorized: (ActiveHostSession) -> Unit,
    private val onSessionClosed: (String) -> Unit,
) {
    val sessionId: String = UUID.randomUUID().toString()
    // Bounded queue (instead of CONFLATED) so P-frame dependencies are never silently broken
    private val outgoingVideo = Channel<MessageProto.EncodedVideoFrame>(capacity = 6)
    private val awaitingKeyFrame = AtomicBoolean(true)
    private var videoSenderJob: Job? = null

    fun start(scope: CoroutineScope): Job = scope.launch(Dispatchers.IO) {
        var frameListener: ((MessageProto.EncodedVideoFrame) -> Unit)? = null
        try {
            performKeyExchange()

            val salt = RustDeskConfig.generateOneTimePassword(6)
            val challenge = RustDeskConfig.generateOneTimePassword(16)
            stream.sendMessage(MessageProto.RustDeskMessage.OfHash(MessageProto.Hash(salt, challenge)))

            val loginReq = awaitLoginRequest() ?: return@launch
            val settings = settingsProvider()

            // Verify matching RS Material+ app version before accepting the session
            val versionCheck = AppVersionCheck.check(BuildConfig.VERSION_NAME, loginReq.version)
            if (versionCheck is AppVersionCheck.Result.Mismatch) {
                stream.sendMessage(
                    MessageProto.RustDeskMessage.OfLoginResponse(
                        MessageProto.LoginResponse(error = versionCheck.errorMessage()),
                    ),
                )
                return@launch
            }

            val passwordOk = validatePassword(loginReq.password, salt, challenge, settings)
            if (!passwordOk) {
                stream.sendMessage(
                    MessageProto.RustDeskMessage.OfLoginResponse(
                        MessageProto.LoginResponse(error = "Wrong Password"),
                    ),
                )
                return@launch
            }

            val needsPrompt = settings.requireConfirmationPrompt || !settings.autoAcceptWithPassword
            if (needsPrompt) {
                val approval = PendingApproval(
                    sessionId = sessionId,
                    remotePeerId = loginReq.myId.ifBlank { "Unknown" },
                    remotePeerName = loginReq.myName.ifBlank { loginReq.myId.ifBlank { "Remote Support" } },
                    decision = CompletableDeferred(),
                )
                val accepted = withTimeoutOrNull(30_000L) { requestUserApproval(approval) } ?: false
                if (!accepted) {
                    stream.sendMessage(
                        MessageProto.RustDeskMessage.OfLoginResponse(
                            MessageProto.LoginResponse(error = "Rejected by user"),
                        ),
                    )
                    return@launch
                }
            }

            val encoder = encoderProvider()
            val displayW = encoder?.encodeWidth ?: 720
            val displayH = encoder?.encodeHeight ?: 1280
            val isHevc = encoder?.activeCodec == MessageProto.VideoCodec.H265

            val peerInfo = MessageProto.PeerInfo(
                username = settings.deviceName,
                hostname = Build.MODEL ?: "Android",
                platform = "Android",
                displays = listOf(
                    MessageProto.DisplayInfo(
                        width = displayW,
                        height = displayH,
                        name = Build.MODEL ?: "Android Display",
                        online = true,
                        scale = 1.0,
                    ),
                ),
                currentDisplay = 0,
                version = AppVersionCheck.buildWireVersion(BuildConfig.VERSION_NAME),
                encoding = MessageProto.SupportedEncoding(h264 = !isHevc, h265 = isHevc),
            )
            stream.sendMessage(
                MessageProto.RustDeskMessage.OfLoginResponse(
                    MessageProto.LoginResponse(peerInfo = peerInfo),
                ),
            )

            onSessionAuthorized(
                ActiveHostSession(
                    sessionId = sessionId,
                    remotePeerId = loginReq.myId.ifBlank { "Remote" },
                    remotePeerName = loginReq.myName.ifBlank { loginReq.myId.ifBlank { "Support Agent" } },
                    remotePlatform = loginReq.myPlatform.ifBlank { "RustDesk" },
                    connectedAtMs = System.currentTimeMillis(),
                    secured = stream.isSecured,
                ),
            )

            // Attach video stream with clean congestion recovery + RTT/send-time adaptive bitrate
            if (encoder != null) {
                awaitingKeyFrame.set(true)
                val baseBitrate = settings.streamQuality.bitrateBps
                var lastCongestionMs = 0L

                val listener: (MessageProto.EncodedVideoFrame) -> Unit = { frame ->
                    if (awaitingKeyFrame.get()) {
                        if (frame.key) {
                            awaitingKeyFrame.set(false)
                            outgoingVideo.trySend(frame)
                        }
                    } else {
                        val sent = outgoingVideo.trySend(frame)
                        if (!sent.isSuccess) {
                            // Queue saturated under congestion: drain stale P-frames and request clean IDR
                            while (outgoingVideo.tryReceive().isSuccess) { /* drain */ }
                            awaitingKeyFrame.set(true)
                            encoder.requestKeyFrame()
                            val now = System.currentTimeMillis()
                            if (now - lastCongestionMs > 2_000L) {
                                lastCongestionMs = now
                                encoder.updateBitrate((encoder.currentBitrateBps * 0.72f).toInt())
                            }
                        }
                    }
                }
                frameListener = listener
                encoder.addFrameListener(listener)

                videoSenderJob = launch(Dispatchers.IO) {
                    var smoothFrames = 0
                    for (frame in outgoingVideo) {
                        val t0 = System.nanoTime()
                        val result = runCatching {
                            stream.sendMessage(
                                MessageProto.RustDeskMessage.OfVideoFrame(
                                    MessageProto.VideoFrame(
                                        codec = encoder.activeCodec,
                                        frames = listOf(frame),
                                        display = 0,
                                    ),
                                ),
                            )
                        }
                        if (result.isFailure) return@launch

                        // Adaptive bitrate controller based on actual TCP send latency
                        val sendMs = (System.nanoTime() - t0) / 1_000_000L
                        if (sendMs > 80L) {
                            smoothFrames = 0
                            encoder.updateBitrate((encoder.currentBitrateBps * 0.80f).toInt())
                        } else if (sendMs < 18L) {
                            smoothFrames++
                            if (smoothFrames >= 90) { // ~3s of clean, fast sends -> step bitrate up
                                smoothFrames = 0
                                val ceiling = (baseBitrate * 1.25f).toInt()
                                if (encoder.currentBitrateBps < ceiling) {
                                    encoder.updateBitrate((encoder.currentBitrateBps * 1.15f).toInt().coerceAtMost(ceiling))
                                }
                            }
                        }
                    }
                }
            }

            // Read control input loop
            stream.setReadTimeout(60_000)
            while (true) {
                val msg = stream.readMessage() ?: break
                when (msg) {
                    is MessageProto.RustDeskMessage.OfMouseEvent -> {
                        val enc = encoderProvider()
                        val scaleX = if (enc != null && enc.encodeWidth > 0) {
                            enc.physicalWidth.toFloat() / enc.encodeWidth.toFloat()
                        } else 1f
                        val scaleY = if (enc != null && enc.encodeHeight > 0) {
                            enc.physicalHeight.toFloat() / enc.encodeHeight.toFloat()
                        } else 1f
                        RemoteControlAccessibilityService.instance?.handleMouseEvent(msg.msg, scaleX, scaleY)
                    }
                    is MessageProto.RustDeskMessage.OfKeyEvent -> {
                        RemoteControlAccessibilityService.instance?.handleKeyEvent(msg.msg)
                    }
                    is MessageProto.RustDeskMessage.OfClipboard -> {
                        if (msg.msg.format == 0 && !msg.msg.compress) {
                            val text = msg.msg.content.toString(Charsets.UTF_8)
                            if (text.isNotEmpty()) {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("Remote Support", text))
                            }
                        }
                    }
                    is MessageProto.RustDeskMessage.OfTestDelay -> {
                        stream.sendMessage(msg)
                    }
                    is MessageProto.RustDeskMessage.OfMisc -> {
                        when (msg.msg) {
                            is MessageProto.Misc.RefreshVideo -> {
                                awaitingKeyFrame.set(true)
                                encoderProvider()?.requestKeyFrame()
                            }
                            is MessageProto.Misc.CloseReason -> break
                            else -> Unit
                        }
                    }
                    else -> Unit
                }
            }
        } catch (e: Exception) {
            Log.i(TAG, "Host session $sessionId ended: ${e.message}")
        } finally {
            frameListener?.let { encoderProvider()?.removeFrameListener(it) }
            videoSenderJob?.cancel()
            outgoingVideo.close()
            stream.close()
            onSessionClosed(sessionId)
        }
    }

    fun disconnect() {
        runCatching {
            stream.sendMessage(
                MessageProto.RustDeskMessage.OfMisc(MessageProto.Misc.CloseReason("Session ended by host")),
            )
        }
        stream.close()
    }

    private fun performKeyExchange() {
        val boxKeys = RustDeskCrypto.generateBoxKeyPair()
        val idPk = RendezvousProto.IdPk(
            id = identity.id,
            pk = boxKeys.publicKey,
            kxVersion = RustDeskCrypto.KX_VERSION_LATEST,
        ).encode()
        val signed = RustDeskCrypto.sign(idPk, identity.signKeyPair.secretKey)
        stream.sendMessage(MessageProto.RustDeskMessage.OfSignedId(MessageProto.SignedId(signed)))

        val reply = stream.readMessage() ?: return
        if (reply is MessageProto.RustDeskMessage.OfPublicKey) {
            val pk = reply.msg
            if (pk.asymmetricValue.size == RustDeskCrypto.BOX_PUBLIC_KEY_BYTES && pk.symmetricValue.isNotEmpty()) {
                val zeroNonce = ByteArray(RustDeskCrypto.SECRETBOX_NONCE_BYTES)
                val symKey = RustDeskCrypto.boxOpen(
                    ciphertext = pk.symmetricValue,
                    nonce24 = zeroNonce,
                    theirPk32 = pk.asymmetricValue,
                    ourSk32 = boxKeys.secretKey,
                ) ?: throw SecurityException("Failed to decrypt controller session key")
                if (symKey.size == RustDeskCrypto.SECRETBOX_KEY_BYTES) {
                    val picked = RustDeskCrypto.kxVersionFor(pk.kxVersion)
                    val transcript = RustDeskCrypto.KxTranscript(
                        initiatorPk = pk.asymmetricValue,
                        responderPk = boxKeys.publicKey,
                        advertised = RustDeskCrypto.KX_VERSION_LATEST,
                        picked = picked,
                    )
                    stream.setEncryption(
                        RustDeskCrypto.StreamEncrypt.negotiated(symKey, isInitiator = false, transcript = transcript),
                    )
                }
            }
        }
    }

    private fun awaitLoginRequest(): MessageProto.LoginRequest? {
        repeat(6) {
            val msg = stream.readMessage() ?: return null
            when (msg) {
                is MessageProto.RustDeskMessage.OfLoginRequest -> return msg.msg
                is MessageProto.RustDeskMessage.OfTestDelay -> stream.sendMessage(msg)
                else -> Unit
            }
        }
        return null
    }

    private fun validatePassword(
        presentedHash: ByteArray,
        salt: String,
        challenge: String,
        settings: AppSettings,
    ): Boolean {
        if (presentedHash.isEmpty()) return false
        val allowOneTime = settings.passwordMode == PasswordMode.ONE_TIME || settings.passwordMode == PasswordMode.BOTH
        val allowPermanent = settings.passwordMode == PasswordMode.PERMANENT || settings.passwordMode == PasswordMode.BOTH

        if (allowOneTime) {
            val otp = oneTimePasswordProvider()
            if (otp.isNotEmpty()) {
                val expected = RustDeskCrypto.hashPassword(otp, salt, challenge)
                if (RustDeskCrypto.constantTimeEquals(expected, presentedHash)) return true
            }
        }
        if (allowPermanent && settings.permanentPassword.isNotEmpty()) {
            val expected = RustDeskCrypto.hashPassword(settings.permanentPassword, salt, challenge)
            if (RustDeskCrypto.constantTimeEquals(expected, presentedHash)) return true
        }
        return false
    }

    companion object {
        private const val TAG = "HostSessionHandler"
    }
}
