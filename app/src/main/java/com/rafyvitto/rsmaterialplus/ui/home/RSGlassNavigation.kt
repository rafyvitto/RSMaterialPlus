package com.rafyvitto.rsmaterialplus.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.ScreenShare
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rafyvitto.rsmaterialplus.ui.HomeTab
import com.rafyvitto.rsmaterialplus.ui.theme.LocalGlass
import com.rafyvitto.rsmaterialplus.ui.theme.M3ExpressiveMotion
import com.rafyvitto.rsmaterialplus.ui.theme.glassBorder
import com.rafyvitto.rsmaterialplus.ui.theme.glassSurface

internal data class TabSpec(val tab: HomeTab, val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

internal val TABS = listOf(
    TabSpec(HomeTab.SHARE, "Share", Icons.Outlined.ScreenShare, Icons.Filled.ScreenShare),
    TabSpec(HomeTab.CONNECT, "Connect", Icons.Outlined.Devices, Icons.Filled.Devices),
    TabSpec(HomeTab.RECENT, "Recent", Icons.Outlined.History, Icons.Filled.History),
)

object BarShapeMath {
    const val HEADER_HEIGHT_DP = 56f
    const val NAV_HEIGHT_DP = 68f
    const val NAV_INSET_DP = 6f
    const val SQUARED_CORNER_DP = 16f

    fun headerCornerDp(squared: Boolean): Float = if (squared) SQUARED_CORNER_DP else HEADER_HEIGHT_DP / 2f
    fun navCornerDp(squared: Boolean): Float = if (squared) SQUARED_CORNER_DP else NAV_HEIGHT_DP / 2f
    fun navIndicatorCornerDp(squared: Boolean): Float = (navCornerDp(squared) - NAV_INSET_DP).coerceAtLeast(4f)
}

internal fun tabIndex(tab: HomeTab): Int = TABS.indexOfFirst { it.tab == tab }.coerceAtLeast(0)

object HomePagerMotion {
    fun distance(currentPage: Int, currentPageOffsetFraction: Float, page: Int): Float =
        kotlin.math.abs((currentPage - page) + currentPageOffsetFraction).coerceIn(0f, 1f)

    fun alpha(distance: Float): Float = (1f - distance * 2f).coerceIn(0f, 1f)
    fun scale(distance: Float): Float = 1f - 0.06f * distance
}

@Composable
private fun TabIcon(spec: TabSpec, selected: Boolean, activeSessions: Int) {
    val icon = if (selected) spec.selectedIcon else spec.icon
    if (spec.tab == HomeTab.SHARE && activeSessions > 0) {
        BadgedBox(badge = { Badge { Text(activeSessions.toString()) } }) {
            Icon(icon, contentDescription = null)
        }
    } else {
        Icon(icon, contentDescription = null)
    }
}

/**
 * Adaptive navigation container mirroring ContactsMaterialPlus's `GlassNavigation.kt`:
 * - Expressive: Material 3 `NavigationSuiteScaffold` (bar on phones, rail on tablets/foldables)
 * - Aurora / Frosted / Liquid: floating translucent pill bar with spring-sliding indicator
 */
@Composable
fun RSNavigationScaffold(
    selectedTab: HomeTab,
    activeSessions: Int,
    squared: Boolean,
    onSelect: (HomeTab) -> Unit,
    content: @Composable (bottomBarInsetDp: Float) -> Unit,
) {
    val glass = LocalGlass.current
    val haptics = LocalHapticFeedback.current

    if (!glass.floatingChrome) {
        NavigationSuiteScaffold(
            navigationSuiteItems = {
                TABS.forEach { spec ->
                    val selected = spec.tab == selectedTab
                    item(
                        icon = { TabIcon(spec, selected, activeSessions) },
                        label = { Text(spec.label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) },
                        selected = selected,
                        onClick = {
                            if (!selected) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(spec.tab)
                        },
                    )
                }
            },
        ) {
            content(0f)
        }
    } else {
        Box(Modifier.fillMaxSize()) {
            content(BarShapeMath.NAV_HEIGHT_DP + 24f)
            FloatingGlassNavBar(
                selectedTab = selectedTab,
                activeSessions = activeSessions,
                squared = squared,
                onSelect = {
                    if (it != selectedTab) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(it)
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            )
        }
    }
}

@Composable
private fun FloatingGlassNavBar(
    selectedTab: HomeTab,
    activeSessions: Int,
    squared: Boolean,
    onSelect: (HomeTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = LocalGlass.current
    val corner by animateDpAsState(BarShapeMath.navCornerDp(squared).dp, M3ExpressiveMotion.defaultSpatial(), label = "navCorner")
    val indCorner by animateDpAsState(BarShapeMath.navIndicatorCornerDp(squared).dp, M3ExpressiveMotion.defaultSpatial(), label = "indCorner")
    val barShape = RoundedCornerShape(corner)
    val indicatorShape = RoundedCornerShape(indCorner)
    val selectedIdx = tabIndex(selectedTab)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(BarShapeMath.NAV_HEIGHT_DP.dp)
            .glassSurface(barShape, MaterialTheme.colorScheme.surfaceContainer, accent = false, tintAlpha = 0.65f)
            .let { mod ->
                val b = glassBorder(glass, emphasized = true)
                if (b != null) mod.border(b, barShape) else mod
            }
            .padding(BarShapeMath.NAV_INSET_DP.dp),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val slotWidth = maxWidth / TABS.size
            val offsetX by animateDpAsState(
                targetValue = slotWidth * selectedIdx,
                animationSpec = M3ExpressiveMotion.defaultSpatial(),
                label = "navPillOffset",
            )
            Box(
                modifier = Modifier
                    .offset(x = offsetX)
                    .width(slotWidth)
                    .fillMaxHeight()
                    .clip(indicatorShape)
                    .background(glass.tint(MaterialTheme.colorScheme.primaryContainer)),
            )
            Row(Modifier.fillMaxSize()) {
                TABS.forEach { spec ->
                    val selected = spec.tab == selectedTab
                    val interaction = remember { MutableInteractionSource() }
                    val pressed by interaction.collectIsPressedAsState()
                    val scale by animateFloatAsState(
                        if (pressed) 0.94f else 1f,
                        M3ExpressiveMotion.fastSpatial(),
                        label = "tabScale",
                    )
                    val contentColor by animateColorAsState(
                        if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        M3ExpressiveMotion.fastEffects(),
                        label = "tabColor",
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                            }
                            .clip(indicatorShape)
                            .selectable(
                                selected = selected,
                                interactionSource = interaction,
                                indication = null,
                                role = Role.Tab,
                                onClick = { onSelect(spec.tab) },
                            ),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        androidx.compose.runtime.CompositionLocalProvider(
                            androidx.compose.material3.LocalContentColor provides contentColor,
                        ) {
                            TabIcon(spec, selected, activeSessions)
                            Text(
                                spec.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }
    }
}
