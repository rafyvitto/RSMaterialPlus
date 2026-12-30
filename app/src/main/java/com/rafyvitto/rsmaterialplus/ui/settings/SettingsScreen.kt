package com.rafyvitto.rsmaterialplus.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.WavingHand
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafyvitto.rsmaterialplus.BuildConfig
import com.rafyvitto.rsmaterialplus.R
import com.rafyvitto.rsmaterialplus.data.PasswordMode
import com.rafyvitto.rsmaterialplus.data.StreamQuality
import com.rafyvitto.rsmaterialplus.remote.network.RustDeskConfig
import com.rafyvitto.rsmaterialplus.ui.RSViewModel
import com.rafyvitto.rsmaterialplus.ui.Route
import com.rafyvitto.rsmaterialplus.ui.ServerTestState
import com.rafyvitto.rsmaterialplus.ui.components.ConfirmDialog
import com.rafyvitto.rsmaterialplus.ui.components.PageScaffold
import com.rafyvitto.rsmaterialplus.ui.components.TextInputDialog
import com.rafyvitto.rsmaterialplus.ui.theme.AccentColorOption
import com.rafyvitto.rsmaterialplus.ui.theme.AuroraGlowSlider
import com.rafyvitto.rsmaterialplus.ui.theme.ColorStyleOption
import com.rafyvitto.rsmaterialplus.ui.theme.DarkThemeOption
import com.rafyvitto.rsmaterialplus.ui.theme.DesignSystem
import com.rafyvitto.rsmaterialplus.ui.theme.M3ExpressiveMotion
import com.rafyvitto.rsmaterialplus.ui.theme.M3ExpressivePolygons
import com.rafyvitto.rsmaterialplus.ui.theme.generateStyledColorScheme
import kotlin.math.roundToInt

/**
 * Modernized Foldate-inspired Settings screen (ported from LauncherMaterialPlus commit 7b34516):
 * adaptive grouped 24dp section cards, luminous active-style Hero Banner, tinted 32dp IconTiles,
 * right-aligned live values, wrap choice pills, and raised segmented pill tracks.
 */
