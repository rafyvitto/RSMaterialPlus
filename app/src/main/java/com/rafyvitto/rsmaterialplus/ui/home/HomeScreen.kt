package com.rafyvitto.rsmaterialplus.ui.home

import android.app.Activity
import android.content.Context
import android.media.projection.MediaProjectionManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafyvitto.rsmaterialplus.R
import com.rafyvitto.rsmaterialplus.ui.HomeTab
import com.rafyvitto.rsmaterialplus.ui.RSViewModel
import com.rafyvitto.rsmaterialplus.ui.Route
import com.rafyvitto.rsmaterialplus.ui.components.ConfirmDialog
import com.rafyvitto.rsmaterialplus.ui.theme.LocalGlass
import com.rafyvitto.rsmaterialplus.ui.theme.M3ExpressiveMotion
import com.rafyvitto.rsmaterialplus.ui.theme.M3ExpressivePolygons
import com.rafyvitto.rsmaterialplus.ui.theme.glassSurface
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(vm: RSViewModel) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val hostState by vm.hostState.collectAsStateWithLifecycle()
    val glass = LocalGlass.current
    val hazeFallback = rememberHazeState()
    val scope = rememberCoroutineScope()

    val projectionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            vm.startHostSharing(result.resultCode, data)
        } else {
            vm.showMessage("Screen capture permission was cancelled")
        }
    }

    val requestScreenCapture = {
        val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projectionLauncher.launch(mpm.createScreenCaptureIntent())
    }

    val pagerState = rememberPagerState(initialPage = tabIndex(vm.tab)) { TABS.size }

    LaunchedEffect(vm.tab) {
        val target = tabIndex(vm.tab)
        if (pagerState.currentPage != target && !pagerState.isScrollInProgress) {
            pagerState.animateScrollToPage(target)
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            vm.tab = TABS[page].tab
        }
    }

    RSNavigationScaffold(
        selectedTab = vm.tab,
        activeSessions = hostState.activeSessions.size,
        squared = settings.squareBars,
        onSelect = { tab ->
            vm.tab = tab
            scope.launch { pagerState.animateScrollToPage(tabIndex(tab)) }
        },
    ) { bottomBarInsetDp ->
        Scaffold(
            containerColor = if (glass.active || glass.isAurora) Color.Transparent else MaterialTheme.colorScheme.surface,
            topBar = {
                HomeTopBar(
                    isSharing = hostState.isSharing,
                    activeCount = hostState.activeSessions.size,
                    squared = settings.squareBars,
                    onOpenSettings = { vm.navigate(Route.Settings) },
                )
            },
        ) { innerPadding ->
            val contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding(),
                bottom = innerPadding.calculateBottomPadding() + bottomBarInsetDp.dp,
            )
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(glass.hazeState ?: hazeFallback),
            ) { page ->
                val dist = HomePagerMotion.distance(
                    pagerState.currentPage,
                    pagerState.currentPageOffsetFraction,
                    page,
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = HomePagerMotion.alpha(dist)
                            val s = HomePagerMotion.scale(dist)
                            scaleX = s
                            scaleY = s
                        },
                ) {
                    when (TABS[page].tab) {
                        HomeTab.SHARE -> ShareTab(
                            vm = vm,
                            contentPadding = contentPadding,
                            onRequestScreenCapture = requestScreenCapture,
                        )
                        HomeTab.CONNECT -> ConnectTab(
                            vm = vm,
                            contentPadding = contentPadding,
                        )
                        HomeTab.RECENT -> RecentTab(
                            vm = vm,
                            contentPadding = contentPadding,
                        )
                    }
                }
            }
        }
    }

    hostState.pendingApproval?.let { pending ->
        ConfirmDialog(
            title = "Allow remote control?",
            message = "${pending.remotePeerName} (ID: ${pending.remotePeerId}) entered the right password and wants to view and control this device.",
            confirmLabel = "Allow",
            dismissLabel = "Decline",
            onConfirm = { vm.resolveIncomingApproval(true) },
            onDismiss = { vm.resolveIncomingApproval(false) },
        )
    }
}

@Composable
private fun HomeTopBar(
    isSharing: Boolean,
    activeCount: Int,
    squared: Boolean,
    onOpenSettings: () -> Unit,
) {
    val corner by animateDpAsState(
        BarShapeMath.headerCornerDp(squared).dp,
        M3ExpressiveMotion.defaultSpatial(),
        label = "topBarCorner",
    )
    val shape = RoundedCornerShape(corner)
    val appName = stringResource(R.string.app_name)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Surface(
            shape = shape,
            color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .fillMaxWidth()
                .height(BarShapeMath.HEADER_HEIGHT_DP.dp)
                .glassSurface(shape, MaterialTheme.colorScheme.surfaceContainerHigh, accent = false, tintAlpha = 0.55f),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 12.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(M3ExpressivePolygons.Cookie9Sided)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.SupportAgent,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(appName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (isSharing) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                            Text(
                                if (activeCount > 0) "$activeCount remote agent connected"
                                else "Screen sharing active",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Filled.Settings, contentDescription = "Settings")
                }
            }
        }
    }
}
