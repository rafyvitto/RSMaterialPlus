package com.rafyvitto.rsmaterialplus.ui.welcome

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rafyvitto.rsmaterialplus.BuildConfig
import com.rafyvitto.rsmaterialplus.ui.settings.rememberReducedMotion
import com.rafyvitto.rsmaterialplus.ui.theme.AuroraPalette
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveHeroBadge
import com.rafyvitto.rsmaterialplus.ui.theme.LocalGlass
import com.rafyvitto.rsmaterialplus.ui.theme.M3ExpressivePolygons
import com.rafyvitto.rsmaterialplus.ui.theme.glassBorder
import com.rafyvitto.rsmaterialplus.ui.theme.glassSheen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal enum class WelcomeShowcaseFeatureId {
    SHARE_ID,
    REMOTE_CONTROL,
    HEVC_DIRECT_LAN,
    E2E_SECURITY,
    DESIGN_SYSTEMS,
}

@Immutable
internal data class WelcomeShowcaseFeature(
    val id: WelcomeShowcaseFeatureId,
    val chipLabel: String,
    val eyebrow: String,
    val title: String,
    val description: String,
    val badgeIcon: ImageVector,
    val badgeShape: Shape,
    val highlights: List<String>,
)

internal object WelcomeFeatureShowcaseCatalog {
    fun buildFeatures(): List<WelcomeShowcaseFeature> = listOf(
        WelcomeShowcaseFeature(
            id = WelcomeShowcaseFeatureId.SHARE_ID,
            chipLabel = "Share & ID",
            eyebrow = "INSTANT HOST SHARING",
            title = "9-Digit ID & One-Tap Invite",
            description = "Share your persistent RustDesk ID and rotating one-time password in one tap, with per-session MediaProjection consent and an ongoing Stop notification.",
            badgeIcon = Icons.Filled.ScreenShare,
            badgeShape = M3ExpressivePolygons.Cookie9Sided,
            highlights = listOf("9-Digit RustDesk ID", "Rotating Password", "Allow / Decline Guard"),
        ),
        WelcomeShowcaseFeature(
            id = WelcomeShowcaseFeatureId.REMOTE_CONTROL,
            chipLabel = "Control",
            eyebrow = "FULL DEVICE CONTROL",
            title = "Live Touch, Gestures & Dock",
            description = "Tap, drag, scroll, type, and navigate another Android device in real time with a collapsible floating control dock for Back, Home, Recents, Keyboard & Volume.",
            badgeIcon = Icons.Filled.TouchApp,
            badgeShape = M3ExpressivePolygons.Sunny,
            highlights = listOf("60 Hz Touch Forwarding", "Remote Keyboard", "Floating Control Dock"),
        ),
        WelcomeShowcaseFeature(
            id = WelcomeShowcaseFeatureId.HEVC_DIRECT_LAN,
            chipLabel = "HEVC & LAN",
            eyebrow = "LOW-LATENCY VIDEO ENGINE",
            title = "Hardware H.265 & Direct LAN",
            description = "Hardware HEVC encoding with adaptive bitrate and Direct LAN fast mode (port 21118) delivers crisp UI text and sub-20 ms responsiveness.",
            badgeIcon = Icons.Filled.HighQuality,
            badgeShape = M3ExpressivePolygons.Clover4Leaf,
            highlights = listOf("Hardware H.265 / H.264", "Direct LAN :21118", "1 Hz Telemetry HUD"),
        ),
        WelcomeShowcaseFeature(
            id = WelcomeShowcaseFeatureId.E2E_SECURITY,
            chipLabel = "Security",
            eyebrow = "END-TO-END ENCRYPTED",
            title = "NaCl Crypto & Version Check",
            description = "Every frame and touch event is authenticated with Ed25519, X25519, BLAKE2b v1 split keys, and XSalsa20-Poly1305, plus bidirectional app version verification.",
            badgeIcon = Icons.Filled.Lock,
            badgeShape = M3ExpressivePolygons.Cookie12Sided,
            highlights = listOf("XSalsa20-Poly1305", "Self-Hosted Ready", "Peer Version Match"),
        ),
        WelcomeShowcaseFeature(
            id = WelcomeShowcaseFeatureId.DESIGN_SYSTEMS,
            chipLabel = "Themes",
            eyebrow = "FOUR DESIGN SYSTEMS",
            title = "Aurora, Liquid Glass & Frost",
            description = "Switch effortlessly between Aurora Expressive orchid-to-cyan rims, AGSL refractive Liquid Glass, Haze 2 Material 3 Frosted, and M3 Expressive.",
            badgeIcon = Icons.Filled.BlurOn,
            badgeShape = M3ExpressivePolygons.SoftBurst,
            highlights = listOf("Aurora Expressive", "AGSL Refraction", "Haze 2 Frosted"),
        ),
    )
}

