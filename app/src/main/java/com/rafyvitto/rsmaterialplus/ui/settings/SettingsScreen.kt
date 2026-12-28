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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WavingHand
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.CropSquare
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafyvitto.rsmaterialplus.R
import com.rafyvitto.rsmaterialplus.data.PasswordMode
import com.rafyvitto.rsmaterialplus.data.StreamQuality
import com.rafyvitto.rsmaterialplus.remote.network.RustDeskConfig
import com.rafyvitto.rsmaterialplus.ui.RSViewModel
import com.rafyvitto.rsmaterialplus.ui.Route
import com.rafyvitto.rsmaterialplus.ui.ServerTestState
import com.rafyvitto.rsmaterialplus.ui.components.ConfirmDialog
import com.rafyvitto.rsmaterialplus.ui.components.PageScaffold
import com.rafyvitto.rsmaterialplus.ui.components.SectionHeader
import com.rafyvitto.rsmaterialplus.ui.components.TextInputDialog
import com.rafyvitto.rsmaterialplus.ui.theme.AccentColorOption
import com.rafyvitto.rsmaterialplus.ui.theme.AuroraGlowSlider
import com.rafyvitto.rsmaterialplus.ui.theme.ColorStyleOption
import com.rafyvitto.rsmaterialplus.ui.theme.DarkThemeOption
import com.rafyvitto.rsmaterialplus.ui.theme.DesignSystem
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveButtonGroupItem
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveConnectedButtonGroup
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveSegmentedColumn
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveSegmentedRow
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveSwitch
import com.rafyvitto.rsmaterialplus.ui.theme.LocalGlass
import com.rafyvitto.rsmaterialplus.ui.theme.M3ExpressiveMotion
import com.rafyvitto.rsmaterialplus.ui.theme.M3ExpressivePolygons
import com.rafyvitto.rsmaterialplus.ui.theme.generateStyledColorScheme
import kotlin.math.roundToInt

/**
 * Settings screen modeled 1:1 on ContactsMaterialPlus's layout:
 * Appearance (Theme, 4 Design Systems, Aurora controls, Bar Shape, Accent Swatches, Palette Style),
 * RustDesk Network & Server, Security & Remote Access, Permissions, and About.
 */
