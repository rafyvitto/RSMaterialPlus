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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.WaterDrop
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafyvitto.rsmaterialplus.ui.RSViewModel
import com.rafyvitto.rsmaterialplus.ui.theme.DarkThemeOption
import com.rafyvitto.rsmaterialplus.ui.theme.DesignSystem
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveButton
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveButtonGroupItem
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveButtonSize
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveButtonVariant
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveConnectedButtonGroup
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveHeroBadge
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveSegmentedColumn
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveSegmentedRow
import com.rafyvitto.rsmaterialplus.ui.theme.LocalGlass
import com.rafyvitto.rsmaterialplus.ui.theme.M3ExpressiveMotion
import com.rafyvitto.rsmaterialplus.ui.theme.M3ExpressivePolygons

/**
 * Guided 3-step Welcome flow built with the ContactsMaterial+ design engine:
 * 1. Intro & capabilities
 * 2. Live Design Engine & theme picker
 * 3. Full Remote Control (AccessibilityService) & Notifications setup
 */
@Composable
fun WelcomeScreen(
    vm: RSViewModel,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val a11yEnabled by vm.accessibilityEnabled.collectAsStateWithLifecycle()
    var step by rememberSaveable { mutableIntStateOf(0) }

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp),
    ) {
        // Top bar: step indicator + skip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(3) { idx ->
                    val active = idx == step
                    Box(
                        modifier = Modifier
                            .height(8.dp)
                            .width(if (active) 28.dp else 8.dp)
                            .clip(CircleShape)
                            .background(
                                if (active) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceContainerHighest,
                            ),
                    )
                }
            }
            TextButton(onClick = onDone) {
                Text("Skip")
            }
        }

        // Animated page body
        Box(modifier = Modifier.weight(1f)) {
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    val forward = targetState > initialState
                    (fadeIn(M3ExpressiveMotion.defaultEffects()) + slideInHorizontally(M3ExpressiveMotion.defaultSpatial()) {
                        if (forward) it / 6 else -it / 6
                    }).togetherWith(
                        fadeOut(M3ExpressiveMotion.fastEffects()) + slideOutHorizontally(M3ExpressiveMotion.fastSpatial()) {
                            if (forward) -it / 8 else it / 8
                        },
                    )
                },
                label = "welcomeStep",
            ) { page ->
                when (page) {
                    0 -> WelcomeIntroStep()
                    1 -> WelcomeDesignStep(
                        darkTheme = settings.theme.darkTheme,
                        designSystem = settings.theme.designSystem,
                        onDarkTheme = vm::setDarkTheme,
                        onDesignSystem = vm::setDesignSystem,
                    )
                    else -> WelcomePermissionsStep(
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
        }

        // Bottom navigation actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (step > 0) {
                ExpressiveButton(
                    onClick = { step -= 1 },
                    variant = ExpressiveButtonVariant.TONAL,
                    size = ExpressiveButtonSize.M,
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Back", fontWeight = FontWeight.SemiBold)
                }
            }
            ExpressiveButton(
                onClick = {
                    if (step < 2) step += 1 else onDone()
                },
                variant = ExpressiveButtonVariant.FILLED,
                size = ExpressiveButtonSize.L,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    if (step < 2) "Continue" else "Get started",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    if (step < 2) Icons.AutoMirrored.Filled.ArrowForward else Icons.Filled.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun WelcomeIntroStep() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(12.dp))
        ExpressiveHeroBadge(
            icon = Icons.Filled.SupportAgent,
            size = 112.dp,
            iconSize = 52.dp,
            shape = M3ExpressivePolygons.SoftBurst,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Spacer(Modifier.height(20.dp))
        Text(
            "Welcome to RS Material+",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Simple, private remote support for Android — powered by the open-source RustDesk protocol.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        ExpressiveSegmentedColumn {
            FeatureRow(
                index = 0,
                count = 3,
                icon = Icons.Filled.ScreenShare,
                title = "Share ID & password",
                summary = "Give your 9-digit ID and one-time code to receive instant remote assistance.",
            )
            FeatureRow(
                index = 1,
                count = 3,
                icon = Icons.Filled.TouchApp,
                title = "Full remote control",
                summary = "Tap, swipe, scroll, type, and navigate another Android device smoothly.",
            )
            FeatureRow(
                index = 2,
                count = 3,
                icon = Icons.Filled.Lock,
                title = "End-to-end encrypted",
                summary = "Secured with NaCl Curve25519 encryption on public or self-hosted RustDesk servers.",
            )
        }
    }
}

@Composable
private fun WelcomeDesignStep(
    darkTheme: DarkThemeOption,
    designSystem: DesignSystem,
    onDarkTheme: (DarkThemeOption) -> Unit,
    onDesignSystem: (DesignSystem) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
    ) {
        Text(
            "Choose your look",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Pick a theme and design engine. You can change colors, frosted blur, or Aurora glow anytime in Settings.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        ExpressiveConnectedButtonGroup(
            items = listOf(
                ExpressiveButtonGroupItem(DarkThemeOption.SYSTEM, "System", Icons.Filled.BrightnessAuto),
                ExpressiveButtonGroupItem(DarkThemeOption.LIGHT, "Light", Icons.Filled.LightMode),
                ExpressiveButtonGroupItem(DarkThemeOption.DARK, "Dark", Icons.Filled.DarkMode),
            ),
            selectedValue = darkTheme,
            onSelect = onDarkTheme,
            height = 48.dp,
        )
        Spacer(Modifier.height(16.dp))
        ExpressiveSegmentedColumn {
            DesignSystem.entries.forEachIndexed { i, system ->
                ExpressiveSegmentedRow(
                    index = i,
                    count = DesignSystem.entries.size,
                    selected = designSystem == system,
                    onClick = { onDesignSystem(system) },
                ) {
                    WelcomeIconSeat(
                        icon = when (system) {
                            DesignSystem.EXPRESSIVE -> Icons.Filled.Palette
                            DesignSystem.AURORA -> Icons.Filled.AutoAwesome
                            DesignSystem.FROSTED -> Icons.Filled.AcUnit
                            DesignSystem.LIQUID -> Icons.Filled.WaterDrop
                        },
                        highlighted = designSystem == system,
                    )
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text(system.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            system.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (designSystem == system) {
                        Icon(Icons.Filled.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                    }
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
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
    ) {
        Text(
            "Enable remote control",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Grant these permissions so support agents can control this device when you start sharing.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        ExpressiveSegmentedColumn {
            ExpressiveSegmentedRow(
                index = 0,
                count = 3,
                onClick = onOpenAccessibility,
            ) {
                WelcomeIconSeat(Icons.Filled.AccessibilityNew, highlighted = accessibilityEnabled)
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text("Full touch & key control", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        if (accessibilityEnabled) "Accessibility service is active"
                        else "Turn on \"RS Material+ Remote Control\" in Accessibility settings",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusChip(granted = accessibilityEnabled)
            }
            ExpressiveSegmentedRow(
                index = 1,
                count = 3,
                onClick = onRequestNotifications,
            ) {
                WelcomeIconSeat(Icons.Filled.Notifications, highlighted = notificationsGranted)
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text("Session notifications", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        if (notificationsGranted) "Active session indicator enabled"
                        else "Shows when your screen is being shared and lets you stop anytime",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusChip(granted = notificationsGranted)
            }
            ExpressiveSegmentedRow(
                index = 2,
                count = 3,
            ) {
                WelcomeIconSeat(Icons.Filled.ScreenShare, highlighted = true)
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text("Screen capture consent", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Android prompts you each time you tap Start Sharing so your screen is never shared silently.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (!accessibilityEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Spacer(Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Android 13+ restricted settings note",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Text(
                        "If Android greys out the Accessibility toggle for sideloaded apps, open App Info, tap the 3-dot menu, and choose \"Allow restricted settings\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    TextButton(onClick = onOpenAppInfo) {
                        Text("Open App Info", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun FeatureRow(index: Int, count: Int, icon: ImageVector, title: String, summary: String) {
    ExpressiveSegmentedRow(index = index, count = count) {
        WelcomeIconSeat(icon)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun WelcomeIconSeat(icon: ImageVector, highlighted: Boolean = false) {
    val glass = LocalGlass.current
    val shape = if (glass.isAurora && !glass.scallopedBadges) CircleShape else M3ExpressivePolygons.Cookie9Sided
    Box(
        modifier = Modifier
            .size(42.dp)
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
            modifier = Modifier.size(21.dp),
        )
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
                if (granted) "Ready" else "Set up",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (granted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
