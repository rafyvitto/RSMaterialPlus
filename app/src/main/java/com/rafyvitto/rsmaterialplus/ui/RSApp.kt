package com.rafyvitto.rsmaterialplus.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafyvitto.rsmaterialplus.ui.home.HomeScreen
import com.rafyvitto.rsmaterialplus.ui.settings.AboutScreen
import com.rafyvitto.rsmaterialplus.ui.settings.GitHubUpdateDialogHost
import com.rafyvitto.rsmaterialplus.ui.settings.SettingsScreen
import com.rafyvitto.rsmaterialplus.ui.theme.AuroraBackdrop
import com.rafyvitto.rsmaterialplus.ui.theme.HueBlurBackground
import com.rafyvitto.rsmaterialplus.ui.theme.LocalGlass
import com.rafyvitto.rsmaterialplus.ui.theme.M3ExpressiveMotion
import com.rafyvitto.rsmaterialplus.ui.viewer.RemoteViewerScreen
import com.rafyvitto.rsmaterialplus.ui.welcome.WelcomeScreen
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/**
 * Root application shell mirroring ContactsMaterialPlus's `ContactsApp.kt`:
 * Aurora/HueBlur glass backdrop, Haze state provider, guided first-run Welcome flow,
 * animated in-app back stack, and global snackbar host.
 */
@Composable
fun RSApp(vm: RSViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val settingsLoaded by vm.settingsLoaded.collectAsStateWithLifecycle()
    val activeController by vm.activeController.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        vm.snackbar.collect { msg ->
            snackbarHost.showSnackbar(msg)
        }
    }

    LifecycleResumeEffect(Unit) {
        vm.refreshAccessibilityStatus()
        onPauseOrDispose {}
    }

    // Wait for the initial DataStore emission before deciding between Welcome and Home
    // so WelcomeScreen never flashes on cold start after setup is complete.
    if (!settingsLoaded) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface,
        ) {}
        return
    }

    val glass = LocalGlass.current
    val activeRoute = if (!settings.welcomeCompleted && vm.backStack.lastOrNull() == Route.Home) {
        Route.Welcome
    } else {
        vm.backStack.lastOrNull() ?: Route.Home
    }

    val appHaze = rememberHazeState()
    val hasBackdrop = glass.active || glass.isAurora

    BackHandler(enabled = vm.backStack.size > 1) {
        vm.back()
    }

    Box(Modifier.fillMaxSize()) {
        if (glass.active) {
            val opaque = glass.opaqueScheme ?: MaterialTheme.colorScheme
            HueBlurBackground(
                base = opaque.surface,
                colors = listOf(opaque.primary, opaque.tertiary, opaque.secondary),
                intensity = if (glass.dark) 0.34f else 0.30f,
                animated = false,
                modifier = Modifier.hazeSource(appHaze, zIndex = 0f),
            )
        } else if (glass.isAurora) {
            AuroraBackdrop(
                dark = glass.dark,
                rimGlow = glass.auroraRimGlow,
            )
        }

        CompositionLocalProvider(LocalGlass provides glass.copy(hazeState = if (glass.active) appHaze else null)) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = if (hasBackdrop) Color.Transparent else MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                Box(Modifier.fillMaxSize()) {

                AnimatedContent(
                    targetState = activeRoute,
                    transitionSpec = {
                        (fadeIn(M3ExpressiveMotion.defaultEffects()) + slideInHorizontally(M3ExpressiveMotion.defaultSpatial()) { it / 10 })
                            .togetherWith(
                                fadeOut(M3ExpressiveMotion.fastEffects()) + slideOutHorizontally(M3ExpressiveMotion.fastSpatial()) { -it / 14 },
                            )
                    },
                    label = "rsBackStack",
                ) { route ->
                    when (route) {
                        Route.Welcome -> WelcomeScreen(
                            vm = vm,
                            onDone = vm::completeWelcome,
                        )
                        Route.Home -> HomeScreen(vm = vm)
                        Route.Settings -> SettingsScreen(
                            vm = vm,
                            onBack = { vm.back() },
                        )
                        Route.About -> AboutScreen(
                            onBack = { vm.back() },
                        )
                        Route.Viewer -> RemoteViewerScreen(
                            session = activeController,
                            keepScreenAwake = settings.keepScreenAwake,
                            onDisconnect = {
                                vm.disconnectController()
                                vm.back()
                            },
                            onNotify = vm::showMessage,
                        )
                    }
                }

                SnackbarHost(
                    hostState = snackbarHost,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = if (activeRoute == Route.Home && glass.floatingChrome) 96.dp else 16.dp),
                )

                // Proactive GitHub in-app update dialog (throttled to 12h, paused during Welcome and active remote sessions)
                GitHubUpdateDialogHost(
                    enabled = settings.welcomeCompleted && activeRoute != Route.Viewer,
                )
            }
        }
    }
    }
}
