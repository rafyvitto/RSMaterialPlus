package com.rafyvitto.rsmaterialplus.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rafyvitto.rsmaterialplus.RSApplication
import com.rafyvitto.rsmaterialplus.data.AppSettings
import com.rafyvitto.rsmaterialplus.data.PasswordMode
import com.rafyvitto.rsmaterialplus.data.RecentPeer
import com.rafyvitto.rsmaterialplus.data.StreamQuality
import com.rafyvitto.rsmaterialplus.remote.control.RemoteControlAccessibilityService
import com.rafyvitto.rsmaterialplus.remote.controller.RemoteControllerSession
import com.rafyvitto.rsmaterialplus.remote.host.HostServiceUiState
import com.rafyvitto.rsmaterialplus.remote.host.RemoteSupportHostService
import com.rafyvitto.rsmaterialplus.remote.network.RendezvousClient
import com.rafyvitto.rsmaterialplus.remote.network.RustDeskConfig
import com.rafyvitto.rsmaterialplus.ui.theme.AccentColorOption
import com.rafyvitto.rsmaterialplus.ui.theme.ColorStyleOption
import com.rafyvitto.rsmaterialplus.ui.theme.DarkThemeOption
import com.rafyvitto.rsmaterialplus.ui.theme.DesignSystem
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class HomeTab { SHARE, CONNECT, RECENT }

sealed interface Route {
    data object Home : Route
    data object Settings : Route
    data object About : Route
    data object Welcome : Route
    data object Viewer : Route
}

sealed class ConnectState {
    data object Idle : ConnectState()
    data class Connecting(val step: String) : ConnectState()
    data class Error(val message: String) : ConnectState()
}

sealed class ServerTestState {
    data object Idle : ServerTestState()
    data object Testing : ServerTestState()
    data class Success(val latencyMs: Long) : ServerTestState()
    data class Failed(val message: String) : ServerTestState()
}

class RSViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as RSApplication
    private val repo = app.settingsRepository
    private val rendezvous = RendezvousClient()

    private val _settingsLoaded = MutableStateFlow(false)
    val settingsLoaded: StateFlow<Boolean> = _settingsLoaded.asStateFlow()

    val settings: StateFlow<AppSettings> = repo.settings
        .onEach { _settingsLoaded.value = true }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = AppSettings(),
        )

    val hostState: StateFlow<HostServiceUiState> = RemoteSupportHostService.state

    private val _accessibilityEnabled = MutableStateFlow(
        RemoteControlAccessibilityService.isEnabledInSettings(application),
    )
    val accessibilityEnabled: StateFlow<Boolean> = _accessibilityEnabled.asStateFlow()

    private val _connectState = MutableStateFlow<ConnectState>(ConnectState.Idle)
    val connectState: StateFlow<ConnectState> = _connectState.asStateFlow()

    private val _activeController = MutableStateFlow<RemoteControllerSession?>(null)
    val activeController: StateFlow<RemoteControllerSession?> = _activeController.asStateFlow()

    private val _serverTest = MutableStateFlow<ServerTestState>(ServerTestState.Idle)
    val serverTest: StateFlow<ServerTestState> = _serverTest.asStateFlow()

    private val _snackbar = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbar: SharedFlow<String> = _snackbar.asSharedFlow()

    var tab by mutableStateOf(HomeTab.SHARE)
    val backStack = mutableStateListOf<Route>(Route.Home)

    var connectIdInput by mutableStateOf("")
    var connectPasswordInput by mutableStateOf("")

    private var connectJob: Job? = null

    init {
        viewModelScope.launch {
            repo.ensureDeviceIdentity()
        }
        viewModelScope.launch {
            RemoteControlAccessibilityService.isConnected.collect { connected ->
                _accessibilityEnabled.value = connected || RemoteControlAccessibilityService.isEnabledInSettings(app)
            }
        }
    }

    fun refreshAccessibilityStatus() {
        _accessibilityEnabled.value = RemoteControlAccessibilityService.isEnabledInSettings(app)
    }

    fun navigate(route: Route) {
        if (backStack.lastOrNull() != route) backStack.add(route)
    }

    fun back(): Boolean {
        if (backStack.size <= 1) return false
        val leaving = backStack.removeAt(backStack.lastIndex)
        if (leaving == Route.Viewer) {
            disconnectController()
        }
        return true
    }

    fun showMessage(msg: String) {
        _snackbar.tryEmit(msg)
    }

    // ---- Theme & Design Engine ------------------------------------------------------------------
    fun setDarkTheme(option: DarkThemeOption) = viewModelScope.launch { repo.setDarkTheme(option) }
    fun setAccent(option: AccentColorOption) = viewModelScope.launch { repo.setAccent(option) }
    fun setColorStyle(option: ColorStyleOption) = viewModelScope.launch { repo.setColorStyle(option) }
    fun setDesignSystem(option: DesignSystem) = viewModelScope.launch { repo.setDesignSystem(option) }
    fun setAuroraRimGlow(value: Float) = viewModelScope.launch { repo.setAuroraRimGlow(value) }
    fun setScallopedBadges(value: Boolean) = viewModelScope.launch { repo.setScallopedBadges(value) }
    fun setSquareBars(value: Boolean) = viewModelScope.launch { repo.setSquareBars(value) }

    fun completeWelcome() = viewModelScope.launch {
        repo.setWelcomeCompleted(true)
        if (backStack.lastOrNull() == Route.Welcome) backStack.removeAt(backStack.lastIndex)
    }

    // ---- Support & Server Settings --------------------------------------------------------------
    fun setDeviceName(name: String) = viewModelScope.launch { repo.setDeviceName(name) }
    fun setPasswordMode(mode: PasswordMode) = viewModelScope.launch { repo.setPasswordMode(mode) }
    fun setPermanentPassword(pwd: String) = viewModelScope.launch { repo.setPermanentPassword(pwd) }
    fun setAutoAcceptWithPassword(v: Boolean) = viewModelScope.launch { repo.setAutoAcceptWithPassword(v) }
    fun setRequireConfirmationPrompt(v: Boolean) = viewModelScope.launch { repo.setRequireConfirmationPrompt(v) }
    fun setKeepScreenAwake(v: Boolean) = viewModelScope.launch { repo.setKeepScreenAwake(v) }
    fun setStreamQuality(q: StreamQuality) = viewModelScope.launch { repo.setStreamQuality(q) }
    fun setPreferHevc(v: Boolean) = viewModelScope.launch { repo.setPreferHevc(v) }
    fun setDirectLanEnabled(v: Boolean) = viewModelScope.launch { repo.setDirectLanEnabled(v) }

    fun updateServerConfig(transform: (RustDeskConfig.ServerConfig) -> RustDeskConfig.ServerConfig) {
        viewModelScope.launch {
            repo.setServerConfig(transform(settings.value.server))
            _serverTest.value = ServerTestState.Idle
        }
    }

    fun testServerConnection() {
        viewModelScope.launch {
            _serverTest.value = ServerTestState.Testing
            val res = rendezvous.testServer(settings.value.server)
            _serverTest.value = res.fold(
                onSuccess = { ServerTestState.Success(it) },
                onFailure = { ServerTestState.Failed(it.message ?: "Connection failed") },
            )
        }
    }

    fun regenerateDeviceId() = viewModelScope.launch {
        val next = repo.regenerateDeviceId()
        showMessage("New device ID: ${RustDeskConfig.formatIdForDisplay(next)}")
    }

    // ---- Host Sharing ---------------------------------------------------------------------------
    fun startHostSharing(resultCode: Int, data: Intent) {
        RemoteSupportHostService.startSharing(app, resultCode, data)
    }

    fun stopHostSharing() {
        RemoteSupportHostService.stopSharing(app)
        showMessage("Screen sharing stopped")
    }

    fun rotateOneTimePassword() {
        RemoteSupportHostService.rotateOneTimePassword()
        showMessage("Generated a new one-time password")
    }

    fun resolveIncomingApproval(accept: Boolean) {
        RemoteSupportHostService.resolvePendingApproval(accept)
    }

    fun disconnectHostSession(sessionId: String) {
        RemoteSupportHostService.disconnectSession(sessionId)
    }

    fun disconnectAllHostSessions() {
        RemoteSupportHostService.disconnectAll()
    }

    fun copyToClipboard(label: String, text: String) {
        val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        showMessage("$label copied")
    }

    // ---- Controller Connection ------------------------------------------------------------------
    fun connectToRemote(targetIdRaw: String = connectIdInput, password: String = connectPasswordInput) {
        val cleaned = RustDeskConfig.sanitizeId(targetIdRaw)
        if (cleaned.isEmpty()) {
            _connectState.value = ConnectState.Error("Enter the remote device ID or LAN IP first")
            return
        }
        connectJob?.cancel()
        connectJob = viewModelScope.launch {
            _connectState.value = ConnectState.Connecting("Starting connection...")
            try {
                val cur = repo.ensureDeviceIdentity()
                val connected = rendezvous.connectToPeer(
                    targetIdRaw = cleaned,
                    password = password,
                    myId = cur.deviceId,
                    myName = cur.deviceName,
                    serverConfig = cur.server,
                    preferHevc = cur.preferHevc,
                    targetFps = cur.streamQuality.fps,
                    onProgress = { step -> _connectState.value = ConnectState.Connecting(step) },
                )
                val session = RemoteControllerSession(
                    context = app,
                    connected = connected,
                    onClosed = { reason ->
                        _activeController.value = null
                        if (!reason.isNullOrBlank()) showMessage(reason)
                    },
                )
                _activeController.value = session
                session.start()

                repo.recordRecentPeer(
                    RecentPeer(
                        id = cleaned,
                        alias = connected.peerInfo.hostname.ifBlank { RustDeskConfig.formatIdForDisplay(cleaned) },
                        platform = connected.peerInfo.platform.ifBlank { "Android" },
                    ),
                )
                _connectState.value = ConnectState.Idle
                navigate(Route.Viewer)
            } catch (e: Exception) {
                _connectState.value = ConnectState.Error(e.message ?: "Unable to connect to remote device")
            }
        }
    }

    fun cancelConnecting() {
        connectJob?.cancel()
        connectJob = null
        _connectState.value = ConnectState.Idle
    }

    fun clearConnectError() {
        if (_connectState.value is ConnectState.Error) _connectState.value = ConnectState.Idle
    }

    fun disconnectController() {
        val current = _activeController.value
        _activeController.value = null
        current?.disconnect()
    }

    fun removeRecentPeer(id: String) = viewModelScope.launch {
        repo.removeRecentPeer(id)
    }

    fun prepareConnectToRecent(peer: RecentPeer) {
        connectIdInput = RustDeskConfig.formatIdForDisplay(peer.id)
        connectPasswordInput = ""
        tab = HomeTab.CONNECT
    }

    override fun onCleared() {
        disconnectController()
        super.onCleared()
    }
}