/**
 * Interactive Foldate-inspired studio showcase card (ported from LauncherMaterialPlus commit
 * 7b34516). Renders crisp mini-device animations on an obsidian studio stage, supports swipe &
 * pill jumps, and respects reduced-motion preferences.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WelcomeFeatureShowcaseCard(
    modifier: Modifier = Modifier,
    isLargeScreen: Boolean = false,
) {
    val features = remember { WelcomeFeatureShowcaseCatalog.buildFeatures() }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { features.size })
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()
    var autoPlay by remember(reducedMotion) { mutableStateOf(!reducedMotion) }

    val masterPhase = if (reducedMotion) {
        0.32f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "WelcomeStudioClock")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "WelcomeStudioPhase",
        ).value
    }

    val spatialSlowSpec = if (reducedMotion) snap<Float>() else MaterialTheme.motionScheme.slowSpatialSpec()
    val spatialDefaultSpec = if (reducedMotion) snap<Float>() else MaterialTheme.motionScheme.defaultSpatialSpec()
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val contentFadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    LaunchedEffect(reducedMotion, autoPlay, pagerState.currentPage, pagerState.isScrollInProgress, features.size) {
        if (reducedMotion || !autoPlay || pagerState.isScrollInProgress) return@LaunchedEffect
        delay(5600L)
        if (!pagerState.isScrollInProgress && autoPlay) {
            val next = (pagerState.currentPage + 1) % features.size
            pagerState.animateScrollToPage(next, animationSpec = spatialSlowSpec)
        }
    }

    val cs = MaterialTheme.colorScheme
    val glass = LocalGlass.current
    val activeFeature = features[pagerState.currentPage]
    val cardShape = RoundedCornerShape(26.dp)

    Surface(
        shape = cardShape,
        color = cs.surfaceContainerLow,
        border = glassBorder(glass) ?: BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.42f)),
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .glassSheen(glass),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top bar: Foldate-style crisp pill tabs + pause/play toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    features.forEachIndexed { idx, feature ->
                        val isSelected = pagerState.currentPage == idx
                        val pillBg by animateColorAsState(
                            targetValue = if (isSelected) cs.primary else cs.surfaceContainerHigh,
                            animationSpec = effectsSpec,
                            label = "StudioPillBg_$idx",
                        )
                        val pillFg by animateColorAsState(
                            targetValue = if (isSelected) cs.onPrimary else cs.onSurfaceVariant,
                            animationSpec = effectsSpec,
                            label = "StudioPillFg_$idx",
                        )
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .semantics { selected = isSelected }
                                .clickable(
                                    role = Role.Tab,
                                    onClick = {
                                        autoPlay = false
                                        scope.launch {
                                            pagerState.animateScrollToPage(
                                                idx,
                                                animationSpec = spatialDefaultSpec,
                                            )
                                        }
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = pillBg,
                                contentColor = pillFg,
                            ) {
                                Text(
                                    text = feature.chipLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }
                }

                IconButton(
                    onClick = { if (!reducedMotion) autoPlay = !autoPlay },
                    enabled = !reducedMotion,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(cs.surfaceContainerHigh),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (autoPlay && !reducedMotion) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (autoPlay && !reducedMotion) "Pause showcase" else "Play showcase",
                            tint = if (!reducedMotion) cs.primary else cs.onSurfaceVariant.copy(alpha = 0.38f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Studio-Grade Animated Render Stage (Foldate-inspired dark obsidian canvas)
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isLargeScreen) 272.dp else 240.dp)
                    .semantics {
                        customActions = listOf(
                            CustomAccessibilityAction("Previous feature") {
                                autoPlay = false
                                val prev = (pagerState.currentPage - 1 + features.size) % features.size
                                scope.launch { pagerState.animateScrollToPage(prev, animationSpec = spatialDefaultSpec) }
                                true
                            },
                            CustomAccessibilityAction("Next feature") {
                                autoPlay = false
                                val next = (pagerState.currentPage + 1) % features.size
                                scope.launch { pagerState.animateScrollToPage(next, animationSpec = spatialDefaultSpec) }
                                true
                            },
                        )
                    },
                pageSpacing = 12.dp,
            ) { page ->
                val feature = features[page]
                StudioStageFrame(accentPrimary = cs.primary, accentTertiary = cs.tertiary) {
                    ShowcaseVisualStage(
                        featureId = feature.id,
                        masterPhase = masterPhase,
                    )
                }
            }

            // Feature Caption + Highlight Pills
            AnimatedContent(
                targetState = activeFeature,
                transitionSpec = { fadeIn(contentFadeSpec) togetherWith fadeOut(contentFadeSpec) },
                label = "WelcomeStudioCaption",
            ) { feature ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ExpressiveHeroBadge(
                            icon = feature.badgeIcon,
                            size = 44.dp,
                            iconSize = 21.dp,
                            shape = feature.badgeShape,
                            containerColor = cs.primary.copy(alpha = 0.16f),
                            contentColor = cs.primary,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = feature.eyebrow,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = cs.primary,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                            )
                            Text(
                                text = feature.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = cs.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Text(
                        text = feature.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        lineHeight = 19.sp,
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        feature.highlights.forEach { tag ->
                            Surface(
                                shape = CircleShape,
                                color = cs.surfaceContainerHigh,
                            ) {
                                Text(
                                    text = tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cs.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Bottom animated pill pager indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                features.forEachIndexed { idx, _ ->
                    val isCurrent = pagerState.currentPage == idx
                    val dotWidth by animateDpAsState(
                        targetValue = if (isCurrent) 24.dp else 7.dp,
                        animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
                        label = "StudioDot_$idx",
                    )
                    val dotColor by animateColorAsState(
                        targetValue = if (isCurrent) cs.primary else cs.outlineVariant,
                        animationSpec = effectsSpec,
                        label = "StudioDotColor_$idx",
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .height(7.dp)
                            .width(dotWidth)
                            .clip(CircleShape)
                            .background(dotColor)
                            .clickable {
                                autoPlay = false
                                scope.launch {
                                    pagerState.animateScrollToPage(idx, animationSpec = spatialDefaultSpec)
                                }
                            },
                    )
                }
            }
        }
    }
}

/**
 * Quiet dark-obsidian studio container modeled on Foldate's showcase cards, softly bloomed with the
 * active theme's primary/tertiary accents so every mini-device render pops with crisp contrast.
 */