@Composable
fun SettingsScreen(vm: RSViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val a11yEnabled by vm.accessibilityEnabled.collectAsStateWithLifecycle()
    val serverTest by vm.serverTest.collectAsStateWithLifecycle()
    val theme = settings.theme
    val appName = stringResource(R.string.app_name)

    var editIdServer by remember { mutableStateOf(false) }
    var editRelayServer by remember { mutableStateOf(false) }
    var editPublicKey by remember { mutableStateOf(false) }
    var editPermanentPwd by remember { mutableStateOf(false) }
    var editDeviceName by remember { mutableStateOf(false) }
    var confirmRegenerateId by remember { mutableStateOf(false) }

    PageScaffold(title = "Settings", onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
        ) {
            // ---- Appearance (exact ContactsMaterialPlus layout) ------------------------------
            SectionHeader("Appearance")
            ExpressiveConnectedButtonGroup(
                items = listOf(
                    ExpressiveButtonGroupItem(DarkThemeOption.SYSTEM, "System", Icons.Filled.BrightnessAuto),
                    ExpressiveButtonGroupItem(DarkThemeOption.LIGHT, "Light", Icons.Filled.LightMode),
                    ExpressiveButtonGroupItem(DarkThemeOption.DARK, "Dark", Icons.Filled.DarkMode),
                ),
                selectedValue = theme.darkTheme,
                onSelect = vm::setDarkTheme,
                height = 48.dp,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "Design system",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp, bottom = 8.dp),
            )
            ExpressiveSegmentedColumn {
                DesignSystem.entries.forEachIndexed { i, system ->
                    ExpressiveSegmentedRow(
                        index = i,
                        count = DesignSystem.entries.size,
                        selected = theme.designSystem == system,
                        onClick = { vm.setDesignSystem(system) },
                    ) {
                        SettingIcon(
                            when (system) {
                                DesignSystem.EXPRESSIVE -> Icons.Filled.Palette
                                DesignSystem.AURORA -> Icons.Filled.AutoAwesome
                                DesignSystem.FROSTED -> Icons.Filled.AcUnit
                                DesignSystem.LIQUID -> Icons.Filled.WaterDrop
                            },
                            highlighted = theme.designSystem == system,
                        )
                        SettingText(system.label, system.description, Modifier.weight(1f))
                        if (theme.designSystem == system) Icon(Icons.Filled.Check, contentDescription = "Selected")
                    }
                }
            }
            AnimatedVisibility(visible = theme.designSystem == DesignSystem.AURORA) {
                Column {
                    Spacer(Modifier.height(12.dp))
                    ExpressiveSegmentedColumn {
                        ExpressiveSegmentedRow(index = 0, count = 2) {
                            Column(Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Aurora rim glow", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${(theme.auroraRimGlow * 100f).roundToInt()}%",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.tertiary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                AuroraGlowSlider(
                                    value = theme.auroraRimGlow,
                                    onValueChange = vm::setAuroraRimGlow,
                                )
                            }
                        }
                        ExpressiveSegmentedRow(
                            index = 1,
                            count = 2,
                            onClick = { vm.setScallopedBadges(!theme.scallopedBadges) },
                            contentPadding = PaddingValues(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                        ) {
                            SettingIcon(Icons.Filled.AutoAwesome, highlighted = theme.scallopedBadges)
                            SettingText("Scalloped badges", "Cookie-shaped icon seats instead of circles", Modifier.weight(1f))
                            ExpressiveSwitch(checked = theme.scallopedBadges, onCheckedChange = vm::setScallopedBadges)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Navigation bar shape",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp, bottom = 8.dp),
            )
            ExpressiveConnectedButtonGroup(
                items = listOf(
                    ExpressiveButtonGroupItem(false, "Rounded", Icons.Outlined.Circle),
                    ExpressiveButtonGroupItem(true, "Squared", Icons.Outlined.CropSquare),
                ),
                selectedValue = settings.squareBars,
                onSelect = vm::setSquareBars,
                height = 48.dp,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "Accent color",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp, bottom = 8.dp),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp, vertical = 4.dp),
            ) {
                AccentColorOption.entries.forEach { option ->
                    AccentSwatch(option, selected = theme.accent == option) { vm.setAccent(option) }
                }
            }
            Text(
                theme.accent.label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp, top = 4.dp),
            )
            Spacer(Modifier.height(12.dp))
            ExpressiveSegmentedColumn {
                ColorStyleOption.entries.forEachIndexed { i, style ->
                    ExpressiveSegmentedRow(
                        index = i,
                        count = ColorStyleOption.entries.size,
                        selected = theme.colorStyle == style,
                        onClick = { vm.setColorStyle(style) },
                    ) {
                        StylePreview(style)
                        SettingText(style.label, style.description, Modifier.weight(1f))
                        if (theme.colorStyle == style) Icon(Icons.Filled.Check, contentDescription = "Selected")
                    }
                }
            }

            // ---- RustDesk Server -------------------------------------------------------------
            SectionHeader("RustDesk server")
            ExpressiveConnectedButtonGroup(
                items = listOf(
                    ExpressiveButtonGroupItem(false, "Public", Icons.Filled.Cloud),
                    ExpressiveButtonGroupItem(true, "Self-hosted", Icons.Filled.Dns),
                ),
                selectedValue = settings.server.useCustomServer,
                onSelect = { custom -> vm.updateServerConfig { it.copy(useCustomServer = custom) } },
                height = 48.dp,
            )
            Spacer(Modifier.height(12.dp))
            ExpressiveSegmentedColumn {
                val custom = settings.server.useCustomServer
                val rowCount = if (custom) 4 else 2
                if (custom) {
                    NavRow(
                        0, rowCount, Icons.Filled.Dns, "ID server (hbbs)",
                        settings.server.customIdServer.ifBlank { "Not set (e.g. rustdesk.example.com:21116)" },
                    ) { editIdServer = true }
                    NavRow(
                        1, rowCount, Icons.Filled.Router, "Relay server (hbbr)",
                        settings.server.customRelayServer.ifBlank { "Auto from ID server (port 21117)" },
                    ) { editRelayServer = true }
                    NavRow(
                        2, rowCount, Icons.Filled.Key, "Server public key",
                        if (settings.server.customPublicKey.isBlank()) "None (key-less server)" else "Configured (${settings.server.customPublicKey.take(12)}...)",
                    ) { editPublicKey = true }
                } else {
                    NavRow(
                        0, rowCount, Icons.Filled.Cloud, "Default RustDesk server",
                        "${RustDeskConfig.DEFAULT_ID_SERVER}:${RustDeskConfig.DEFAULT_RENDEZVOUS_PORT}",
                    ) { vm.testServerConnection() }
                }
                val testSummary = when (val st = serverTest) {
                    ServerTestState.Idle -> "Check connectivity to ${settings.server.effectiveIdServer}"
                    ServerTestState.Testing -> "Testing server..."
                    is ServerTestState.Success -> "Reachable (${st.latencyMs} ms)"
                    is ServerTestState.Failed -> "Failed: ${st.message}"
                }
                NavRow(
                    rowCount - 1, rowCount, Icons.Filled.NetworkCheck, "Test server connection",
                    testSummary,
                ) { vm.testServerConnection() }
            }

            // ---- Security & Remote Access ----------------------------------------------------
            SectionHeader("Security & remote access")
            ExpressiveSegmentedColumn {
                NavRow(
                    0, 8, Icons.Filled.Smartphone, "Device name",
                    settings.deviceName,
                ) { editDeviceName = true }
                NavRow(
                    1, 8, Icons.Filled.Badge, "Device ID",
                    "${RustDeskConfig.formatIdForDisplay(settings.deviceId)} · Tap to regenerate",
                ) { confirmRegenerateId = true }
                NavRow(
                    2, 8, Icons.Filled.Password, "Permanent password",
                    if (settings.permanentPassword.isBlank()) "Not set" else "Configured (tap to change)",
                ) { editPermanentPwd = true }
                ToggleRow(
                    3, 8, Icons.Filled.VerifiedUser, "Auto-accept valid password",
                    "Connect immediately when the remote agent enters the right password",
                    settings.autoAcceptWithPassword,
                    vm::setAutoAcceptWithPassword,
                )
                ToggleRow(
                    4, 8, Icons.Filled.Security, "Always prompt before control",
                    "Show an on-screen Allow / Decline prompt even when password matches",
                    settings.requireConfirmationPrompt,
                    vm::setRequireConfirmationPrompt,
                )
                ToggleRow(
                    5, 8, Icons.Filled.HighQuality, "Prefer HEVC (H.265) hardware video",
                    "~40% sharper UI text at the same bitrate; falls back to H.264 automatically",
                    settings.preferHevc,
                    vm::setPreferHevc,
                )
                ToggleRow(
                    6, 8, Icons.Filled.Router, "Direct LAN fast mode (port 21118)",
                    "Allow direct Wi-Fi/LAN IP connections with sub-20ms latency and no relay cap",
                    settings.directLanEnabled,
                    vm::setDirectLanEnabled,
                )
                ToggleRow(
                    7, 8, Icons.Filled.Visibility, "Keep screen awake",
                    "Prevent screen sleep while controlling a remote device",
                    settings.keepScreenAwake,
                    vm::setKeepScreenAwake,
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Password mode",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp, bottom = 8.dp),
            )
            ExpressiveSegmentedColumn {
                PasswordMode.entries.forEachIndexed { i, mode ->
                    ExpressiveSegmentedRow(
                        index = i,
                        count = PasswordMode.entries.size,
                        selected = settings.passwordMode == mode,
                        onClick = { vm.setPasswordMode(mode) },
                    ) {
                        SettingIcon(Icons.Filled.Lock, highlighted = settings.passwordMode == mode)
                        SettingText(mode.label, mode.description, Modifier.weight(1f))
                        if (settings.passwordMode == mode) Icon(Icons.Filled.Check, contentDescription = "Selected")
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Screen sharing quality",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp, bottom = 8.dp),
            )
            ExpressiveConnectedButtonGroup(
                items = StreamQuality.entries.map { q ->
                    ExpressiveButtonGroupItem(q, q.label, Icons.Filled.HighQuality)
                },
                selectedValue = settings.streamQuality,
                onSelect = vm::setStreamQuality,
                height = 48.dp,
            )

            // ---- Permissions & Setup ---------------------------------------------------------
            SectionHeader("Permissions & setup")
            ExpressiveSegmentedColumn {
                NavRow(
                    0, 2, Icons.Filled.AccessibilityNew, "Full remote control service",
                    if (a11yEnabled) "Enabled — remote agents can tap, swipe & type"
                    else "Disabled — tap to open Android Accessibility settings",
                ) {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
                NavRow(
                    1, 2, Icons.Filled.WavingHand, "Re-open welcome guide",
                    "Walk through design engine and permission setup again",
                ) {
                    vm.navigate(Route.Welcome)
                }
            }

            // ---- About -----------------------------------------------------------------------
            SectionHeader("About")
            ExpressiveSegmentedColumn {
                NavRow(
                    0, 1, Icons.Filled.Info, "About $appName",
                    "RustDesk protocol details, credits & open-source licenses",
                ) {
                    vm.navigate(Route.About)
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

@Composable
private fun SettingIcon(icon: ImageVector, highlighted: Boolean = false) {
    val glass = LocalGlass.current
    val shape = if (glass.isAurora && !glass.scallopedBadges) CircleShape else M3ExpressivePolygons.Cookie9Sided
    val container = when {
        glass.isAurora && highlighted -> MaterialTheme.colorScheme.surfaceContainerHighest
        glass.isAurora -> MaterialTheme.colorScheme.primaryContainer
        highlighted -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val tint = when {
        glass.isAurora && highlighted -> MaterialTheme.colorScheme.tertiary
        glass.isAurora -> MaterialTheme.colorScheme.primary
        highlighted -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(shape)
            .background(container),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun SettingText(title: String, summary: String?, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 14.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (!summary.isNullOrBlank()) {
            Text(
                summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ToggleRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    summary: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    ExpressiveSegmentedRow(
        index = index,
        count = count,
        onClick = { onChange(!checked) },
        contentPadding = PaddingValues(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
    ) {
        SettingIcon(icon)
        SettingText(title, summary, Modifier.weight(1f))
        ExpressiveSwitch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun NavRow(index: Int, count: Int, icon: ImageVector, title: String, summary: String?, onClick: () -> Unit) {
    ExpressiveSegmentedRow(index = index, count = count, onClick = onClick) {
        SettingIcon(icon)
        SettingText(title, summary, Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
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
