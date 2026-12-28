package com.rafyvitto.rsmaterialplus.remote.host

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.rafyvitto.rsmaterialplus.MainActivity
import com.rafyvitto.rsmaterialplus.R
import com.rafyvitto.rsmaterialplus.RSApplication
import com.rafyvitto.rsmaterialplus.data.AppSettings
import com.rafyvitto.rsmaterialplus.remote.network.FramedTcpSocket
import com.rafyvitto.rsmaterialplus.remote.network.HostIdentity
import com.rafyvitto.rsmaterialplus.remote.network.RendezvousClient
import com.rafyvitto.rsmaterialplus.remote.network.RustDeskConfig
import com.rafyvitto.rsmaterialplus.remote.network.ServerStatus
import com.rafyvitto.rsmaterialplus.remote.protocol.RustDeskCrypto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap

data class HostServiceUiState(
    val isSharing: Boolean = false,
    val serverStatus: ServerStatus = ServerStatus.Idle,
    val oneTimePassword: String = RustDeskConfig.generateOneTimePassword(),
    val localIpAddress: String? = null,
    val activeCodecLabel: String = "H.264",
    val activeSessions: List<ActiveHostSession> = emptyList(),
    val pendingApproval: PendingApproval? = null,
    val lastError: String? = null,
)

/**
 * Foreground host service that captures the Android display via `MediaProjection`, registers
 * this device's RustDesk ID with `hbbs`, and accepts encrypted incoming remote support sessions.
 */
