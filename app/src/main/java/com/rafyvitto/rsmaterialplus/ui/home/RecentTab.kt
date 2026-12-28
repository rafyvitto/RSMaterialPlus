package com.rafyvitto.rsmaterialplus.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafyvitto.rsmaterialplus.remote.network.RustDeskConfig
import com.rafyvitto.rsmaterialplus.ui.HomeTab
import com.rafyvitto.rsmaterialplus.ui.RSViewModel
import com.rafyvitto.rsmaterialplus.ui.components.EmptyState
import com.rafyvitto.rsmaterialplus.ui.components.SectionHeader
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveSegmentedColumn
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveSegmentedRow
import com.rafyvitto.rsmaterialplus.ui.theme.M3ExpressivePolygons

@Composable
fun RecentTab(
    vm: RSViewModel,
    contentPadding: PaddingValues,
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val peers = settings.recentPeers

    if (peers.isEmpty()) {
        EmptyState(
            icon = Icons.Filled.History,
            title = "No recent devices yet",
            message = "Devices you connect to will appear here so you can reconnect in a single tap.",
            actionLabel = "Connect to a device",
            onAction = { vm.tab = HomeTab.CONNECT },
            modifier = Modifier.padding(contentPadding),
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = 16.dp),
    ) {
        SectionHeader("Recent remote devices")
        ExpressiveSegmentedColumn {
            peers.forEachIndexed { idx, peer ->
                ExpressiveSegmentedRow(
                    index = idx,
                    count = peers.size,
                    onClick = { vm.prepareConnectToRecent(peer) },
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(M3ExpressivePolygons.forKey(peer.id))
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (peer.platform.equals("Android", true)) Icons.Filled.Smartphone else Icons.Filled.Devices,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text(peer.alias, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "${RustDeskConfig.formatIdForDisplay(peer.id)} · ${peer.platform}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { vm.removeRecentPeer(peer.id) }) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = "Remove from history",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
