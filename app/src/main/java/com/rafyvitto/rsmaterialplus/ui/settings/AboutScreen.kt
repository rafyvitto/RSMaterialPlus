package com.rafyvitto.rsmaterialplus.ui.settings

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafyvitto.rsmaterialplus.BuildConfig
import com.rafyvitto.rsmaterialplus.R
import com.rafyvitto.rsmaterialplus.ui.components.PageScaffold
import com.rafyvitto.rsmaterialplus.ui.components.SectionHeader
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveButton
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveButtonSize
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveButtonVariant
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveHeroBadge
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveLoadingIndicator
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveSegmentedColumn
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveSegmentedRow
import com.rafyvitto.rsmaterialplus.ui.theme.LocalGlass
import com.rafyvitto.rsmaterialplus.ui.theme.M3ExpressivePolygons
import com.rafyvitto.rsmaterialplus.ui.theme.glassBorder
import com.rafyvitto.rsmaterialplus.ui.theme.glassSheen
import com.rafyvitto.rsmaterialplus.update.GitHubRelease
import com.rafyvitto.rsmaterialplus.update.GitHubUpdateManager
import com.rafyvitto.rsmaterialplus.update.GitHubUpdateMath
import com.rafyvitto.rsmaterialplus.update.InAppInstallStage
import com.rafyvitto.rsmaterialplus.update.UpdateStatus

