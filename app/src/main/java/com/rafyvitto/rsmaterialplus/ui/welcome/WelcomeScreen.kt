package com.rafyvitto.rsmaterialplus.ui.welcome

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafyvitto.rsmaterialplus.ui.RSViewModel
import com.rafyvitto.rsmaterialplus.ui.settings.SettingsHeroBanner
import com.rafyvitto.rsmaterialplus.ui.settings.SettingsIconTile
import com.rafyvitto.rsmaterialplus.ui.settings.SettingsRowDivider
import com.rafyvitto.rsmaterialplus.ui.settings.SettingsSectionGroup
import com.rafyvitto.rsmaterialplus.ui.settings.SettingsSegmentedTrack
import com.rafyvitto.rsmaterialplus.ui.settings.designSystemHeroBrush
import com.rafyvitto.rsmaterialplus.ui.settings.designSystemHeroIconShape
import com.rafyvitto.rsmaterialplus.ui.settings.designSystemIcon
import com.rafyvitto.rsmaterialplus.ui.theme.AuroraGlowSlider
import com.rafyvitto.rsmaterialplus.ui.theme.DarkThemeOption
import com.rafyvitto.rsmaterialplus.ui.theme.DesignSystem
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveButton
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveButtonSize
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveButtonVariant
import com.rafyvitto.rsmaterialplus.ui.theme.LocalGlass
import com.rafyvitto.rsmaterialplus.ui.theme.M3ExpressiveMotion
import kotlin.math.roundToInt

private enum class WelcomeStep(
    val tag: String,
    val title: String,
    val subtitle: String,
) {
    TOUR(
        tag = "TOUR",
        title = "Welcome to RS Material+",
        subtitle = "Instant encrypted remote support with full device control, low-latency HEVC video, and Direct LAN speed.",
    ),
    APPEARANCE(
        tag = "APPEARANCE",
        title = "Choose your look",
        subtitle = "Pick a color mode and design system. Switch colors, frosted blur, or Aurora rim glow anytime in Settings.",
    ),
    PERMISSIONS(
        tag = "PERMISSIONS",
        title = "Enable remote control",
        subtitle = "Grant these permissions so support agents can control this device when you start sharing your screen.",
    ),
}

/**
 * Modernized Foldate-inspired 3-step Welcome onboarding (ported from LauncherMaterialPlus commit
 * 7b34516): quiet eyebrow + segmented pill step progress, centered 720dp column, obsidian studio
 * feature showcase, grouped 24dp section cards, and hairline-divided bottom action bar.
 */