@Composable
private fun StudioStageFrame(
    accentPrimary: Color,
    accentTertiary: Color,
    content: @Composable BoxScope.() -> Unit,
) {
    val stageShape = RoundedCornerShape(22.dp)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(stageShape)
            .background(Color(0xFF0A0B14))
            .background(
                Brush.radialGradient(
                    colors = listOf(accentPrimary.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(120f, 80f),
                    radius = 420f,
                ),
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(accentTertiary.copy(alpha = 0.18f), Color.Transparent),
                    center = Offset(640f, 440f),
                    radius = 440f,
                ),
            )
            .border(1.dp, Color.White.copy(alpha = 0.10f), stageShape),
        content = content,
    )
}

@Composable
private fun ShowcaseVisualStage(
    featureId: WelcomeShowcaseFeatureId,
    masterPhase: Float,
) {
    val fastPhase = (masterPhase * 3f) % 1f
    when (featureId) {
        WelcomeShowcaseFeatureId.SHARE_ID -> ShareIdStudioRender(fastPhase)
        WelcomeShowcaseFeatureId.REMOTE_CONTROL -> RemoteControlStudioRender(fastPhase)
        WelcomeShowcaseFeatureId.HEVC_DIRECT_LAN -> HevcLanStudioRender(fastPhase)
        WelcomeShowcaseFeatureId.E2E_SECURITY -> SecurityStudioRender(fastPhase)
        WelcomeShowcaseFeatureId.DESIGN_SYSTEMS -> DesignSystemsStudioRender(masterPhase)
    }
}

private fun pingPong(phase: Float): Float = (0.5f - 0.5f * cos(phase * 2f * PI.toFloat()))

// ---- Studio Canvas primitives ------------------------------------------------------------------

private fun DrawScope.drawStudioPhoneFrame(
    rect: Rect,
    rimBrush: Brush? = null,
    highlightAccent: Color = AuroraPalette.Orchid,
    secondaryAccent: Color = AuroraPalette.Cyan,
    drawBody: DrawScope.(Rect) -> Unit,
) {
    val radius = (rect.width * 0.14f).coerceIn(14f, 28f)
    val screenPath = Path().apply {
        addRoundRect(RoundRect(rect, CornerRadius(radius, radius)))
    }
    // Metallic outer bezel highlight
    drawRoundRect(
        brush = rimBrush ?: Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.08f), secondaryAccent.copy(alpha = 0.28f)),
            start = rect.topLeft,
            end = rect.bottomRight,
        ),
        topLeft = Offset(rect.left - 2.2f, rect.top - 2.2f),
        size = Size(rect.width + 4.4f, rect.height + 4.4f),
        cornerRadius = CornerRadius(radius + 2.2f, radius + 2.2f),
    )

    clipPath(screenPath) {
        drawRect(
            brush = Brush.linearGradient(
                listOf(Color(0xFF1F163B), Color(0xFF121024), Color(0xFF0D2138)),
                start = rect.topLeft,
                end = rect.bottomRight,
            ),
            topLeft = rect.topLeft,
            size = rect.size,
        )
        drawCircle(
            brush = Brush.radialGradient(
                listOf(highlightAccent.copy(alpha = 0.28f), Color.Transparent),
                center = Offset(rect.left + rect.width * 0.80f, rect.top + rect.height * 0.22f),
                radius = rect.width * 0.65f,
            ),
            radius = rect.width * 0.65f,
            center = Offset(rect.left + rect.width * 0.80f, rect.top + rect.height * 0.22f),
        )
        // Top status pill
        val notchW = rect.width * 0.24f
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.55f),
            topLeft = Offset(rect.center.x - notchW * 0.5f, rect.top + rect.height * 0.035f),
            size = Size(notchW, rect.height * 0.032f),
            cornerRadius = CornerRadius(6f, 6f),
        )
        drawBody(rect)
    }
}

