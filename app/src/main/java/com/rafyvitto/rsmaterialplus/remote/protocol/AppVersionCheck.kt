package com.rafyvitto.rsmaterialplus.remote.protocol

import com.rafyvitto.rsmaterialplus.remote.network.RustDeskConfig

/**
 * Encodes the RS Material+ app version as SemVer build metadata inside RustDesk's wire `version`
 * string (`<protocol>+rsm-<appVersion>`, e.g. `1.4.0+rsm-1.0.0`) and verifies that both connected
 * RS Material+ devices are running the exact same app version.
 */
object AppVersionCheck {
    private const val MARKER = "+rsm-"

    sealed class Result {
        data class Match(val appVersion: String) : Result()
        data object ExternalRustDeskPeer : Result()
        data class Mismatch(val localVersion: String, val remoteVersion: String) : Result() {
            fun errorMessage(): String =
                "Version mismatch: this device is running RS Material+ v$localVersion, but the other device is running v$remoteVersion. Update both devices to the same version to connect."
        }
    }

    fun buildWireVersion(appVersion: String): String =
        "${RustDeskConfig.PROTOCOL_VERSION}$MARKER${appVersion.trim()}"

    fun extractAppVersion(wireVersion: String): String? {
        val idx = wireVersion.indexOf(MARKER)
        if (idx < 0) return null
        return wireVersion.substring(idx + MARKER.length).trim().takeIf { it.isNotEmpty() }
    }

    fun check(localAppVersion: String, remoteWireVersion: String): Result {
        val remoteApp = extractAppVersion(remoteWireVersion) ?: return Result.ExternalRustDeskPeer
        val local = localAppVersion.trim()
        return if (local == remoteApp) {
            Result.Match(local)
        } else {
            Result.Mismatch(localVersion = local, remoteVersion = remoteApp)
        }
    }
}
