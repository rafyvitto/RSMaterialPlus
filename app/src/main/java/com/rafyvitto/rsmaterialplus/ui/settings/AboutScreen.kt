package com.rafyvitto.rsmaterialplus.ui.settings

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.rafyvitto.rsmaterialplus.R
import com.rafyvitto.rsmaterialplus.ui.components.PageScaffold
import com.rafyvitto.rsmaterialplus.ui.components.SectionHeader
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveButton
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveHeroBadge
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveSegmentedColumn
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveSegmentedRow
import com.rafyvitto.rsmaterialplus.ui.theme.LocalGlass
import com.rafyvitto.rsmaterialplus.ui.theme.M3ExpressivePolygons
import com.rafyvitto.rsmaterialplus.ui.theme.glassBorder
import com.rafyvitto.rsmaterialplus.ui.theme.glassSheen

private const val KOFI_URL = "https://ko-fi.com/rafyvitto"

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val appName = stringResource(R.string.app_name)
    val glass = LocalGlass.current
    val versionName = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.0"
        }.getOrDefault("1.0.0")
    }

    fun openUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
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
