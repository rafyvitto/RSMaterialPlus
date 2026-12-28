package com.rafyvitto.rsmaterialplus.data

import android.content.Context
import android.os.Build
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.rafyvitto.rsmaterialplus.remote.network.RustDeskConfig
import com.rafyvitto.rsmaterialplus.remote.protocol.RustDeskCrypto
import com.rafyvitto.rsmaterialplus.ui.theme.AccentColorOption
import com.rafyvitto.rsmaterialplus.ui.theme.AuroraDefaults
import com.rafyvitto.rsmaterialplus.ui.theme.ColorStyleOption
import com.rafyvitto.rsmaterialplus.ui.theme.DarkThemeOption
import com.rafyvitto.rsmaterialplus.ui.theme.DesignSystem
import com.rafyvitto.rsmaterialplus.ui.theme.ThemeOptions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.Base64
import java.util.UUID

private val Context.rsSettingsStore by preferencesDataStore(name = "rs_material_plus_settings")

enum class PasswordMode(val key: String, val label: String, val description: String) {
    ONE_TIME("one_time", "One-time password", "Use the temporary code shown on Share screen"),
    PERMANENT("permanent", "Permanent password", "Use your own fixed password for unattended access"),
    BOTH("both", "Both passwords", "Accept either the one-time code or your permanent password");

    companion object {
        fun fromKey(key: String?): PasswordMode = entries.firstOrNull { it.key == key } ?: ONE_TIME
    }
}

enum class StreamQuality(val key: String, val label: String, val maxWidth: Int, val bitrateBps: Int, val fps: Int) {
    DATA_SAVER("saver", "Saver", 540, 1_100_000, 24),
    BALANCED("balanced", "Balanced", 1080, 3_500_000, 30),
    HIGH("high", "Smooth 60", 1080, 6_000_000, 60),
    ULTRA("ultra", "Ultra", 1440, 9_000_000, 60);

    companion object {
        fun fromKey(key: String?): StreamQuality = entries.firstOrNull { it.key == key } ?: BALANCED
    }
}

data class RecentPeer(
    val id: String,
    val alias: String,
    val platform: String = "Android",
    val lastConnectedMs: Long = System.currentTimeMillis(),
)