private fun DrawScope.drawGlassCard(
    rect: Rect,
    fill: Color = Color(0xFF231A3E).copy(alpha = 0.86f),
    rimBrush: Brush? = null,
    radius: Float = rect.height * 0.26f,
) {
    drawRoundRect(
        color = fill,
        topLeft = rect.topLeft,
        size = rect.size,
        cornerRadius = CornerRadius(radius, radius),
    )
    if (rimBrush != null) {
        drawRoundRect(
            brush = rimBrush,
            topLeft = rect.topLeft,
            size = rect.size,
            cornerRadius = CornerRadius(radius, radius),
            style = Stroke(width = 1.8f),
        )
    } else {
        drawRoundRect(
            color = Color.White.copy(alpha = 0.16f),
            topLeft = rect.topLeft,
            size = rect.size,
            cornerRadius = CornerRadius(radius, radius),
            style = Stroke(width = 1.1f),
        )
    }
}

// ---- Render 1: Share & 9-Digit ID --------------------------------------------------------------

@Composable
private fun ShareIdStudioRender(phase: Float) {
    val pulse = pingPong(phase)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StudioHudPill(text = "ID 482 917 304", accent = AuroraPalette.Orchid, active = true)
            StudioHudPill(text = "PASS • 7K9M2X", accent = AuroraPalette.Cyan, active = pulse > 0.45f)
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 8.dp),
        ) {
            val w = size.width
            val h = size.height
            val devH = h * 0.94f
            val devW = (devH * 0.62f).coerceAtMost(w * 0.46f)
            val rect = Rect((w - devW) * 0.5f, (h - devH) * 0.5f, (w + devW) * 0.5f, (h + devH) * 0.5f)

            // Pulsing broadcast signal rings around the sharing phone
            for (ring in 0..2) {
                val t = (phase + ring * 0.33f) % 1f
                val alpha = (1f - t) * 0.36f
                val expand = devW * (0.14f + t * 0.48f)
                drawRoundRect(
                    color = AuroraPalette.Cyan.copy(alpha = alpha),
                    topLeft = Offset(rect.left - expand, rect.top - expand * 0.35f),
                    size = Size(rect.width + expand * 2f, rect.height + expand * 0.7f),
                    cornerRadius = CornerRadius(26f + expand * 0.3f, 26f + expand * 0.3f),
                    style = Stroke(width = 2f),
                )
            }

            drawStudioPhoneFrame(
                rect = rect,
                rimBrush = Brush.linearGradient(listOf(AuroraPalette.Orchid, AuroraPalette.Iris, AuroraPalette.Cyan)),
            ) { inner ->
                val padX = inner.width * 0.10f
                val contentW = inner.width - padX * 2f

                // LIVE sharing badge
                val liveW = contentW * 0.52f
                drawRoundRect(
                    color = Color(0xFF4ADE80).copy(alpha = 0.22f + pulse * 0.14f),
                    topLeft = Offset(inner.center.x - liveW * 0.5f, inner.top + inner.height * 0.12f),
                    size = Size(liveW, inner.height * 0.085f),
                    cornerRadius = CornerRadius(20f, 20f),
                )
                drawCircle(
                    color = Color(0xFF4ADE80),
                    radius = inner.height * 0.018f,
                    center = Offset(inner.center.x - liveW * 0.26f, inner.top + inner.height * 0.162f),
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.88f),
                    topLeft = Offset(inner.center.x - liveW * 0.12f, inner.top + inner.height * 0.150f),
                    size = Size(liveW * 0.48f, inner.height * 0.025f),
                    cornerRadius = CornerRadius(4f, 4f),
                )

                // Hero 9-digit ID card
                val idCard = Rect(
                    inner.left + padX,
                    inner.top + inner.height * 0.25f,
                    inner.right - padX,
                    inner.top + inner.height * 0.54f,
                )
                drawGlassCard(
                    rect = idCard,
                    rimBrush = Brush.linearGradient(listOf(AuroraPalette.Orchid, AuroraPalette.Cyan)),
                )
                // 3-group digit bars representing 482 917 304
                val segW = (idCard.width - idCard.width * 0.26f) / 3f
                for (i in 0..2) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.92f),
                        topLeft = Offset(idCard.left + idCard.width * 0.09f + i * (segW + idCard.width * 0.04f), idCard.top + idCard.height * 0.30f),
                        size = Size(segW, idCard.height * 0.18f),
                        cornerRadius = CornerRadius(5f, 5f),
                    )
                }
                // Password pill inside card
                drawRoundRect(
                    color = AuroraPalette.Cyan.copy(alpha = 0.28f),
                    topLeft = Offset(idCard.left + idCard.width * 0.16f, idCard.top + idCard.height * 0.62f),
                    size = Size(idCard.width * 0.68f, idCard.height * 0.20f),
                    cornerRadius = CornerRadius(12f, 12f),
                )

                // Primary Start Sharing / Active button
                val btnRect = Rect(
                    inner.left + padX,
                    inner.top + inner.height * 0.62f,
                    inner.right - padX,
                    inner.top + inner.height * 0.77f,
                )
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(AuroraPalette.Orchid, AuroraPalette.Cyan)),
                    topLeft = btnRect.topLeft,
                    size = btnRect.size,
                    cornerRadius = CornerRadius(btnRect.height * 0.5f, btnRect.height * 0.5f),
                )
                drawRoundRect(
                    color = Color(0xFF140F24).copy(alpha = 0.75f),
                    topLeft = Offset(btnRect.center.x - btnRect.width * 0.24f, btnRect.center.y - btnRect.height * 0.13f),
                    size = Size(btnRect.width * 0.48f, btnRect.height * 0.26f),
                    cornerRadius = CornerRadius(5f, 5f),
                )

                // Bottom nav pill
                val navRect = Rect(
                    inner.left + padX * 1.1f,
                    inner.bottom - inner.height * 0.14f,
                    inner.right - padX * 1.1f,
                    inner.bottom - inner.height * 0.045f,
                )
                drawGlassCard(navRect, radius = navRect.height * 0.5f)
            }
        }
    }
}