@Composable
fun WelcomeScreen(
    vm: RSViewModel,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val a11yEnabled by vm.accessibilityEnabled.collectAsStateWithLifecycle()
    var stepIndex by rememberSaveable { mutableIntStateOf(0) }
    val steps = WelcomeStep.entries
    val currentStep = steps[stepIndex.coerceIn(0, steps.lastIndex)]
    val cs = MaterialTheme.colorScheme
    val glass = LocalGlass.current

    var notificationsGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationsGranted = granted
    }

    LifecycleResumeEffect(Unit) {
        vm.refreshAccessibilityStatus()
        notificationsGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        onPauseOrDispose {}
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding(),
    ) {
        val isLargeScreen = maxWidth >= 600.dp

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Centered readable column (Foldate PageColumn discipline on unfolded screens / tablets)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .padding(
                        horizontal = if (isLargeScreen) 28.dp else 20.dp,
                        vertical = 14.dp,
                    ),
            ) {
                // Quiet Foldate-style Step Eyebrow + Skip Pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(cs.primary.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SupportAgent,
                                contentDescription = null,
                                tint = cs.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Text(
                            text = "STEP ${stepIndex + 1} OF ${steps.size} · ${currentStep.tag}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = cs.primary,
                        )
                    }

                    TextButton(onClick = onDone) {
                        Text(
                            text = "Skip",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Segmented Pill Step Progress Track
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    steps.forEachIndexed { idx, _ ->
                        val reached = idx <= stepIndex
                        val pillColor by animateColorAsState(
                            targetValue = if (reached) cs.primary else cs.surfaceContainerHighest,
                            animationSpec = tween(220),
                            label = "WelcomeStepPill_$idx",
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(pillColor),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = currentStep.title,
                    style = MaterialTheme.typography.headlineMedium,
                    fontSize = 28.sp,
                    lineHeight = 33.sp,
                    letterSpacing = (-0.5).sp,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                )
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = currentStep.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(18.dp))

                AnimatedContent(
                    targetState = currentStep,
                    transitionSpec = {
                        val forward = targetState.ordinal >= initialState.ordinal
                        val slideIn = slideInHorizontally(
                            animationSpec = M3ExpressiveMotion.defaultSpatial(),
                        ) { fullWidth -> if (forward) fullWidth / 4 else -fullWidth / 4 }
                        val slideOut = slideOutHorizontally(
                            animationSpec = M3ExpressiveMotion.fastSpatial(),
                        ) { fullWidth -> if (forward) -fullWidth / 4 else fullWidth / 4 }
                        (slideIn + fadeIn(animationSpec = M3ExpressiveMotion.defaultEffects()))
                            .togetherWith(slideOut + fadeOut(animationSpec = M3ExpressiveMotion.fastEffects()))
                    },
                    label = "WelcomeStepContent",
                    modifier = Modifier.weight(1f),
                ) { step ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        when (step) {
                            WelcomeStep.TOUR -> {
                                WelcomeFeatureShowcaseCard(isLargeScreen = isLargeScreen)
                            }

                            WelcomeStep.APPEARANCE -> {
                                WelcomeStyleStep(
                                    darkTheme = settings.theme.darkTheme,
                                    designSystem = settings.theme.designSystem,
                                    auroraRimGlow = settings.theme.auroraRimGlow,
                                    onDarkTheme = vm::setDarkTheme,
                                    onDesignSystem = vm::setDesignSystem,
                                    onAuroraRimGlow = vm::setAuroraRimGlow,
                                )
                            }

                            WelcomeStep.PERMISSIONS -> {
                                WelcomePermissionsStep(
                                    accessibilityEnabled = a11yEnabled,
                                    notificationsGranted = notificationsGranted,
                                    onOpenAccessibility = {
                                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                                    },
                                    onOpenAppInfo = {
                                        context.startActivity(
                                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                data = Uri.fromParts("package", context.packageName, null)
                                            },
                                        )
                                    },
                                    onRequestNotifications = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    },
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }

            // Clean bottom bar with subtle hairline divider
            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.35f))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (glass.active || glass.isAurora) Color.Transparent else cs.surface),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (isLargeScreen) 28.dp else 20.dp,
                            vertical = 14.dp,
                        ),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (stepIndex > 0) {
                        ExpressiveButton(
                            onClick = { stepIndex -= 1 },
                            size = ExpressiveButtonSize.M,
                            variant = ExpressiveButtonVariant.TONAL,
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Back", style = MaterialTheme.typography.labelLarge)
                        }
                    } else {
                        Spacer(modifier = Modifier.width(4.dp))
                    }

                    val isLast = stepIndex == steps.lastIndex
                    ExpressiveButton(
                        onClick = {
                            if (isLast) onDone() else stepIndex += 1
                        },
                        size = ExpressiveButtonSize.M,
                        variant = ExpressiveButtonVariant.FILLED,
                    ) {
                        Text(
                            text = if (isLast) "Get started" else "Continue",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = if (isLast) Icons.Filled.Check else Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeStyleStep(
    darkTheme: DarkThemeOption,
    designSystem: DesignSystem,
    auroraRimGlow: Float,
    onDarkTheme: (DarkThemeOption) -> Unit,
    onDesignSystem: (DesignSystem) -> Unit,
    onAuroraRimGlow: (Float) -> Unit,
) {
    val cs = MaterialTheme.colorScheme

    SettingsHeroBanner(
        title = designSystem.label,
        subtitle = designSystem.description,
        icon = designSystemIcon(designSystem),
        brush = designSystemHeroBrush(designSystem, cs),
        badgeText = "Live preview",
        iconShape = designSystemHeroIconShape(designSystem),
    )

    SettingsSectionGroup(title = "Color mode") {
        Box(modifier = Modifier.padding(14.dp)) {
            SettingsSegmentedTrack(
                options = listOf(DarkThemeOption.SYSTEM, DarkThemeOption.LIGHT, DarkThemeOption.DARK),
                selected = darkTheme,
                label = {
                    when (it) {
                        DarkThemeOption.SYSTEM -> "System"
                        DarkThemeOption.LIGHT -> "Light"
                        DarkThemeOption.DARK -> "Dark"
                    }
                },
                onPick = onDarkTheme,
            )
        }
    }

    SettingsSectionGroup(title = "Design system") {
        DesignSystem.entries.forEachIndexed { idx, system ->
            if (idx > 0) {
                SettingsRowDivider(inset = 62.dp)
            }
            WelcomeGroupedOptionRow(
                title = system.label,
                subtitle = system.description,
                icon = designSystemIcon(system),
                selected = designSystem == system,
                onClick = { onDesignSystem(system) },
            )
        }

        AnimatedVisibility(visible = designSystem == DesignSystem.AURORA) {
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
                            text = "${(auroraRimGlow * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = cs.tertiary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    AuroraGlowSlider(
                        value = auroraRimGlow,
                        onValueChange = onAuroraRimGlow,
                    )
                }
            }
        }
    }
}