data class AppSettings(
    val theme: ThemeOptions = ThemeOptions(),
    val squareBars: Boolean = false,
    val welcomeCompleted: Boolean = false,
    val deviceId: String = "",
    val deviceName: String = Build.MODEL ?: "Android Device",
    val deviceUuidBase64: String = "",
    val signSeedBase64: String = "",
    val passwordMode: PasswordMode = PasswordMode.ONE_TIME,
    val permanentPassword: String = "",
    val autoAcceptWithPassword: Boolean = true,
    val requireConfirmationPrompt: Boolean = false,
    val keepScreenAwake: Boolean = true,
    val streamQuality: StreamQuality = StreamQuality.BALANCED,
    val preferHevc: Boolean = true,
    val directLanEnabled: Boolean = true,
    val server: RustDeskConfig.ServerConfig = RustDeskConfig.ServerConfig(),
    val recentPeers: List<RecentPeer> = emptyList(),
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val darkTheme = stringPreferencesKey("dark_theme")
        val accent = stringPreferencesKey("accent")
        val colorStyle = stringPreferencesKey("color_style")
        val designSystem = stringPreferencesKey("design_system")
        val auroraRimGlow = floatPreferencesKey("aurora_rim_glow")
        val scallopedBadges = booleanPreferencesKey("scalloped_badges")
        val squareBars = booleanPreferencesKey("square_bars")
        val welcomeCompleted = booleanPreferencesKey("welcome_completed")
        val deviceId = stringPreferencesKey("device_id")
        val deviceName = stringPreferencesKey("device_name")
        val deviceUuid = stringPreferencesKey("device_uuid_b64")
        val signSeed = stringPreferencesKey("sign_seed_b64")
        val passwordMode = stringPreferencesKey("password_mode")
        val permanentPassword = stringPreferencesKey("permanent_password")
        val autoAccept = booleanPreferencesKey("auto_accept_password")
        val requireConfirmation = booleanPreferencesKey("require_confirmation")
        val keepScreenAwake = booleanPreferencesKey("keep_screen_awake")
        val streamQuality = stringPreferencesKey("stream_quality")
        val preferHevc = booleanPreferencesKey("prefer_hevc")
        val directLanEnabled = booleanPreferencesKey("direct_lan_enabled")
        val useCustomServer = booleanPreferencesKey("use_custom_server")
        val customIdServer = stringPreferencesKey("custom_id_server")
        val customRelayServer = stringPreferencesKey("custom_relay_server")
        val customPublicKey = stringPreferencesKey("custom_public_key")
        val recentPeers = stringPreferencesKey("recent_peers_v1")
    }

    val settings: Flow<AppSettings> = context.rsSettingsStore.data.map { it.toSettings() }

    private fun Preferences.toSettings() = AppSettings(
        theme = ThemeOptions(
            darkTheme = DarkThemeOption.fromKey(this[Keys.darkTheme]),
            accent = AccentColorOption.fromKey(this[Keys.accent]),
            colorStyle = ColorStyleOption.fromKey(this[Keys.colorStyle]),
            designSystem = DesignSystem.fromKey(this[Keys.designSystem]),
            auroraRimGlow = AuroraDefaults.clampRimGlow(this[Keys.auroraRimGlow] ?: AuroraDefaults.DEFAULT_RIM_GLOW),
            scallopedBadges = this[Keys.scallopedBadges] ?: true,
        ),
        squareBars = this[Keys.squareBars] ?: false,
        welcomeCompleted = this[Keys.welcomeCompleted] ?: false,
        deviceId = this[Keys.deviceId].orEmpty(),
        deviceName = this[Keys.deviceName]?.takeIf { it.isNotBlank() } ?: (Build.MODEL ?: "Android Device"),
        deviceUuidBase64 = this[Keys.deviceUuid].orEmpty(),
        signSeedBase64 = this[Keys.signSeed].orEmpty(),
        passwordMode = PasswordMode.fromKey(this[Keys.passwordMode]),
        permanentPassword = this[Keys.permanentPassword].orEmpty(),
        autoAcceptWithPassword = this[Keys.autoAccept] ?: true,
        requireConfirmationPrompt = this[Keys.requireConfirmation] ?: false,
        keepScreenAwake = this[Keys.keepScreenAwake] ?: true,
        streamQuality = StreamQuality.fromKey(this[Keys.streamQuality]),
        preferHevc = this[Keys.preferHevc] ?: true,
        directLanEnabled = this[Keys.directLanEnabled] ?: true,
        server = RustDeskConfig.ServerConfig(
            useCustomServer = this[Keys.useCustomServer] ?: false,
            customIdServer = this[Keys.customIdServer].orEmpty(),
            customRelayServer = this[Keys.customRelayServer].orEmpty(),
            customPublicKey = this[Keys.customPublicKey].orEmpty(),
        ),
        recentPeers = decodeRecentPeers(this[Keys.recentPeers].orEmpty()),
    )

    /** Ensures this device has a persistent 9-digit RustDesk ID, 16-byte UUID, and Ed25519 signing seed. */
    suspend fun ensureDeviceIdentity(): AppSettings {
        val current = settings.first()
        if (current.deviceId.isNotBlank() && current.deviceUuidBase64.isNotBlank() && current.signSeedBase64.isNotBlank()) {
            return current
        }
        context.rsSettingsStore.edit { prefs ->
            if (prefs[Keys.deviceId].isNullOrBlank()) {
                prefs[Keys.deviceId] = RustDeskConfig.generateDeviceId()
            }
            if (prefs[Keys.deviceUuid].isNullOrBlank()) {
                val u = UUID.randomUUID()
                val bytes = ByteArray(16)
                for (i in 0 until 8) {
                    bytes[i] = ((u.mostSignificantBits ushr ((7 - i) * 8)) and 0xFF).toByte()
                    bytes[8 + i] = ((u.leastSignificantBits ushr ((7 - i) * 8)) and 0xFF).toByte()
                }
                prefs[Keys.deviceUuid] = Base64.getEncoder().encodeToString(bytes)
            }
            if (prefs[Keys.signSeed].isNullOrBlank()) {
                prefs[Keys.signSeed] = Base64.getEncoder().encodeToString(RustDeskCrypto.randomBytes(32))
            }
        }
        return settings.first()
    }

    suspend fun regenerateDeviceId(): String {
        val next = RustDeskConfig.generateDeviceId()
        context.rsSettingsStore.edit { it[Keys.deviceId] = next }
        return next
    }

    suspend fun setDarkTheme(option: DarkThemeOption) = context.rsSettingsStore.edit { it[Keys.darkTheme] = option.key }
    suspend fun setAccent(option: AccentColorOption) = context.rsSettingsStore.edit { it[Keys.accent] = option.key }
    suspend fun setColorStyle(option: ColorStyleOption) = context.rsSettingsStore.edit { it[Keys.colorStyle] = option.key }
    suspend fun setDesignSystem(option: DesignSystem) = context.rsSettingsStore.edit { it[Keys.designSystem] = option.key }
    suspend fun setAuroraRimGlow(value: Float) = context.rsSettingsStore.edit { it[Keys.auroraRimGlow] = AuroraDefaults.clampRimGlow(value) }
    suspend fun setScallopedBadges(value: Boolean) = context.rsSettingsStore.edit { it[Keys.scallopedBadges] = value }
    suspend fun setSquareBars(value: Boolean) = context.rsSettingsStore.edit { it[Keys.squareBars] = value }
    suspend fun setWelcomeCompleted(value: Boolean) = context.rsSettingsStore.edit { it[Keys.welcomeCompleted] = value }
    suspend fun setDeviceName(value: String) = context.rsSettingsStore.edit { it[Keys.deviceName] = value.trim() }
    suspend fun setPasswordMode(mode: PasswordMode) = context.rsSettingsStore.edit { it[Keys.passwordMode] = mode.key }
    suspend fun setPermanentPassword(value: String) = context.rsSettingsStore.edit { it[Keys.permanentPassword] = value }
    suspend fun setAutoAcceptWithPassword(value: Boolean) = context.rsSettingsStore.edit { it[Keys.autoAccept] = value }
    suspend fun setRequireConfirmationPrompt(value: Boolean) = context.rsSettingsStore.edit { it[Keys.requireConfirmation] = value }
    suspend fun setKeepScreenAwake(value: Boolean) = context.rsSettingsStore.edit { it[Keys.keepScreenAwake] = value }
    suspend fun setStreamQuality(quality: StreamQuality) = context.rsSettingsStore.edit { it[Keys.streamQuality] = quality.key }
    suspend fun setPreferHevc(value: Boolean) = context.rsSettingsStore.edit { it[Keys.preferHevc] = value }
    suspend fun setDirectLanEnabled(value: Boolean) = context.rsSettingsStore.edit { it[Keys.directLanEnabled] = value }

    suspend fun setServerConfig(config: RustDeskConfig.ServerConfig) = context.rsSettingsStore.edit {
        it[Keys.useCustomServer] = config.useCustomServer
        it[Keys.customIdServer] = config.customIdServer.trim()
        it[Keys.customRelayServer] = config.customRelayServer.trim()
        it[Keys.customPublicKey] = config.customPublicKey.trim()
    }

    suspend fun recordRecentPeer(peer: RecentPeer) = context.rsSettingsStore.edit { prefs ->
        val existing = decodeRecentPeers(prefs[Keys.recentPeers].orEmpty())
            .filterNot { it.id == peer.id }
        val updated = (listOf(peer) + existing).take(15)
        prefs[Keys.recentPeers] = encodeRecentPeers(updated)
    }

    suspend fun removeRecentPeer(id: String) = context.rsSettingsStore.edit { prefs ->
        val updated = decodeRecentPeers(prefs[Keys.recentPeers].orEmpty()).filterNot { it.id == id }
        prefs[Keys.recentPeers] = encodeRecentPeers(updated)
    }

    private companion object {
        const val ROW_SEP = "\u001E"
        const val COL_SEP = "\u001F"

        fun encodeRecentPeers(peers: List<RecentPeer>): String =
            peers.joinToString(ROW_SEP) { p ->
                listOf(
                    p.id.replace(ROW_SEP, "").replace(COL_SEP, ""),
                    p.alias.replace(ROW_SEP, "").replace(COL_SEP, ""),
                    p.platform.replace(ROW_SEP, "").replace(COL_SEP, ""),
                    p.lastConnectedMs.toString(),
                ).joinToString(COL_SEP)
            }

        fun decodeRecentPeers(raw: String): List<RecentPeer> {
            if (raw.isBlank()) return emptyList()
            return raw.split(ROW_SEP).mapNotNull { line ->
                val parts = line.split(COL_SEP)
                val id = parts.getOrNull(0)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                RecentPeer(
                    id = id,
                    alias = parts.getOrNull(1).orEmpty().ifBlank { RustDeskConfig.formatIdForDisplay(id) },
                    platform = parts.getOrNull(2).orEmpty().ifBlank { "Android" },
                    lastConnectedMs = parts.getOrNull(3)?.toLongOrNull() ?: 0L,
                )
            }
        }
    }
}