// ---- Render 2: Dual-Device Full Remote Control -------------------------------------------------

@Composable
private fun RemoteControlStudioRender(phase: Float) {
    val touchX = 0.28f + 0.46f * pingPong(phase)
    val touchY = 0.34f + 0.24f * sin(phase * 2f * PI.toFloat()).coerceIn(-1f, 1f) * 0.5f + 0.12f
    val ripple = (phase * 2f) % 1f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StudioHudPill(text = "Controller", accent = AuroraPalette.Orchid, active = true)
            StudioHudPill(text = "60 Hz Touch → Host", accent = AuroraPalette.Cyan, active = true)
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 8.dp),
        ) {
            val w = size.width
            val h = size.height
            val devH = h * 0.92f
            val devW = (devH * 0.58f).coerceAtMost(w * 0.34f)
            val gap = (w - devW * 2f).coerceIn(28f, w * 0.26f)
            val leftStart = (w - (devW * 2f + gap)) * 0.5f
            val leftRect = Rect(leftStart, (h - devH) * 0.5f, leftStart + devW, (h + devH) * 0.5f)
            val rightRect = Rect(leftRect.right + gap, leftRect.top, leftRect.right + gap + devW, leftRect.bottom)

            // Animated dashed input stream beam between devices
            drawLine(
                brush = Brush.horizontalGradient(listOf(AuroraPalette.Orchid, AuroraPalette.Cyan)),
                start = Offset(leftRect.right + 4f, h * 0.46f),
                end = Offset(rightRect.left - 4f, h * 0.46f),
                strokeWidth = 3f,
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), -phase * 72f),
            )
            // Moving gesture packet dot
            val dotX = leftRect.right + 6f + (gap - 12f) * ((phase * 2f) % 1f)
            drawCircle(
                color = AuroraPalette.Cyan,
                radius = 5.5f,
                center = Offset(dotX, h * 0.46f),
            )

            // Draw both screens with synchronized touch ripple
            listOf(leftRect to true, rightRect to false).forEach { (rect, isController) ->
                drawStudioPhoneFrame(
                    rect = rect,
                    highlightAccent = if (isController) AuroraPalette.Orchid else AuroraPalette.Cyan,
                    secondaryAccent = if (isController) AuroraPalette.Cyan else AuroraPalette.Orchid,
                ) { inner ->
                    val pad = inner.width * 0.11f
                    // App grid inside mirrored screen
                    val tileW = (inner.width - pad * 2f - 10f) / 3f
                    val palette = listOf(Color(0xFF7B61FF), Color(0xFF2CCCE4), Color(0xFFFF72D2), Color(0xFF4ADE80), Color(0xFFFBBF24), Color(0xFF60A5FA))
                    for (r in 0..1) {
                        for (c in 0..2) {
                            drawRoundRect(
                                color = palette[(r * 3 + c) % palette.size].copy(alpha = 0.78f),
                                topLeft = Offset(inner.left + pad + c * (tileW + 5f), inner.top + inner.height * 0.18f + r * (tileW + 8f)),
                                size = Size(tileW, tileW),
                                cornerRadius = CornerRadius(tileW * 0.28f, tileW * 0.28f),
                            )
                        }
                    }

                    // Synchronized touch indicator & expanding ripple
                    val pt = Offset(inner.left + inner.width * touchX, inner.top + inner.height * touchY)
                    drawCircle(
                        color = AuroraPalette.Cyan.copy(alpha = (1f - ripple) * 0.65f),
                        radius = 6f + ripple * (inner.width * 0.18f),
                        center = pt,
                        style = Stroke(width = 2.2f),
                    )
                    drawCircle(
                        color = if (isController) AuroraPalette.Orchid else Color(0xFF4ADE80),
                        radius = 5.5f,
                        center = pt,
                    )

                    // Floating remote-control dock on Controller
                    if (isController) {
                        val dockRect = Rect(
                            inner.left + pad * 0.8f,
                            inner.bottom - inner.height * 0.17f,
                            inner.right - pad * 0.8f,
                            inner.bottom - inner.height * 0.05f,
                        )
                        drawGlassCard(
                            dockRect,
                            rimBrush = Brush.horizontalGradient(listOf(AuroraPalette.Orchid, AuroraPalette.Cyan)),
                            radius = dockRect.height * 0.5f,
                        )
                        for (i in 0..3) {
                            val cx = dockRect.left + dockRect.width * (0.16f + i * 0.225f)
                            drawCircle(
                                color = if (i == ((phase * 4f).toInt() % 4)) AuroraPalette.Cyan else Color.White.copy(alpha = 0.55f),
                                radius = dockRect.height * 0.22f,
                                center = Offset(cx, dockRect.center.y),
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---- Render 3: Low-Latency HEVC & Direct LAN ---------------------------------------------------

@Composable
private fun HevcLanStudioRender(phase: Float) {
    val rtt = (12 + (pingPong(phase) * 5f).toInt())
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StudioHudPill(text = "H.265", accent = AuroraPalette.Orchid, active = true)
            StudioHudPill(text = "60 FPS", accent = Color(0xFF4ADE80), active = true)
            StudioHudPill(text = "$rtt ms · LAN :21118", accent = AuroraPalette.Cyan, active = true)
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 8.dp),
        ) {
            val w = size.width
            val h = size.height
            val devH = h * 0.92f
            val devW = (devH * 1.56f).coerceAtMost(w * 0.88f)
            val rect = Rect((w - devW) * 0.5f, (h - devH) * 0.5f, (w + devW) * 0.5f, (h + devH) * 0.5f)

            drawStudioPhoneFrame(
                rect = rect,
                rimBrush = Brush.linearGradient(listOf(AuroraPalette.Cyan, AuroraPalette.Iris, AuroraPalette.Orchid)),
            ) { inner ->
                val padX = inner.width * 0.07f
                // Live adaptive bitrate waveform
                val waveTop = inner.top + inner.height * 0.24f
                val waveBottom = inner.top + inner.height * 0.68f
                val waveH = waveBottom - waveTop
                val wavePath = Path()
                val steps = 36
                for (i in 0..steps) {
                    val frac = i / steps.toFloat()
                    val x = inner.left + padX + (inner.width - padX * 2f) * frac
                    val y = waveTop + waveH * (
                        0.50f +
                            0.24f * sin((frac * 3.5f + phase * 2f) * 2f * PI.toFloat()) +
                            0.12f * cos((frac * 7f - phase * 3f) * 2f * PI.toFloat())
                        )
                    if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
                }
                drawPath(
                    path = wavePath,
                    brush = Brush.horizontalGradient(listOf(AuroraPalette.Orchid, AuroraPalette.Iris, AuroraPalette.Cyan)),
                    style = Stroke(width = 4f, cap = StrokeCap.Round),
                )

                // Keyframe IDR pulse bar sweeping across
                val idrX = inner.left + padX + (inner.width - padX * 2f) * phase
                drawLine(
                    color = Color(0xFF4ADE80).copy(alpha = 0.72f),
                    start = Offset(idrX, waveTop),
                    end = Offset(idrX, waveBottom),
                    strokeWidth = 2f,
                )
                drawCircle(
                    color = Color(0xFF4ADE80),
                    radius = 5.5f,
                    center = Offset(idrX, waveTop + waveH * 0.5f),
                )

                // Bottom Direct LAN speed bar
                val barRect = Rect(
                    inner.left + padX,
                    inner.bottom - inner.height * 0.21f,
                    inner.right - padX,
                    inner.bottom - inner.height * 0.08f,
                )
                drawGlassCard(barRect, radius = barRect.height * 0.5f)
                val fillW = barRect.width * (0.72f + 0.16f * pingPong(phase))
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(AuroraPalette.Orchid, AuroraPalette.Cyan)),
                    topLeft = Offset(barRect.left + 4f, barRect.top + 4f),
                    size = Size((fillW - 8f).coerceAtLeast(12f), barRect.height - 8f),
                    cornerRadius = CornerRadius(barRect.height * 0.5f, barRect.height * 0.5f),
                )
            }
        }
    }
}

