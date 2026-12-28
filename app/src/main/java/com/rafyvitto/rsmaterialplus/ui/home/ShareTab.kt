package com.rafyvitto.rsmaterialplus.ui.home

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafyvitto.rsmaterialplus.data.PasswordMode
import com.rafyvitto.rsmaterialplus.remote.network.RustDeskConfig
import com.rafyvitto.rsmaterialplus.remote.network.ServerStatus
import com.rafyvitto.rsmaterialplus.ui.RSViewModel
import com.rafyvitto.rsmaterialplus.ui.Route
import com.rafyvitto.rsmaterialplus.ui.components.SectionHeader
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveButton
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveButtonSize
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveButtonVariant
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveSegmentedColumn
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveSegmentedRow
import com.rafyvitto.rsmaterialplus.ui.theme.LocalGlass
import com.rafyvitto.rsmaterialplus.ui.theme.M3ExpressivePolygons
import com.rafyvitto.rsmaterialplus.ui.theme.glassBorder
import com.rafyvitto.rsmaterialplus.ui.theme.glassSheen

@Composable
fun ShareTab(
    vm: RSViewModel,
    contentPadding: PaddingValues,
    onRequestScreenCapture: () -> Unit,
) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val hostState by vm.hostState.collectAsStateWithLifecycle()
    val a11yEnabled by vm.accessibilityEnabled.collectAsStateWithLifecycle()
    val glass = LocalGlass.current
    var showPassword by rememberSaveable { mutableStateOf(true) }

    val formattedId = RustDeskConfig.formatIdForDisplay(settings.deviceId.ifBlank { "---------" })
    val activePassword = when (settings.passwordMode) {
        PasswordMode.PERMANENT -> settings.permanentPassword.ifBlank { "Not set" }
        PasswordMode.ONE_TIME, PasswordMode.BOTH -> hostState.oneTimePassword
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(8.dp))

        // ---- Hero Credentials Card -----------------------------------------------------------
        val heroShape = RoundedCornerShape(28.dp)
        Surface(
            shape = heroShape,
            color = glass.tint(MaterialTheme.colorScheme.primaryContainer),
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            border = glassBorder(glass, emphasized = true),
            modifier = Modifier
                .fillMaxWidth()
                .glassSheen(glass),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                // Status eyebrow pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusEyebrow(isSharing = hostState.isSharing, serverStatus = hostState.serverStatus)
                    IconButton(
                        onClick = {
                            val shareBody = "Remote Support ID: $formattedId\nPassword: $activePassword"
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareBody)
                            }
                            context.startActivity(Intent.createChooser(intent, "Share support credentials"))
                        },
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "Share credentials")
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    "YOUR SUPPORT ID",
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = formattedId,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                        ),
                    )
                    IconButton(onClick = { vm.copyToClipboard("Support ID", settings.deviceId) }) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy ID")
                    }
                }

                if (hostState.isSharing && !hostState.localIpAddress.isNullOrBlank()) {
                    val lanEndpoint = hostState.localIpAddress!!
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "DIRECT LAN · $lanEndpoint · ${hostState.activeCodecLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                        )
                        IconButton(
                            onClick = { vm.copyToClipboard("LAN IP", lanEndpoint) },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy LAN IP", modifier = Modifier.size(16.dp))
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                // Password pill container
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = if (glass.active) 0.35f else 0.55f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (settings.passwordMode == PasswordMode.PERMANENT) "PERMANENT PASSWORD"
                                else "ONE-TIME PASSWORD",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = if (showPassword) activePassword else "••••••••",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password",
                            )
                        }
                        if (settings.passwordMode != PasswordMode.PERMANENT) {
                            IconButton(onClick = vm::rotateOneTimePassword) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Generate new password")
                            }
                        }
                        IconButton(onClick = { vm.copyToClipboard("Password", activePassword) }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy password")
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                if (hostState.isSharing) {
                    ExpressiveButton(
                        onClick = vm::stopHostSharing,
                        variant = ExpressiveButtonVariant.DESTRUCTIVE,
                        size = ExpressiveButtonSize.L,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Stop sharing screen", fontWeight = FontWeight.Bold)
                    }
                } else {
                    ExpressiveButton(
                        onClick = onRequestScreenCapture,
                        variant = ExpressiveButtonVariant.FILLED,
                        size = ExpressiveButtonSize.L,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Start sharing screen", fontWeight = FontWeight.Bold)
                    }
                }

                hostState.lastError?.let { err ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        // ---- Active Remote Sessions ----------------------------------------------------------
        if (hostState.activeSessions.isNotEmpty()) {
            SectionHeader("Active support sessions (${hostState.activeSessions.size})")
            ExpressiveSegmentedColumn {
                hostState.activeSessions.forEachIndexed { idx, session ->
                    ExpressiveSegmentedRow(index = idx, count = hostState.activeSessions.size) {
                        RowIconSeat(Icons.Filled.Lock, highlighted = true)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(session.remotePeerName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "${session.remotePlatform} · ${if (session.secured) "E2E Encrypted" else "Connected"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { vm.disconnectHostSession(session.sessionId) }) {
                            Icon(Icons.Filled.Close, contentDescription = "Disconnect", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        // ---- Device Readiness ----------------------------------------------------------------
        SectionHeader("Remote control readiness")
        ExpressiveSegmentedColumn {
            ExpressiveSegmentedRow(
                index = 0,
                count = 3,
                onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
            ) {
                RowIconSeat(
                    if (a11yEnabled) Icons.Filled.CheckCircle else Icons.Filled.AccessibilityNew,
                    highlighted = a11yEnabled,
                )
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text("Full device control", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        if (a11yEnabled) "Accessibility control active — remote taps, swipes & typing work"
                        else "Tap to enable Accessibility Service for full remote touch control",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (a11yEnabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                    )
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ExpressiveSegmentedRow(
                index = 1,
                count = 3,
                onClick = { vm.navigate(Route.Settings) },
            ) {
                RowIconSeat(Icons.Filled.Dns)
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text("RustDesk server", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        if (settings.server.useCustomServer) "Self-hosted · ${settings.server.effectiveIdServer}"
                        else "Public RustDesk · ${settings.server.effectiveIdServer}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ExpressiveSegmentedRow(
                index = 2,
                count = 3,
                onClick = { vm.navigate(Route.Settings) },
            ) {
                RowIconSeat(Icons.Filled.Lock)
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text("Access & password policy", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "${settings.passwordMode.label} · ${settings.streamQuality.label} video",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun StatusEyebrow(isSharing: Boolean, serverStatus: ServerStatus) {
    val (label, icon, tint) = when {
        !isSharing -> Triple("READY TO SHARE", Icons.Filled.Lock, MaterialTheme.colorScheme.onPrimaryContainer)
        serverStatus is ServerStatus.Online -> Triple(
            "ONLINE · ${serverStatus.latencyMs} MS",
            Icons.Filled.CheckCircle,
            MaterialTheme.colorScheme.primary,
        )
        serverStatus is ServerStatus.Connecting -> Triple(
            "REGISTERING ID...",
            Icons.Filled.Dns,
            MaterialTheme.colorScheme.onPrimaryContainer,
        )
        serverStatus is ServerStatus.Error -> Triple(
            "SERVER ERROR",
            Icons.Filled.Warning,
            MaterialTheme.colorScheme.error,
        )
        else -> Triple("SHARING ACTIVE", Icons.Filled.CheckCircle, MaterialTheme.colorScheme.primary)
    }

    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun RowIconSeat(icon: ImageVector, highlighted: Boolean = false) {
    val glass = LocalGlass.current
    val shape = if (glass.isAurora && !glass.scallopedBadges) CircleShape else M3ExpressivePolygons.Cookie9Sided
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(shape)
            .background(
                if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (highlighted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(20.dp),
        )
    }
}