@Composable
fun SettingsScreen(vm: RSViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val a11yEnabled by vm.accessibilityEnabled.collectAsStateWithLifecycle()
    val serverTest by vm.serverTest.collectAsStateWithLifecycle()
    val theme = settings.theme
    val cs = MaterialTheme.colorScheme
    val appName = stringResource(R.string.app_name)
    val versionName = remember(context) {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            .getOrNull()
            .orEmpty()
            .ifBlank { BuildConfig.VERSION_NAME }
    }

    var editIdServer by remember { mutableStateOf(false) }
    var editRelayServer by remember { mutableStateOf(false) }
    var editPublicKey by remember { mutableStateOf(false) }
    var editPermanentPwd by remember { mutableStateOf(false) }
    var editDeviceName by remember { mutableStateOf(false) }
    var confirmRegenerateId by remember { mutableStateOf(false) }

    PageScaffold(title = "Settings", onBack = onBack) { padding ->
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                // Signature active-style luminous Hero Banner (Foldate brandBrush pattern)
                SettingsHeroBanner(
                    title = theme.designSystem.label,
                    subtitle = theme.designSystem.description,
                    icon = designSystemIcon(theme.designSystem),
                    brush = designSystemHeroBrush(theme.designSystem, cs),
                    badgeText = "Active style",
                    iconShape = designSystemHeroIconShape(theme.designSystem),
                )

                // ---- Design System -----------------------------------------------------------
                SettingsSectionGroup(
                    title = "Design system",
                    footer = if (theme.designSystem == DesignSystem.AURORA) {
                        "Aurora Expressive uses velvet aubergine surfaces with luminous orchid-to-cyan gradient rims."
                    } else {
                        "Applies across Share, Connect, Recent, Remote Viewer HUD, and Settings."
                    },
                ) {
                    Box(modifier = Modifier.padding(16.dp)) {
                        SettingsChoicePills(
                            options = DesignSystem.entries,
                            selected = theme.designSystem,
                            label = { it.label },
                            onPick = vm::setDesignSystem,
                        )
                    }

                    AnimatedVisibility(visible = theme.designSystem == DesignSystem.AURORA) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            SettingsRowDivider(inset = 16.dp)
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Aurora rim glow",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = "${(theme.auroraRimGlow * 100f).roundToInt()}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = FontFamily.Monospace,
                                        color = cs.tertiary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                AuroraGlowSlider(
                                    value = theme.auroraRimGlow,
                                    onValueChange = vm::setAuroraRimGlow,
                                )
                            }
                            SettingsRowDivider(inset = 60.dp)
                            SettingsToggleRow(
                                title = "Scalloped badges",
                                subtitle = "Cookie-shaped icon medallions instead of circles",
                                icon = Icons.Filled.AutoAwesome,
                                iconTint = cs.tertiary,
                                checked = theme.scallopedBadges,
                                onCheckedChange = vm::setScallopedBadges,
                            )
                        }
                    }
                }

                // ---- Theme & Colors ----------------------------------------------------------
                SettingsSectionGroup(title = "Theme & colors") {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Color mode", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            Text(
                                text = when (theme.darkTheme) {
                                    DarkThemeOption.SYSTEM -> "Follow system"
                                    DarkThemeOption.LIGHT -> "Light"
                                    DarkThemeOption.DARK -> "Dark"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                        SettingsSegmentedTrack(
                            options = listOf(DarkThemeOption.SYSTEM, DarkThemeOption.LIGHT, DarkThemeOption.DARK),
                            selected = theme.darkTheme,
                            label = {
                                when (it) {
                                    DarkThemeOption.SYSTEM -> "System"
                                    DarkThemeOption.LIGHT -> "Light"
                                    DarkThemeOption.DARK -> "Dark"
                                }
                            },
                            onPick = vm::setDarkTheme,
                        )
                    }

                    SettingsRowDivider(inset = 16.dp)

                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Navigation bar shape", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            Text(
                                text = if (settings.squareBars) "Squared" else "Rounded",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                        SettingsSegmentedTrack(
                            options = listOf(false, true),
                            selected = settings.squareBars,
                            label = { if (it) "Squared" else "Rounded" },
                            onPick = vm::setSquareBars,
                        )
                    }

                    SettingsRowDivider(inset = 16.dp)

                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Accent color", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            Text(
                                text = theme.accent.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = cs.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(vertical = 2.dp),
                        ) {
                            AccentColorOption.entries.forEach { option ->
                                AccentSwatch(option, selected = theme.accent == option) { vm.setAccent(option) }
                            }
                        }
                    }

                    SettingsRowDivider(inset = 16.dp)

                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Palette style", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text(
                                    text = theme.colorStyle.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                            StylePreview(theme.colorStyle)
                        }
                        SettingsChoicePills(
                            options = ColorStyleOption.entries,
                            selected = theme.colorStyle,
                            label = { it.label },
                            onPick = vm::setColorStyle,
                        )
                    }
                }

                // ---- RustDesk Server ---------------------------------------------------------
                SettingsSectionGroup(
                    title = "RustDesk server",
                    footer = "Public uses rs-ny.rustdesk.com. Self-hosted lets you point at your own hbbs/hbbr relay and Ed25519 key.",
                ) {
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        SettingsSegmentedTrack(
                            options = listOf(false, true),
                            selected = settings.server.useCustomServer,
                            label = { if (it) "Self-hosted" else "Public" },
                            onPick = { custom -> vm.updateServerConfig { it.copy(useCustomServer = custom) } },
                        )
                    }

                    SettingsRowDivider(inset = 16.dp)

                    if (settings.server.useCustomServer) {
                        SettingsMenuRow(
                            title = "ID server (hbbs)",
                            icon = Icons.Filled.Dns,
                            value = settings.server.customIdServer.ifBlank { "Not set" },
                            iconTint = cs.primary,
                            onClick = { editIdServer = true },
                        )
                        SettingsRowDivider()
                        SettingsMenuRow(
                            title = "Relay server (hbbr)",
                            icon = Icons.Filled.Router,
                            value = settings.server.customRelayServer.ifBlank { "Auto :21117" },
                            iconTint = cs.secondary,
                            onClick = { editRelayServer = true },
                        )
                        SettingsRowDivider()
                        SettingsMenuRow(
                            title = "Server public key",
                            icon = Icons.Filled.Key,
                            value = if (settings.server.customPublicKey.isBlank()) "None" else "Set",
                            iconTint = cs.tertiary,
                            onClick = { editPublicKey = true },
                        )
                    } else {
                        SettingsMenuRow(
                            title = "Default server",
                            icon = Icons.Filled.Cloud,
                            value = "${RustDeskConfig.DEFAULT_ID_SERVER}:${RustDeskConfig.DEFAULT_RENDEZVOUS_PORT}",
                            iconTint = cs.primary,
                            onClick = { vm.testServerConnection() },
                        )
                    }

                    SettingsRowDivider()

                    val testValue = when (val st = serverTest) {
                        ServerTestState.Idle -> "Check"
                        ServerTestState.Testing -> "Testing…"
                        is ServerTestState.Success -> "${st.latencyMs} ms"
                        is ServerTestState.Failed -> "Failed"
                    }
                    val testSubtitle = when (val st = serverTest) {
                        ServerTestState.Idle -> "Verify reachability to ${settings.server.effectiveIdServer}"
                        ServerTestState.Testing -> "Contacting ${settings.server.effectiveIdServer}…"
                        is ServerTestState.Success -> "Server reachable (${st.latencyMs} ms RTT)"
                        is ServerTestState.Failed -> st.message
                    }
                    SettingsMenuRow(
                        title = "Test server connection",
                        subtitle = testSubtitle,
                        icon = Icons.Filled.NetworkCheck,
                        value = testValue,
                        iconTint = cs.tertiary,
                        onClick = { vm.testServerConnection() },
                    )
                }

                // ---- Identity & Access Control -----------------------------------------------
                SettingsSectionGroup(title = "Identity & access") {
                    SettingsMenuRow(
                        title = "Device name",
                        icon = Icons.Filled.Smartphone,
                        value = settings.deviceName,
                        iconTint = cs.primary,
                        onClick = { editDeviceName = true },
                    )
                    SettingsRowDivider()
                    SettingsMenuRow(
                        title = "Device ID",
                        subtitle = "Tap to generate a new 9-digit RustDesk ID",
                        icon = Icons.Filled.Badge,
                        value = RustDeskConfig.formatIdForDisplay(settings.deviceId),
                        iconTint = cs.secondary,
                        onClick = { confirmRegenerateId = true },
                    )
                    SettingsRowDivider()
                    SettingsMenuRow(
                        title = "Permanent password",
                        icon = Icons.Filled.Password,
                        value = if (settings.permanentPassword.isBlank()) "Not set" else "Configured",
                        iconTint = cs.tertiary,
                        onClick = { editPermanentPwd = true },
                    )
                    SettingsRowDivider(inset = 16.dp)
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Password mode", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        SettingsSegmentedTrack(
                            options = PasswordMode.entries,
                            selected = settings.passwordMode,
                            label = { it.label },
                            onPick = vm::setPasswordMode,
                        )
                        Text(
                            text = settings.passwordMode.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                    SettingsRowDivider(inset = 60.dp)
                    SettingsToggleRow(
                        title = "Auto-accept valid password",
                        subtitle = "Connect immediately when the remote agent enters the right password",
                        icon = Icons.Filled.VerifiedUser,
                        iconTint = cs.primary,
                        checked = settings.autoAcceptWithPassword,
                        onCheckedChange = vm::setAutoAcceptWithPassword,
                    )
                    SettingsRowDivider()
                    SettingsToggleRow(
                        title = "Always prompt before control",
                        subtitle = "Show an on-screen Allow / Decline prompt even when password matches",
                        icon = Icons.Filled.Security,
                        iconTint = cs.secondary,
                        checked = settings.requireConfirmationPrompt,
                        onCheckedChange = vm::setRequireConfirmationPrompt,
                    )
                }

                // ---- Video & Performance -----------------------------------------------------
                SettingsSectionGroup(title = "Video & performance") {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Stream quality", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            Text(
                                text = "${settings.streamQuality.maxWidth}p · ${settings.streamQuality.fps} fps",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = FontFamily.Monospace,
                                color = cs.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        SettingsChoicePills(
                            options = StreamQuality.entries,
                            selected = settings.streamQuality,
                            label = { it.label },
                            onPick = vm::setStreamQuality,
                        )
                    }
                    SettingsRowDivider(inset = 60.dp)
                    SettingsToggleRow(
                        title = "Prefer HEVC (H.265) hardware video",
                        subtitle = "~40% sharper UI text at the same bitrate; falls back to H.264 automatically",
                        icon = Icons.Filled.HighQuality,
                        iconTint = cs.primary,
                        checked = settings.preferHevc,
                        onCheckedChange = vm::setPreferHevc,
                    )
                    SettingsRowDivider()
                    SettingsToggleRow(
                        title = "Direct LAN fast mode (port 21118)",
                        subtitle = "Allow direct Wi-Fi/LAN IP connections with sub-20ms latency and no relay cap",
                        icon = Icons.Filled.Router,
                        iconTint = cs.tertiary,
                        checked = settings.directLanEnabled,
                        onCheckedChange = vm::setDirectLanEnabled,
                    )
                    SettingsRowDivider()
                    SettingsToggleRow(
                        title = "Keep screen awake",
                        subtitle = "Prevent screen sleep while controlling a remote device",
                        icon = Icons.Filled.Visibility,
                        iconTint = cs.secondary,
                        checked = settings.keepScreenAwake,
                        onCheckedChange = vm::setKeepScreenAwake,
                    )
                }

                // ---- Permissions & System ----------------------------------------------------
                SettingsSectionGroup(title = "System") {
                    SettingsMenuRow(
                        title = "Remote control service",
                        subtitle = if (a11yEnabled) "Agents can tap, swipe & type during active sessions"
                        else "Tap to open Android Accessibility settings",
                        icon = Icons.Filled.AccessibilityNew,
                        value = if (a11yEnabled) "Active" else "Off",
                        iconTint = if (a11yEnabled) cs.primary else cs.onSurfaceVariant,
                        onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                    )
                    SettingsRowDivider()
                    SettingsMenuRow(
                        title = "Welcome guide",
                        subtitle = "Replay the studio feature tour and permission setup",
                        icon = Icons.Filled.WavingHand,
                        value = "Tour",
                        iconTint = cs.tertiary,
                        onClick = { vm.navigate(Route.Welcome) },
                    )
                    SettingsRowDivider()
                    SettingsMenuRow(
                        title = "About $appName",
                        subtitle = "Updates, Ko-fi support & open-source licenses",
                        icon = Icons.Filled.Info,
                        value = "v$versionName",
                        iconTint = cs.primary,
                        onClick = { vm.navigate(Route.About) },
                    )
                }
            }
        }
    }

    if (editIdServer) {
        TextInputDialog(
            title = "ID server (hbbs)",
            subtitle = "Enter hostname or IP with optional port (default 21116).",
            initial = settings.server.customIdServer,
            placeholder = "rustdesk.example.com:21116",
            allowBlank = true,
            onConfirm = { v -> vm.updateServerConfig { it.copy(customIdServer = v) } },
            onDismiss = { editIdServer = false },
        )
    }
    if (editRelayServer) {
        TextInputDialog(
            title = "Relay server (hbbr)",
            subtitle = "Leave blank to use the same host as the ID server on port 21117.",
            initial = settings.server.customRelayServer,
            placeholder = "rustdesk.example.com:21117",
            allowBlank = true,
            onConfirm = { v -> vm.updateServerConfig { it.copy(customRelayServer = v) } },
            onDismiss = { editRelayServer = false },
        )
    }
    if (editPublicKey) {
        TextInputDialog(
            title = "Server public key",
            subtitle = "Paste your self-hosted hbbs id_ed25519.pub key (Base64).",
            initial = settings.server.customPublicKey,
            placeholder = "Base64 Ed25519 public key",
            allowBlank = true,
            onConfirm = { v -> vm.updateServerConfig { it.copy(customPublicKey = v) } },
            onDismiss = { editPublicKey = false },
        )
    }
    if (editPermanentPwd) {
        TextInputDialog(
            title = "Permanent password",
            subtitle = "Used when Password mode is set to Permanent or Both.",
            initial = settings.permanentPassword,
            placeholder = "Enter strong password",
            allowBlank = true,
            isPassword = true,
            onConfirm = vm::setPermanentPassword,
            onDismiss = { editPermanentPwd = false },
        )
    }
    if (editDeviceName) {
        TextInputDialog(
            title = "Device name",
            initial = settings.deviceName,
            placeholder = "My Android Phone",
            onConfirm = vm::setDeviceName,
            onDismiss = { editDeviceName = false },
        )
    }
    if (confirmRegenerateId) {
        ConfirmDialog(
            title = "Generate a new device ID?",
            message = "Your current 9-digit RustDesk ID will be replaced. Anyone with the old ID will need your new ID to connect.",
            confirmLabel = "Regenerate",
            onConfirm = vm::regenerateDeviceId,
            onDismiss = { confirmRegenerateId = false },
        )
    }
}