// ---- Render 4: End-to-End NaCl Encryption & Peer Version Match ---------------------------------

@Composable
private fun SecurityStudioRender(phase: Float) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StudioHudPill(text = "XSalsa20-Poly1305", accent = AuroraPalette.Orchid, active = true)
            StudioHudPill(text = "v${BuildConfig.VERSION_NAME} ✓", accent = Color(0xFF4ADE80), active = true)
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 6.dp),
        ) {
            val w = size.width
            val h = size.height
            val center = Offset(w * 0.5f, h * 0.52f)
            val radius = (minOf(w, h) * 0.34f).coerceAtLeast(28f)

            // Orbiting key-exchange arc rings
            drawArc(
                brush = Brush.sweepGradient(listOf(AuroraPalette.Orchid, AuroraPalette.Cyan, Color.Transparent, AuroraPalette.Orchid)),
                startAngle = phase * 360f,
                sweepAngle = 250f,
                useCenter = false,
                topLeft = Offset(center.x - radius * 1.24f, center.y - radius * 1.24f),
                size = Size(radius * 2.48f, radius * 2.48f),
                style = Stroke(width = 3.5f, cap = StrokeCap.Round),
            )
            drawArc(
                color = AuroraPalette.Cyan.copy(alpha = 0.45f),
                startAngle = -phase * 360f,
                sweepAngle = 160f,
                useCenter = false,
                topLeft = Offset(center.x - radius * 0.96f, center.y - radius * 0.96f),
                size = Size(radius * 1.92f, radius * 1.92f),
                style = Stroke(width = 2.2f, cap = StrokeCap.Round),
            )

            // Central glass shield medallion
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFF2D2152), Color(0xFF17122B)),
                    center = center,
                    radius = radius * 0.78f,
                ),
                radius = radius * 0.78f,
                center = center,
            )
            drawCircle(
                brush = Brush.linearGradient(listOf(AuroraPalette.Orchid, AuroraPalette.Cyan)),
                radius = radius * 0.78f,
                center = center,
                style = Stroke(width = 2f),
            )

            // Crisp geometric padlock inside medallion
            val lockW = radius * 0.56f
            val lockH = radius * 0.44f
            drawArc(
                color = Color.White,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(center.x - lockW * 0.34f, center.y - lockH * 0.95f),
                size = Size(lockW * 0.68f, lockH * 0.85f),
                style = Stroke(width = 4f, cap = StrokeCap.Round),
            )
            drawRoundRect(
                brush = Brush.linearGradient(listOf(AuroraPalette.Orchid, AuroraPalette.Cyan)),
                topLeft = Offset(center.x - lockW * 0.5f, center.y - lockH * 0.2f),
                size = Size(lockW, lockH),
                cornerRadius = CornerRadius(7f, 7f),
            )
            drawCircle(
                color = Color(0xFF140F24),
                radius = lockW * 0.11f,
                center = Offset(center.x, center.y + lockH * 0.26f),
            )

            // Left & right peer device nodes with encrypted pulse dots
            val nodeOffset = (w * 0.33f).coerceAtLeast(radius * 1.65f)
            listOf(center.x - nodeOffset, center.x + nodeOffset).forEachIndexed { idx, nx ->
                val nodeRect = Rect(nx - 22f, center.y - 32f, nx + 22f, center.y + 32f)
                drawGlassCard(
                    nodeRect,
                    rimBrush = Brush.linearGradient(
                        if (idx == 0) listOf(AuroraPalette.Orchid, AuroraPalette.Iris)
                        else listOf(AuroraPalette.Cyan, Color(0xFF4ADE80)),
                    ),
                    radius = 10f,
                )
                drawCircle(
                    color = Color(0xFF4ADE80),
                    radius = 4f,
                    center = Offset(nx, center.y),
                )
            }
        }
    }
}