@Composable
private fun WelcomePermissionsStep(
    accessibilityEnabled: Boolean,
    notificationsGranted: Boolean,
    onOpenAccessibility: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onRequestNotifications: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme

    SettingsSectionGroup(title = "Remote control permissions") {
        PermissionRow(
            icon = Icons.Filled.AccessibilityNew,
            iconTint = if (accessibilityEnabled) cs.primary else cs.onSurfaceVariant,
            title = "Full touch & key control",
            subtitle = if (accessibilityEnabled) {
                "Accessibility service is active"
            } else {
                "Turn on \"RS Material+ Remote Control\" in Accessibility settings"
            },
            granted = accessibilityEnabled,
            onClick = onOpenAccessibility,
        )
        SettingsRowDivider()
        PermissionRow(
            icon = Icons.Filled.Notifications,
            iconTint = if (notificationsGranted) cs.primary else cs.tertiary,
            title = "Session notifications",
            subtitle = if (notificationsGranted) {
                "Active session indicator enabled"
            } else {
                "Shows when your screen is being shared and lets you stop anytime"
            },
            granted = notificationsGranted,
            onClick = onRequestNotifications,
        )
        SettingsRowDivider()
        PermissionRow(
            icon = Icons.Filled.ScreenShare,
            iconTint = cs.secondary,
            title = "Screen capture consent",
            subtitle = "Android prompts each time you tap Start Sharing so your display is never shared silently.",
            granted = null,
            onClick = null,
        )
    }

    if (!accessibilityEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = cs.secondaryContainer.copy(alpha = 0.72f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Android 13+ restricted settings note",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSecondaryContainer,
                )
                Text(
                    text = "If Android greys out the Accessibility toggle for sideloaded apps, open App Info, tap the 3-dot menu, and choose \"Allow restricted settings\".",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSecondaryContainer,
                )
                TextButton(onClick = onOpenAppInfo) {
                    Text("Open App Info", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/** Foldate-style selectable row inside a grouped card with a tinted 34dp IconTile and check badge. */
@Composable
private fun WelcomeGroupedOptionRow(
    title: String,
    subtitle: String,
    icon: ImageVector?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val rowBg by animateColorAsState(
        targetValue = if (selected) cs.primary.copy(alpha = 0.12f) else Color.Transparent,
        animationSpec = tween(180),
        label = "WelcomeRowBg",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 58.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (selected) cs.primary.copy(alpha = 0.22f) else cs.primary.copy(alpha = 0.12f),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = cs.primary,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) cs.primary else cs.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
        }
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(if (selected) cs.primary else cs.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = cs.onPrimary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    granted: Boolean?,
    onClick: (() -> Unit)?,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .heightIn(min = 60.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsIconTile(icon = icon, tint = iconTint, size = 32.dp)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = cs.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
        }
        if (granted != null) {
            StatusChip(granted = granted)
        }
    }
}

@Composable
private fun StatusChip(granted: Boolean) {
    Surface(
        shape = CircleShape,
        color = if (granted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (granted) {
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = if (granted) "Ready" else "Set up",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (granted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
