package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ui.components.KabootarBrandLogo
import com.example.ui.components.StatusPill
import com.example.ui.viewmodel.KabootarUiState

@Composable
fun AuthScreen(
    uiState: KabootarUiState,
    currentServerUrl: String,
    onLogin: (String, String) -> Unit,
    onRegister: (String, String, String) -> Unit,
    onForgotPassword: (String) -> Unit,
    onResetPassword: (String, String, String) -> Unit,
    onUpdateServerUrl: (String) -> Unit,
    onCheckHealth: () -> Unit,
) {
    var mode by remember { mutableStateOf("login") } // login | register | forgot
    var usernameOrEmail by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var resetToken by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var showServerDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface,
                    ),
                ),
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .align(Alignment.Center)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    KabootarBrandLogo(size = 48.dp)
                    Column {
                        Text("Kabootar Konect", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "Virtual LAN & Minecraft Hub",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(
                    onClick = { showServerDialog = true },
                    modifier = Modifier.testTag("server_settings_button"),
                ) {
                    Icon(Icons.Filled.Dns, contentDescription = "Configure Server URL")
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatusPill(
                    label = when (uiState.serverHealthOk) {
                        true -> "Backend Online (${uiState.serverLatencyMs ?: 0}ms)"
                        false -> "Backend Unreachable"
                        null -> "Checking Server..."
                    },
                    isActive = uiState.serverHealthOk == true,
                )
                TextButton(onClick = onCheckHealth) {
                    Text("Retry")
                }
                TextButton(onClick = { showServerDialog = true }) {
                    Text("Set URL")
                }
            }

            if (uiState.serverHealthOk == false) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Target: $currentServerUrl",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "No Kabootar Konect backend is responding at this URL. Start the /backend server with Docker Compose (docker compose up -d --build) or deploy it online, then tap Set URL to enter your public HTTPS/tunnel URL.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (!uiState.serverHealthError.isNullOrBlank()) {
                            Text(
                                text = "Detail: ${uiState.serverHealthError}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }

            if (!uiState.banBannerMessage.isNullOrBlank()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.16f)),
                ) {
                    Text(
                        text = uiState.banBannerMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = mode == "login",
                            onClick = { mode = "login" },
                            shape = SegmentedButtonDefaults.itemShape(0, 3),
                        ) { Text("Sign In") }
                        SegmentedButton(
                            selected = mode == "register",
                            onClick = { mode = "register" },
                            shape = SegmentedButtonDefaults.itemShape(1, 3),
                        ) { Text("Register") }
                        SegmentedButton(
                            selected = mode == "forgot",
                            onClick = { mode = "forgot" },
                            shape = SegmentedButtonDefaults.itemShape(2, 3),
                        ) { Text("Reset") }
                    }

                    if (mode == "login") {
                        OutlinedTextField(
                            value = usernameOrEmail,
                            onValueChange = { usernameOrEmail = it },
                            label = { Text("Username or Email") },
                            leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("login_username_input"),
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Password") },
                            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                            trailingIcon = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = "Toggle password visibility",
                                    )
                                }
                            },
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("login_password_input"),
                        )
                        Button(
                            onClick = { onLogin(usernameOrEmail, password) },
                            enabled = !uiState.isLoading && usernameOrEmail.isNotBlank() && password.isNotBlank(),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("login_submit_button"),
                        ) {
                            if (uiState.isLoading) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            else Text("Sign In to Kabootar Konect")
                        }
                    } else if (mode == "register") {
                        OutlinedTextField(
                            value = usernameOrEmail,
                            onValueChange = { usernameOrEmail = it },
                            label = { Text("Username") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("register_username_input"),
                        )
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text("Email") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("register_email_input"),
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Password (min 6 chars)") },
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("register_password_input"),
                        )
                        Button(
                            onClick = { onRegister(usernameOrEmail, email, password) },
                            enabled = !uiState.isLoading && usernameOrEmail.isNotBlank() && email.isNotBlank() && password.length >= 6,
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("register_submit_button"),
                        ) {
                            Text("Create Kabootar Account")
                        }
                    } else {
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text("Account Email") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedButton(
                            onClick = { onForgotPassword(email) },
                            enabled = email.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Request Reset Code") }
                        OutlinedTextField(
                            value = resetToken,
                            onValueChange = { resetToken = it },
                            label = { Text("Server Reset Code") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("New Password (8+ chars)") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            onClick = { onResetPassword(email, resetToken, password) },
                            enabled = email.isNotBlank() && resetToken.isNotBlank() && password.length >= 8,
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                        ) { Text("Reset Password") }
                    }
                }
            }
        }
    }

    if (showServerDialog) {
        var urlDraft by remember { mutableStateOf(currentServerUrl) }
        AlertDialog(
            onDismissRequest = { showServerDialog = false },
            title = { Text("Kabootar Backend Server") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Enter the base URL of your deployed Kabootar Konect Node.js backend (e.g., http://10.0.2.2:4000 for local emulator or https://your-server.com).",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedTextField(
                        value = urlDraft,
                        onValueChange = { urlDraft = it },
                        label = { Text("Server URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateServerUrl(urlDraft)
                    showServerDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showServerDialog = false }) { Text("Cancel") }
            },
        )
    }
}