// ---- Render 5: Four Design Systems Cross-Morph -------------------------------------------------

@Composable
private fun DesignSystemsStudioRender(masterPhase: Float) {
    val styleCount = 3
    val scaled = masterPhase * styleCount
    val activeIdx = scaled.toInt().coerceIn(0, styleCount - 1)
    val localT = scaled - activeIdx
    val styleLabels = listOf("Aurora Expressive", "Liquid Glass", "M3 Frosted")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            styleLabels.forEachIndexed { idx, label ->
                val active = idx == activeIdx
                Surface(
                    shape = CircleShape,
                    color = if (active) {
                        when (idx) {
                            0 -> AuroraPalette.Orchid.copy(alpha = 0.26f)
                            1 -> Color.White.copy(alpha = 0.20f)
                            else -> AuroraPalette.Cyan.copy(alpha = 0.24f)
                        }
                    } else {
                        Color.White.copy(alpha = 0.06f)
                    },
                    border = if (active) BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)) else null,
                ) {
                    Text(
                        text = label,
                        fontSize = 10.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) Color.White else Color.White.copy(alpha = 0.55f),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 10.dp),
        ) {
            val w = size.width
            val h = size.height
            val sweepX = pingPong(localT) * w

            val (surfaceTint, surfaceAlpha, rimBrush, hiAccent, secAccent) = when (activeIdx) {
                0 -> StyleVisualSpec(
                    tint = Color(0xFF231A3E),
                    alpha = 0.88f,
                    rim = Brush.linearGradient(
                        listOf(AuroraPalette.Orchid, AuroraPalette.Iris, AuroraPalette.Cyan),
                        start = Offset(sweepX * 0.25f, 0f),
                        end = Offset(w, h),
                    ),
                    primary = AuroraPalette.Orchid,
                    secondary = AuroraPalette.Cyan,
                )
                1 -> StyleVisualSpec(
                    tint = Color(0xFFFFFFFF),
                    alpha = 0.16f,
                    rim = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.92f),
                            Color.White.copy(alpha = 0.20f),
                            AuroraPalette.Cyan.copy(alpha = 0.72f),
                        ),
                        start = Offset(sweepX * 0.6f, 0f),
                        end = Offset(sweepX * 0.6f + w * 0.45f, h),
                    ),
                    primary = Color(0xFF9CEBFF),
                    secondary = Color(0xFFE0C3FF),
                )
                else -> StyleVisualSpec(
                    tint = Color(0xFF2B2F40),
                    alpha = 0.74f,
                    rim = Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0.34f), Color.White.copy(alpha = 0.10f)),
                    ),
                    primary = Color(0xFFAFB8FF),
                    secondary = Color(0xFF72D8EB),
                )
            }

            val devH = h * 0.94f
            val devW = (devH * 1.48f).coerceAtMost(w * 0.88f)
            val rect = Rect((w - devW) * 0.5f, (h - devH) * 0.5f, (w + devW) * 0.5f, (h + devH) * 0.5f)

            drawStudioPhoneFrame(
                rect = rect,
                rimBrush = rimBrush,
                highlightAccent = hiAccent,
                secondaryAccent = secAccent,
            ) { inner ->
                val padX = inner.width * 0.065f
                val cardFill = surfaceTint.copy(alpha = surfaceAlpha)
                // Hero ID card + two quick cards inside wide preview
                val hero = Rect(inner.left + padX, inner.top + inner.height * 0.14f, inner.right - padX, inner.top + inner.height * 0.47f)
                drawGlassCard(hero, fill = cardFill, rimBrush = rimBrush, radius = hero.height * 0.28f)
                drawCircle(hiAccent, radius = hero.height * 0.24f, center = Offset(hero.left + hero.height * 0.42f, hero.center.y))
                drawRoundRect(
                    Color.White.copy(alpha = 0.88f),
                    topLeft = Offset(hero.left + hero.height * 0.82f, hero.top + hero.height * 0.28f),
                    size = Size(hero.width * 0.38f, hero.height * 0.18f),
                    cornerRadius = CornerRadius(6f, 6f),
                )
                drawRoundRect(
                    Color.White.copy(alpha = 0.44f),
                    topLeft = Offset(hero.left + hero.height * 0.82f, hero.top + hero.height * 0.56f),
                    size = Size(hero.width * 0.26f, hero.height * 0.13f),
                    cornerRadius = CornerRadius(4f, 4f),
                )

                val halfW = (inner.width - padX * 2f - 10f) * 0.5f
                val leftCard = Rect(inner.left + padX, inner.top + inner.height * 0.54f, inner.left + padX + halfW, inner.top + inner.height * 0.74f)
                val rightCard = Rect(leftCard.right + 10f, leftCard.top, inner.right - padX, leftCard.bottom)
                drawGlassCard(leftCard, fill = cardFill, rimBrush = rimBrush, radius = leftCard.height * 0.34f)
                drawGlassCard(rightCard, fill = cardFill, rimBrush = rimBrush, radius = rightCard.height * 0.34f)

                val nav = Rect(inner.left + inner.width * 0.20f, inner.bottom - inner.height * 0.17f, inner.right - inner.width * 0.20f, inner.bottom - inner.height * 0.05f)
                drawGlassCard(nav, fill = cardFill, rimBrush = rimBrush, radius = nav.height * 0.5f)

                // Diagonal glass specular sweep for Liquid Glass
                if (activeIdx == 1) {
                    val bandX = inner.left + (inner.width + inner.height) * localT - inner.height * 0.5f
                    drawLine(
                        brush = Brush.linearGradient(
                            listOf(Color.Transparent, Color.White.copy(alpha = 0.26f), Color.Transparent),
                            start = Offset(bandX - 40f, inner.top),
                            end = Offset(bandX + 40f, inner.bottom),
                        ),
                        start = Offset(bandX, inner.top - 20f),
                        end = Offset(bandX - inner.height * 0.45f, inner.bottom + 20f),
                        strokeWidth = inner.width * 0.16f,
                    )
                }
            }
        }
    }
}

private data class StyleVisualSpec(
    val tint: Color,
    val alpha: Float,
    val rim: Brush,
    val primary: Color,
    val secondary: Color,
)

@Composable
private fun StudioHudPill(
    text: String,
    accent: Color,
    active: Boolean,
) {
    Surface(
        shape = CircleShape,
        color = if (active) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f),
        border = if (active) BorderStroke(1.dp, accent.copy(alpha = 0.55f)) else null,
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = if (active) Color.White else Color.White.copy(alpha = 0.55f),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
