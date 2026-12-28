package com.rafyvitto.rsmaterialplus.ui.home

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafyvitto.rsmaterialplus.ui.ConnectState
import com.rafyvitto.rsmaterialplus.ui.RSViewModel
import com.rafyvitto.rsmaterialplus.ui.components.SectionHeader
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveButton
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveButtonSize
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveButtonVariant
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveLoadingIndicator
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveSegmentedColumn
import com.rafyvitto.rsmaterialplus.ui.theme.ExpressiveSegmentedRow
import com.rafyvitto.rsmaterialplus.ui.theme.LocalGlass
import com.rafyvitto.rsmaterialplus.ui.theme.glassBorder
import com.rafyvitto.rsmaterialplus.ui.theme.glassSheen

@Composable
fun ConnectTab(
    vm: RSViewModel,
    contentPadding: PaddingValues,
) {
    val context = LocalContext.current
    val connectState by vm.connectState.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val glass = LocalGlass.current
    var showPassword by rememberSaveable { mutableStateOf(false) }

    val isConnecting = connectState is ConnectState.Connecting

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(8.dp))

        val cardShape = RoundedCornerShape(28.dp)
        Surface(
            shape = cardShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = glassBorder(glass, emphasized = true),
            modifier = Modifier
                .fillMaxWidth()
                .glassSheen(glass),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Filled.Devices, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Control a remote device", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "Server: ${settings.server.effectiveIdServer}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                OutlinedTextField(
                    value = vm.connectIdInput,
                    onValueChange = {
                        vm.connectIdInput = it
                        vm.clearConnectError()
                    },
                    label = { Text("Remote ID or LAN IP") },
                    placeholder = { Text("123 456 789 or 192.168.1.50") },
                    leadingIcon = { Icon(Icons.Filled.Tag, contentDescription = null) },
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val pasted = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                if (pasted.isNotBlank()) vm.connectIdInput = pasted.trim()
                            },
                        ) {
                            Icon(Icons.Filled.ContentPaste, contentDescription = "Paste ID")
                        }
                    },
                    singleLine = true,
                    enabled = !isConnecting,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = vm.connectPasswordInput,
                    onValueChange = {
                        vm.connectPasswordInput = it
                        vm.clearConnectError()
                    },
                    label = { Text("Password") },
                    placeholder = { Text("One-time or permanent password") },
                    leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password",
                            )
                        }
                    },
                    singleLine = true,
                    enabled = !isConnecting,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { vm.connectToRemote() }),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                AnimatedVisibility(visible = connectState is ConnectState.Connecting) {
                    val step = (connectState as? ConnectState.Connecting)?.step.orEmpty()
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ExpressiveLoadingIndicator(size = 32.dp)
                            Text(
                                step,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = vm::cancelConnecting) {
                                Text("Cancel")
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = connectState is ConnectState.Error) {
                    val err = (connectState as? ConnectState.Error)?.message.orEmpty()
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Filled.ErrorOutline, contentDescription = null, modifier = Modifier.size(20.dp))
                            Text(err, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        }
                    }
                }

                ExpressiveButton(
                    onClick = { vm.connectToRemote() },
                    enabled = !isConnecting && vm.connectIdInput.isNotBlank(),
                    variant = ExpressiveButtonVariant.FILLED,
                    size = ExpressiveButtonSize.L,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Connect & control", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(20.dp))
                }
            }
        }

        SectionHeader("Remote control tips")
        ExpressiveSegmentedColumn {
            ExpressiveSegmentedRow(index = 0, count = 2) {
                Icon(Icons.Filled.TouchApp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text("Direct touch & drag", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Tap, long-press, or drag directly on the live remote screen. Use the floating dock for Back, Home, Recents, Keyboard, and Clipboard.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            ExpressiveSegmentedRow(index = 1, count = 2) {
                Icon(Icons.Filled.Devices, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text("RustDesk compatible", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Connect between two RS Material+ Android devices or to any device running the open-source RustDesk client on the same server.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