class RemoteSupportHostService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val rendezvous = RendezvousClient()
    private val handlers = ConcurrentHashMap<String, HostSessionHandler>()

    @Volatile
    private var encoder: ScreenCaptureEncoder? = null

    @Volatile
    private var latestSettings: AppSettings = AppSettings()

    override fun onCreate() {
        super.onCreate()
        instance = this
        ensureNotificationChannel()
        val app = application as RSApplication
        scope.launch {
            latestSettings = app.settingsRepository.ensureDeviceIdentity()
            app.settingsRepository.settings.collect { latestSettings = it }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_SHARING -> {
                stopSharingInternal()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START_SHARING -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val projectionData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_PROJECTION_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_PROJECTION_DATA)
                }
                if (resultCode != Activity.RESULT_OK || projectionData == null) {
                    _state.update { it.copy(isSharing = false, lastError = "Screen capture permission was not granted") }
                    stopSelf()
                    return START_NOT_STICKY
                }
                startForegroundWithProjectionNotification("Ready for remote support")
                startSharingInternal(resultCode, projectionData)
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stopSharingInternal()
        scope.cancel()
        if (instance === this) instance = null
        super.onDestroy()
    }

    private fun startSharingInternal(resultCode: Int, projectionData: Intent) {
        scope.launch(Dispatchers.Main) {
            try {
                encoder?.stop()
                val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                val projection = mpm.getMediaProjection(resultCode, projectionData)
                    ?: error("MediaProjection could not be initialized")

                val (physW, physH, dpi) = currentScreenMetrics()
                val app = application as RSApplication
                latestSettings = app.settingsRepository.ensureDeviceIdentity()

                val newEncoder = ScreenCaptureEncoder(
                    mediaProjection = projection,
                    physicalWidth = physW,
                    physicalHeight = physH,
                    densityDpi = dpi,
                    quality = latestSettings.streamQuality,
                    preferHevc = latestSettings.preferHevc,
                    onStopped = {
                        stopSharingInternal()
                        stopSelf()
                    },
                )
                newEncoder.start()
                encoder = newEncoder

                val lanIp = if (latestSettings.directLanEnabled) RustDeskConfig.localLanIpv4() else null
                if (latestSettings.directLanEnabled) {
                    rendezvous.startDirectLanListener(
                        scope = scope,
                        onIncomingPeerStream = { stream -> handleIncomingPeer(stream) },
                    )
                }

                _state.update {
                    it.copy(
                        isSharing = true,
                        localIpAddress = lanIp,
                        activeCodecLabel = if (newEncoder.activeCodec == com.rafyvitto.rsmaterialplus.remote.protocol.MessageProto.VideoCodec.H265) "H.265" else "H.264",
                        lastError = null,
                    )
                }
                updateNotification("Sharing ID ${RustDeskConfig.formatIdForDisplay(latestSettings.deviceId)}")

                rendezvous.startHostRegistration(
                    scope = scope,
                    identityProvider = { buildHostIdentity(latestSettings) },
                    serverConfigProvider = { latestSettings.server },
                    onStatusChanged = { status ->
                        _state.update { it.copy(serverStatus = status) }
                    },
                    onIdConflict = {
                        app.settingsRepository.regenerateDeviceId()
                    },
                    onIncomingPeerStream = { stream ->
                        handleIncomingPeer(stream)
                    },
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start host sharing", e)
                _state.update { it.copy(isSharing = false, lastError = e.message ?: "Failed to start screen capture") }
                stopSelf()
            }
        }
    }

    private fun handleIncomingPeer(stream: FramedTcpSocket) {
        val identity = buildHostIdentity(latestSettings)
        val handler = HostSessionHandler(
            context = applicationContext,
            stream = stream,
            identity = identity,
            settingsProvider = { latestSettings },
            oneTimePasswordProvider = { _state.value.oneTimePassword },
            encoderProvider = { encoder },
            requestUserApproval = { approval ->
                _state.update { it.copy(pendingApproval = approval) }
                try {
                    approval.decision.await()
                } finally {
                    _state.update {
                        if (it.pendingApproval?.sessionId == approval.sessionId) it.copy(pendingApproval = null) else it
                    }
                }
            },
            onSessionAuthorized = { session ->
                _state.update { it.copy(activeSessions = it.activeSessions + session) }
                updateNotification("Connected: ${session.remotePeerName}")
            },
            onSessionClosed = { closedId ->
                handlers.remove(closedId)
                _state.update { s ->
                    val remaining = s.activeSessions.filterNot { it.sessionId == closedId }
                    s.copy(activeSessions = remaining)
                }
                val count = _state.value.activeSessions.size
                if (_state.value.isSharing) {
                    updateNotification(
                        if (count > 0) "$count active remote session(s)"
                        else "Sharing ID ${RustDeskConfig.formatIdForDisplay(latestSettings.deviceId)}",
                    )
                }
            },
        )
        handlers[handler.sessionId] = handler
        handler.start(scope)
    }

    fun disconnectSession(sessionId: String) {
        handlers.remove(sessionId)?.disconnect()
    }

    fun disconnectAllSessions() {
        val snapshot = handlers.values.toList()
        handlers.clear()
        snapshot.forEach { it.disconnect() }
    }

    private fun stopSharingInternal() {
        rendezvous.stopHostRegistration()
        rendezvous.stopDirectLanListener()
        disconnectAllSessions()
        encoder?.stop()
        encoder = null
        _state.update {
            it.copy(
                isSharing = false,
                serverStatus = ServerStatus.Idle,
                localIpAddress = null,
                activeSessions = emptyList(),
                pendingApproval = null,
            )
        }
    }

    private fun buildHostIdentity(settings: AppSettings): HostIdentity {
        val uuid = runCatching { Base64.getDecoder().decode(settings.deviceUuidBase64) }
            .getOrNull()?.takeIf { it.size == 16 } ?: ByteArray(16)
        val seed = runCatching { Base64.getDecoder().decode(settings.signSeedBase64) }
            .getOrNull()?.takeIf { it.size == 32 } ?: RustDeskCrypto.randomBytes(32)
        return HostIdentity(
            id = settings.deviceId.ifBlank { RustDeskConfig.generateDeviceId() },
            uuid = uuid,
            signKeyPair = RustDeskCrypto.signKeyPairFromSeed(seed),
        )
    }

    private fun currentScreenMetrics(): Triple<Int, Int, Int> {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val dpi = resources.displayMetrics.densityDpi.coerceAtLeast(160)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.currentWindowMetrics.bounds
            Triple(bounds.width().coerceAtLeast(360), bounds.height().coerceAtLeast(640), dpi)
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(dm)
            Triple(dm.widthPixels.coerceAtLeast(360), dm.heightPixels.coerceAtLeast(640), dpi)
        }
    }

    private fun ensureNotificationChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Remote Support Session",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Shown while this device is sharing its screen for remote support."
        }
        nm.createNotificationChannel(channel)
    }

    private fun startForegroundWithProjectionNotification(statusText: String) {
        val notification = buildNotification(statusText)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(statusText: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(statusText))
    }

    private fun buildNotification(statusText: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, RemoteSupportHostService::class.java).setAction(ACTION_STOP_SHARING),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("RS Material+ Remote Support")
            .setContentText(statusText)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, "Stop sharing", stopIntent)
            .build()
    }

    companion object {
        private const val TAG = "RemoteSupportHostSvc"
        private const val CHANNEL_ID = "rs_remote_support_host"
        private const val NOTIFICATION_ID = 4102

        const val ACTION_START_SHARING = "com.rafyvitto.rsmaterialplus.action.START_SHARING"
        const val ACTION_STOP_SHARING = "com.rafyvitto.rsmaterialplus.action.STOP_SHARING"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_PROJECTION_DATA = "projection_data"

        @Volatile
        private var instance: RemoteSupportHostService? = null

        private val _state = MutableStateFlow(HostServiceUiState())
        val state: StateFlow<HostServiceUiState> = _state.asStateFlow()

        fun startSharing(context: Context, resultCode: Int, data: Intent) {
            val intent = Intent(context, RemoteSupportHostService::class.java).apply {
                action = ACTION_START_SHARING
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_PROJECTION_DATA, data)
            }
            context.startForegroundService(intent)
        }

        fun stopSharing(context: Context) {
            val intent = Intent(context, RemoteSupportHostService::class.java).apply {
                action = ACTION_STOP_SHARING
            }
            runCatching { context.startService(intent) }
        }

        fun rotateOneTimePassword(): String {
            val next = RustDeskConfig.generateOneTimePassword()
            _state.update { it.copy(oneTimePassword = next) }
            return next
        }

        fun resolvePendingApproval(accept: Boolean) {
            _state.value.pendingApproval?.decision?.complete(accept)
        }

        fun disconnectSession(sessionId: String) {
            instance?.disconnectSession(sessionId)
        }

        fun disconnectAll() {
            instance?.disconnectAllSessions()
        }
    }
}
