package com.rafyvitto.rsmaterialplus.ui.viewer

import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafyvitto.rsmaterialplus.remote.controller.RemoteControllerSession
import com.rafyvitto.rsmaterialplus.remote.protocol.MessageProto
import com.rafyvitto.rsmaterialplus.ui.components.TextInputDialog
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveLoadingIndicator
import com.rafyvitto.rsmaterialplus.ui.theme.popupMenuColor

/**
 * Full-screen remote control viewer rendering hardware-decoded video from the remote Android /
 * RustDesk device and forwarding direct touch, drag, long-press, keyboard, clipboard, and
 * system navigation actions.
 */
@Composable
fun RemoteViewerScreen(
    session: RemoteControllerSession?,
    keepScreenAwake: Boolean,
    onDisconnect: () -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current

    DisposableEffect(keepScreenAwake) {
        val window = (context as? Activity)?.window
        if (keepScreenAwake) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    if (session == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Session ended", style = MaterialTheme.typography.titleLarge, color = Color.White)
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    onClick = onDisconnect,
                ) {
                    Text(
                        "Return home",
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        return
    }

    val state by session.state.collectAsStateWithLifecycle()
    var showChrome by remember { mutableStateOf(true) }
    var showKeyboardDialog by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var videoBounds by remember { mutableStateOf(IntSize.Zero) }

    val aspectRatio = (state.videoWidth.toFloat() / state.videoHeight.coerceAtLeast(1).toFloat())
        .coerceIn(0.3f, 3.0f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        // Centered aspect-ratio remote display with raw touch-to-remote-coordinate forwarding
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .aspectRatio(aspectRatio)
                .fillMaxSize()
                .onSizeChanged { videoBounds = it }
                .pointerInput(session, state.videoWidth, state.videoHeight) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val w = videoBounds.width.coerceAtLeast(1)
                        val h = videoBounds.height.coerceAtLeast(1)
                        fun mapX(px: Float): Int = ((px / w) * state.videoWidth).toInt().coerceIn(0, state.videoWidth)
                        fun mapY(py: Float): Int = ((py / h) * state.videoHeight).toInt().coerceIn(0, state.videoHeight)

                        session.sendTouchDown(mapX(down.position.x), mapY(down.position.y))
                        var lastX = mapX(down.position.x)
                        var lastY = mapY(down.position.y)

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: break
                            val nx = mapX(change.position.x)
                            val ny = mapY(change.position.y)
                            if (change.pressed) {
                                if (nx != lastX || ny != lastY) {
                                    session.sendTouchMove(nx, ny)
                                    lastX = nx
                                    lastY = ny
                                }
                                change.consume()
                            } else {
                                session.sendTouchUp(nx, ny)
                                change.consume()
                                break
                            }
                        }
                    }
                },
        ) {
            AndroidView(
                factory = { ctx ->
                    SurfaceView(ctx).apply {
                        holder.addCallback(
                            object : SurfaceHolder.Callback {
                                override fun surfaceCreated(holder: SurfaceHolder) {
                                    session.attachSurface(holder.surface)
                                }

                                override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                                    session.attachSurface(holder.surface)
                                }

                                override fun surfaceDestroyed(holder: SurfaceHolder) {
                                    session.detachSurface()
                                }
                            },
                        )
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )

            if (!state.hasFirstFrame) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ExpressiveLoadingIndicator(size = 44.dp)
                    Text("Waiting for remote screen...", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        // Top floating status bar
        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.72f),
                contentColor = Color.White,
            ) {
                Row(
                    modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (state.secured) {
                        Icon(
                            Icons.Filled.Lock,
                            contentDescription = "End-to-end encrypted",
                            tint = Color(0xFF7CE8A6),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Column {
                        Text(state.peerName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        val meta = buildString {
                            append(state.codecLabel)
                            if (state.fps > 0) append(" · ${state.fps}fps")
                            state.latencyMs?.let { append(" · ${it}ms") }
                            if (state.directLan) append(" · LAN")
                        }
                        Text(
                            meta,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = Color.White.copy(alpha = 0.72f),
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    IconButton(onClick = { showChrome = false }) {
                        Icon(Icons.Filled.VisibilityOff, contentDescription = "Hide controls", tint = Color.White)
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.error,
                        onClick = onDisconnect,
                    ) {
                        Icon(
                            Icons.Filled.CallEnd,
                            contentDescription = "Disconnect",
                            tint = MaterialTheme.colorScheme.onError,
                            modifier = Modifier.padding(8.dp).size(18.dp),
                        )
                    }
                }
            }
        }

        // Minimal restore-controls button when chrome is hidden
        if (!showChrome) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.55f),
                onClick = { showChrome = true },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(12.dp),
            ) {
                Icon(
                    Icons.Filled.Visibility,
                    contentDescription = "Show controls",
                    tint = Color.White,
                    modifier = Modifier.padding(10.dp).size(18.dp),
                )
            }
        }

        // Bottom floating remote-control dock
        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = Color.Black.copy(alpha = 0.76f),
                contentColor = Color.White,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    IconButton(onClick = { session.sendControlKey(MessageProto.ControlKey.ESCAPE) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Remote Back")
                    }
                    IconButton(onClick = { session.sendControlKey(MessageProto.ControlKey.HOME) }) {
                        Icon(Icons.Filled.Home, contentDescription = "Remote Home")
                    }
                    IconButton(onClick = { session.sendControlKey(MessageProto.ControlKey.META) }) {
                        Icon(Icons.Filled.Apps, contentDescription = "Remote Recents")
                    }
                    IconButton(onClick = { showKeyboardDialog = true }) {
                        Icon(Icons.Filled.Keyboard, contentDescription = "Type text on remote")
                    }
                    IconButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                            if (clip.isNotBlank()) {
                                session.sendClipboard(clip)
                                onNotify("Clipboard sent to remote device")
                            } else {
                                onNotify("Local clipboard is empty")
                            }
                        },
                    ) {
                        Icon(Icons.Filled.ContentPaste, contentDescription = "Send clipboard")
                    }
                    Box {
                        IconButton(onClick = { showMoreMenu = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "More remote actions")
                        }
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false },
                            containerColor = popupMenuColor(),
                        ) {
                            DropdownMenuItem(
                                text = { Text("Volume up") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    session.sendControlKey(MessageProto.ControlKey.VOLUME_UP)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Volume down") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.VolumeDown, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    session.sendControlKey(MessageProto.ControlKey.VOLUME_DOWN)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Lock remote screen") },
                                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    session.sendControlKey(MessageProto.ControlKey.LOCK_SCREEN)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Refresh video stream") },
                                leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    session.requestRefreshVideo()
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showKeyboardDialog) {
        TextInputDialog(
            title = "Type on remote device",
            subtitle = "Sends text into the currently focused field on ${state.peerName}.",
            placeholder = "Enter text to type...",
            confirmLabel = "Send",
            onConfirm = { text -> session.sendText(text) },
            onDismiss = { showKeyboardDialog = false },
        )
    }
}