private const val KOFI_URL = "https://ko-fi.com/rafyvitto"

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val appName = stringResource(R.string.app_name)
    val glass = LocalGlass.current
    val versionName = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty().ifBlank { BuildConfig.VERSION_NAME }
    }
    val updateUiState by GitHubUpdateManager.state.collectAsStateWithLifecycle()
    val status = updateUiState.status
    val installStage = updateUiState.installStage

    fun checkUpdates(force: Boolean) {
        if (status is UpdateStatus.Checking) return
        GitHubUpdateManager.checkNow(
            context = context,
            installedVersion = versionName,
            forceRefresh = force,
        )
    }

    // Check once when About opens (reusing session cache if already checked).
    LaunchedEffect(versionName) {
        if (status is UpdateStatus.Idle) checkUpdates(force = false)
    }

    fun openUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            Toast.makeText(context, "Unable to open link", Toast.LENGTH_SHORT).show()
        }
    }

    PageScaffold(title = "About", onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val shape = RoundedCornerShape(28.dp)
            Surface(
                shape = shape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = glassBorder(glass),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .glassSheen(glass),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ExpressiveHeroBadge(
                        icon = Icons.Filled.SupportAgent,
                        size = 84.dp,
                        iconSize = 40.dp,
                        shape = M3ExpressivePolygons.Cookie9Sided,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(appName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "v$versionName",
                        style = MaterialTheme.typography.labelLarge,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        "Native Android remote support built with the ContactsMaterial+ Material 3 Expressive design engine and the open-source RustDesk protocol.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // GitHub Releases In-App Updater Card (ported from LauncherMaterialPlus commit 1b47625)
            UpdateCard(
                versionName = versionName,
                status = status,
                installStage = installStage,
                onCheck = ::checkUpdates,
                onStartUpdate = { release -> GitHubUpdateManager.startUpdate(context, release) },
                onCancelDownload = { GitHubUpdateManager.cancelDownload() },
                onRequestInstallPermission = { openUnknownAppsPermission(context) },
                onOpenUrl = ::openUrl,
            )

            // Ko-fi Support Card (ported from ContactsMaterialPlus)
            SupportCard(appName = appName, onOpenKofi = { openUrl(KOFI_URL) })

            SectionHeader("Open-source foundations")
            ExpressiveSegmentedColumn {
                ExpressiveSegmentedRow(
                    index = 0,
                    count = 3,
                    onClick = { openUrl("https://github.com/rustdesk/rustdesk") },
                ) {
                    Icon(Icons.Filled.Code, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text("RustDesk Protocol", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("github.com/rustdesk — Rendezvous (hbbs), Relay (hbbr) & E2E session wire format", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                ExpressiveSegmentedRow(
                    index = 1,
                    count = 3,
                    onClick = { openUrl("https://github.com/rafyvitto/ContactsMaterialPlus") },
                ) {
                    Icon(Icons.Filled.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text("ContactsMaterial+ Design Engine", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Material 3 Expressive, Aurora Expressive, Frosted Glass & Liquid Glass", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                ExpressiveSegmentedRow(index = 2, count = 3) {
                    Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text("End-to-End Encryption", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Ed25519 identity signatures, X25519 key exchange, BLAKE2b v1 split keys & XSalsa20-Poly1305", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun UpdateCard(
    versionName: String,
    status: UpdateStatus,
    installStage: InAppInstallStage,
    onCheck: (force: Boolean) -> Unit,
    onStartUpdate: (GitHubRelease) -> Unit,
    onCancelDownload: () -> Unit,
    onRequestInstallPermission: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val glass = LocalGlass.current
    val available = status is UpdateStatus.UpdateAvailable
    val shape = RoundedCornerShape(24.dp)
    val border = glassBorder(glass, emphasized = available)
        ?: BorderStroke(if (available) 1.25.dp else 1.dp, cs.outlineVariant.copy(alpha = 0.55f))

    Surface(
        shape = shape,
        color = if (available) cs.primaryContainer.copy(alpha = 0.36f) else cs.surfaceContainerLow,
        border = border,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .glassSheen(glass),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AnimatedContent(
                    targetState = status::class,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "updateBadge",
                ) { kind ->
                    when (kind) {
                        UpdateStatus.Checking::class -> Box(
                            modifier = Modifier.size(48.dp),
                            contentAlignment = Alignment.Center,
                        ) { ExpressiveLoadingIndicator(size = 44.dp) }
                        UpdateStatus.UpdateAvailable::class -> ExpressiveHeroBadge(
                            icon = Icons.Filled.NewReleases,
                            size = 48.dp,
                            shape = M3ExpressivePolygons.Sunny,
                        )
                        UpdateStatus.UpToDate::class -> ExpressiveHeroBadge(
                            icon = Icons.Filled.CheckCircle,
                            size = 48.dp,
                            shape = M3ExpressivePolygons.Clover4Leaf,
                            containerColor = cs.secondaryContainer,
                            contentColor = cs.onSecondaryContainer,
                        )
                        UpdateStatus.Error::class -> ExpressiveHeroBadge(
                            icon = Icons.Filled.ErrorOutline,
                            size = 48.dp,
                            containerColor = cs.errorContainer,
                            contentColor = cs.onErrorContainer,
                        )
                        else -> ExpressiveHeroBadge(icon = Icons.Filled.SystemUpdate, size = 48.dp)
                    }
                }
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(
                        text = updateTitle(status),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = updateSubtitle(versionName, status),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (status is UpdateStatus.Error) cs.error else cs.onSurfaceVariant,
                    )
                }
            }

            if (status is UpdateStatus.UpdateAvailable) {
                ReleaseNotes(status.release)
            }

            when (status) {
                is UpdateStatus.UpdateAvailable -> {
                    InAppUpdateActionBlock(
                        release = status.release,
                        installStage = installStage,
                        onStartUpdate = { onStartUpdate(status.release) },
                        onCancelDownload = onCancelDownload,
                        onRequestInstallPermission = onRequestInstallPermission,
                        onOpenUrl = onOpenUrl,
                    )
                    val isBusy = installStage is InAppInstallStage.Downloading ||
                        installStage is InAppInstallStage.Installing
                    if (!isBusy) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            ExpressiveButton(
                                onClick = { onOpenUrl(status.release.htmlUrl) },
                                variant = ExpressiveButtonVariant.OUTLINED,
                                size = ExpressiveButtonSize.S,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Release page", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                            }
                            ExpressiveButton(
                                onClick = { onCheck(true) },
                                variant = ExpressiveButtonVariant.TONAL,
                                size = ExpressiveButtonSize.S,
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Recheck", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Recheck", maxLines = 1)
                            }
                        }
                    }
                }
                is UpdateStatus.UpToDate -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        ExpressiveButton(
                            onClick = { onCheck(true) },
                            variant = ExpressiveButtonVariant.TONAL,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Check again", maxLines = 1)
                        }
                        ExpressiveButton(
                            onClick = { onOpenUrl(status.latest.htmlUrl) },
                            variant = ExpressiveButtonVariant.OUTLINED,
                        ) {
                            Text("Release notes", maxLines = 1)
                        }
                    }
                }
                is UpdateStatus.Error -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        ExpressiveButton(
                            onClick = { onCheck(true) },
                            variant = ExpressiveButtonVariant.TONAL,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Try again", maxLines = 1)
                        }
                        ExpressiveButton(
                            onClick = { onOpenUrl(GitHubUpdateMath.RELEASES_URL) },
                            variant = ExpressiveButtonVariant.OUTLINED,
                        ) {
                            Text("Open Releases", maxLines = 1)
                        }
                    }
                }
                UpdateStatus.Checking -> Unit
                UpdateStatus.Idle -> {
                    ExpressiveButton(
                        onClick = { onCheck(true) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Check for updates", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReleaseNotes(release: GitHubRelease) {
    val notes = remember(release.body) { GitHubUpdateMath.plainNotes(release.body) }
    if (notes.isBlank()) return
    var expanded by rememberSaveable { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cs.surfaceContainerHigh.copy(alpha = 0.78f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp).animateContentSize()) {
            Text(
                text = "WHAT'S NEW IN ${release.tagName.uppercase()}",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = cs.primary,
            )
            Spacer(Modifier.size(6.dp))
            Text(
                text = notes,
                style = MaterialTheme.typography.bodySmall,
                maxLines = if (expanded) Int.MAX_VALUE else 6,
                overflow = TextOverflow.Ellipsis,
            )
            if (notes.length > 260) {
                TextButton(onClick = { expanded = !expanded }) {
                    Text(if (expanded) "Show less" else "Show more")
                }
            }
        }
    }
}

private fun updateTitle(status: UpdateStatus): String = when (status) {
    UpdateStatus.Idle -> "App updates"
    UpdateStatus.Checking -> "Checking GitHub Releases…"
    is UpdateStatus.UpToDate -> "You're up to date"
    is UpdateStatus.UpdateAvailable -> "Update available (${status.release.tagName})"
    is UpdateStatus.Error -> "Couldn't check for updates"
}

private fun updateSubtitle(installed: String, status: UpdateStatus): String = when (status) {
    UpdateStatus.Idle -> "Installed: v$installed • Check GitHub for newer APKs"
    UpdateStatus.Checking -> "Installed: v$installed • Contacting rafyvitto/RSMaterialPlus"
    is UpdateStatus.UpToDate -> buildString {
        append("Installed v$installed matches ${status.latest.tagName}")
        GitHubUpdateMath.formatDate(status.latest.publishedAt)?.let { append(" ($it)") }
    }
    is UpdateStatus.UpdateAvailable -> listOfNotNull(
        "Installed v$installed",
        GitHubUpdateMath.formatSize(status.release.apkSize),
        GitHubUpdateMath.formatDate(status.release.publishedAt),
        if (status.release.isPrerelease) "Pre-release" else null,
    ).joinToString(" • ")
    is UpdateStatus.Error -> status.message
}

@Composable
private fun SupportCard(appName: String, onOpenKofi: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val glass = LocalGlass.current
    val shape = RoundedCornerShape(24.dp)
    val border = glassBorder(glass) ?: BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.55f))
    Surface(
        shape = shape,
        color = cs.tertiaryContainer.copy(alpha = 0.32f),
        border = border,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .glassSheen(glass),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ExpressiveHeroBadge(
                    icon = Icons.Filled.Favorite,
                    size = 48.dp,
                    shape = M3ExpressivePolygons.Sunny,
                    containerColor = cs.tertiaryContainer,
                    contentColor = cs.onTertiaryContainer,
                )
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text("Support development", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "$appName is free and open source. If you enjoy it, you can buy me a coffee.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
            ExpressiveButton(onClick = onOpenKofi, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.LocalCafe, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Support me on Ko-fi", maxLines = 1)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
    }
}