/** Accent swatch: circle at rest, morphs into a 9-sided cookie when selected. */
@Composable
private fun AccentSwatch(option: AccentColorOption, selected: Boolean, onClick: () -> Unit) {
    val ring by animateDpAsState(if (selected) 3.dp else 0.dp, M3ExpressiveMotion.fastSpatial(), label = "ring")
    val shape = if (selected) M3ExpressivePolygons.Cookie9Sided else CircleShape
    Box(
        modifier = Modifier
            .size(52.dp)
            .border(BorderStroke(ring, MaterialTheme.colorScheme.primary), CircleShape)
            .padding(5.dp)
            .clip(shape)
            .background(
                if (option == AccentColorOption.WALLPAPER) MaterialTheme.colorScheme.primary else Color(option.seedColorArgb),
            )
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = option.label
                this.selected = selected
            },
        contentAlignment = Alignment.Center,
    ) {
        when {
            selected -> Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            option == AccentColorOption.WALLPAPER -> Icon(
                Icons.Filled.Wallpaper,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** Three-dot primary / secondary / tertiary preview of a palette style. */
@Composable
private fun StylePreview(style: ColorStyleOption) {
    val seed = MaterialTheme.colorScheme.primary
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val scheme = remember(seed, style, dark) { generateStyledColorScheme(seed, style, dark) }
    Row(
        horizontalArrangement = Arrangement.spacedBy((-6).dp),
        modifier = Modifier
            .clip(CircleShape)
            .background(scheme.surfaceContainerHighest)
            .padding(6.dp),
    ) {
        listOf(scheme.primary, scheme.secondary, scheme.tertiary).forEach {
            Box(
                Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(it),
            )
        }
    }
}
