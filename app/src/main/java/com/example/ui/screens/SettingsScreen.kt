package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.RedDanger
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    currentTheme: String,
    isBiometricEnabled: Boolean,
    currentAutoLockMin: Int,
    onThemeChange: (String) -> Unit,
    onBiometricToggle: (Boolean) -> Unit,
    onAutoLockChange: (Int) -> Unit,
    onBack: () -> Unit,
    onChangeMasterPassword: suspend (String, String) -> Boolean,
    onExportBackup: suspend (String) -> String?,
    onImportBackup: suspend (String, String) -> Boolean
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // Dialog trigger states
    var showThemeDialog by remember { mutableStateOf(false) }
    var showAutoLockDialog by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(imageVector = Icons.AutoMirrored.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Theme Setting
            SettingsRow(
                title = "Application Theme",
                subtitle = when (currentTheme) {
                    "dark" -> "Dark Mode"
                    "light" -> "Light Mode"
                    else -> "Follow System Preference"
                },
                icon = Icons.Default.ColorLens,
                onClick = { showThemeDialog = true },
                testTag = "settings_theme_row"
            )

            // Biometric Toggle
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(text = "Biometric Unlock", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text(text = "Use fingerprint / face authentication to unlock", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                        }
                    }
                    Switch(
                        checked = isBiometricEnabled,
                        onCheckedChange = onBiometricToggle,
                        modifier = Modifier.testTag("settings_biometric_switch")
                    )
                }
            }

            // Auto-Lock Timeout Setting
            SettingsRow(
                title = "Inactivity Auto-Lock",
                subtitle = if (currentAutoLockMin > 0) "Lock after $currentAutoLockMin minutes" else "Never auto-lock",
                icon = Icons.Default.Timer,
                onClick = { showAutoLockDialog = true },
                testTag = "settings_autolock_row"
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = Color.Gray.copy(alpha = 0.2f))

            // Change Master Password Row
            SettingsRow(
                title = "Change Master Password",
                subtitle = "Modify your master decryption key",
                icon = Icons.Default.Key,
                onClick = { showChangePasswordDialog = true },
                testTag = "settings_change_password_row"
            )

            // Export Encrypted Backup Row
            SettingsRow(
                title = "Export Encrypted Backup",
                subtitle = "Export vault entries to a secure file",
                icon = Icons.Default.Backup,
                onClick = { showExportDialog = true },
                testTag = "settings_export_backup_row"
            )

            // Import Encrypted Backup Row
            SettingsRow(
                title = "Import Encrypted Backup",
                subtitle = "Restore passwords from a backup file",
                icon = Icons.Default.Backup,
                onClick = { showImportDialog = true },
                testTag = "settings_import_backup_row"
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = Color.Gray.copy(alpha = 0.2f))

            // About Page Row
            SettingsRow(
                title = "About Password Vault",
                subtitle = "Technical specs and cryptography details",
                icon = Icons.Default.Info,
                onClick = { showAboutDialog = true },
                testTag = "settings_about_row"
            )
        }
    }

    // 1. Theme Picker Dialog
    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("Select App Theme") },
            text = {
                Column {
                    ThemeOptionRow(label = "Dark Mode (Aesthetic Dark Slate)", selected = currentTheme == "dark", onClick = { onThemeChange("dark"); showThemeDialog = false })
                    ThemeOptionRow(label = "Light Mode (Clean Slate White)", selected = currentTheme == "light", onClick = { onThemeChange("light"); showThemeDialog = false })
                    ThemeOptionRow(label = "Follow Android System Preference", selected = currentTheme == "system", onClick = { onThemeChange("system"); showThemeDialog = false })
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) { Text("Close") }
            }
        )
    }

    // 2. Auto-Lock Timeout Dialog
    if (showAutoLockDialog) {
        AlertDialog(
            onDismissRequest = { showAutoLockDialog = false },
            title = { Text("Select Inactivity Auto-Lock Timer") },
            text = {
                Column {
                    AutoLockOptionRow(label = "1 Minute (Recommended Security)", selected = currentAutoLockMin == 1, onClick = { onAutoLockChange(1); showAutoLockDialog = false })
                    AutoLockOptionRow(label = "5 Minutes", selected = currentAutoLockMin == 5, onClick = { onAutoLockChange(5); showAutoLockDialog = false })
                    AutoLockOptionRow(label = "15 Minutes", selected = currentAutoLockMin == 15, onClick = { onAutoLockChange(15); showAutoLockDialog = false })
                    AutoLockOptionRow(label = "Never lock (High risk)", selected = currentAutoLockMin == 0, onClick = { onAutoLockChange(0); showAutoLockDialog = false })
                }
            },
            confirmButton = {
                TextButton(onClick = { showAutoLockDialog = false }) { Text("Close") }
            }
        )
    }

    // 3. Change Master Password Dialog
    if (showChangePasswordDialog) {
        var oldPassword by remember { mutableStateOf("") }
        var newPassword by remember { mutableStateOf("") }
        var confirmNewPassword by remember { mutableStateOf("") }
        var errorMsg by remember { mutableStateOf<String?>(null) }
        var isWorking by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!isWorking) showChangePasswordDialog = false },
            title = { Text("Change Master Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("This will decrypt and re-encrypt your entire database with the new key material. Please do not close the app during the change.", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    OutlinedTextField(
                        value = oldPassword,
                        onValueChange = { oldPassword = it; errorMsg = null },
                        label = { Text("Current Master Password") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("change_old_pwd")
                    )
                    OutlinedTextField(
                        value = newPassword,
                        onValueChange = { newPassword = it; errorMsg = null },
                        label = { Text("New Master Password") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("change_new_pwd")
                    )
                    OutlinedTextField(
                        value = confirmNewPassword,
                        onValueChange = { confirmNewPassword = it; errorMsg = null },
                        label = { Text("Confirm New Password") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("change_new_confirm_pwd")
                    )
                    if (errorMsg != null) {
                        Text(text = errorMsg!!, color = RedDanger, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newPassword.length < 8) {
                            errorMsg = "New password must be at least 8 characters."
                        } else if (newPassword != confirmNewPassword) {
                            errorMsg = "New passwords do not match."
                        } else {
                            isWorking = true
                            scope.launch {
                                val success = onChangeMasterPassword(oldPassword, newPassword)
                                isWorking = false
                                if (success) {
                                    showChangePasswordDialog = false
                                    snackbarHostState.showSnackbar("Master password changed successfully.")
                                } else {
                                    errorMsg = "Incorrect current password."
                                }
                            }
                        }
                    },
                    enabled = !isWorking,
                    modifier = Modifier.testTag("change_pwd_submit")
                ) {
                    Text(if (isWorking) "Encrypting..." else "Change")
                }
            },
            dismissButton = {
                TextButton(onClick = { showChangePasswordDialog = false }, enabled = !isWorking) {
                    Text("Cancel")
                }
            }
        )
    }

    // 4. Export Backup Dialog
    if (showExportDialog) {
        var password by remember { mutableStateOf("") }
        var exportedPayload by remember { mutableStateOf<String?>(null) }
        var errorMsg by remember { mutableStateOf<String?>(null) }
        var isWorking by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text("Export Encrypted Backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (exportedPayload == null) {
                        Text("Create an encrypted backup payload. Enter your master password (or a custom export password) to encrypt the backup.", style = MaterialTheme.typography.bodySmall)
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it; errorMsg = null },
                            label = { Text("Encryption Password") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("export_password_input")
                        )
                        if (errorMsg != null) {
                            Text(text = errorMsg!!, color = RedDanger, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Text("Secure encrypted backup payload generated! Copy and save it safely:", style = MaterialTheme.typography.bodySmall)
                        OutlinedTextField(
                            value = exportedPayload!!,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Encrypted Backup Data") },
                            maxLines = 6,
                            modifier = Modifier.fillMaxWidth().testTag("exported_payload_text")
                        )
                    }
                }
            },
            confirmButton = {
                if (exportedPayload == null) {
                    Button(
                        onClick = {
                            if (password.length < 4) {
                                errorMsg = "Password must be at least 4 characters."
                            } else {
                                isWorking = true
                                scope.launch {
                                    val payload = onExportBackup(password)
                                    isWorking = false
                                    if (payload != null) {
                                        exportedPayload = payload
                                    } else {
                                        errorMsg = "Failed to export backup."
                                    }
                                }
                            }
                        },
                        enabled = !isWorking,
                        modifier = Modifier.testTag("export_backup_submit")
                    ) {
                        Text(if (isWorking) "Generating..." else "Export")
                    }
                } else {
                    Button(
                        onClick = {
                            onThemeChange(currentTheme) // trigger quick state refresh
                            showExportDialog = false
                            scope.launch {
                                snackbarHostState.showSnackbar("Backup successfully generated!")
                            }
                        },
                        modifier = Modifier.testTag("export_backup_close")
                    ) {
                        Text("Finished")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showExportDialog = false }) {
                    Text(if (exportedPayload == null) "Cancel" else "Dismiss")
                }
            }
        )
    }

    // 5. Import Backup Dialog
    if (showImportDialog) {
        var password by remember { mutableStateOf("") }
        var backupPayload by remember { mutableStateOf("") }
        var errorMsg by remember { mutableStateOf<String?>(null) }
        var isWorking by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!isWorking) showImportDialog = false },
            title = { Text("Import Encrypted Backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Paste the encrypted backup payload and enter the backup's decryption password. Valid imported records will merge with your active database.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = backupPayload,
                        onValueChange = { backupPayload = it; errorMsg = null },
                        label = { Text("Encrypted Backup Payload") },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth().testTag("import_payload_input")
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; errorMsg = null },
                        label = { Text("Decryption Password") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("import_password_input")
                    )
                    if (errorMsg != null) {
                        Text(text = errorMsg!!, color = RedDanger, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (backupPayload.isBlank() || password.isBlank()) {
                            errorMsg = "Both fields are required."
                        } else {
                            isWorking = true
                            scope.launch {
                                val success = onImportBackup(password, backupPayload.trim())
                                isWorking = false
                                if (success) {
                                    showImportDialog = false
                                    snackbarHostState.showSnackbar("Backup successfully imported and merged.")
                                } else {
                                    errorMsg = "Incorrect decryption password or corrupted backup payload."
                                }
                            }
                        }
                    },
                    enabled = !isWorking,
                    modifier = Modifier.testTag("import_backup_submit")
                ) {
                    Text(if (isWorking) "Decrypting..." else "Import")
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }, enabled = !isWorking) {
                    Text("Cancel")
                }
            }
        )
    }

    // 6. About Dialog
    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("About Password Vault") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = "Security Specifications:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text(text = "• Local Database: Room SQLite Engine", style = MaterialTheme.typography.bodyMedium)
                    Text(text = "• Key Derivation: PBKDF2 with HMAC-SHA256 (10,000 iterations)", style = MaterialTheme.typography.bodyMedium)
                    Text(text = "• Symmetric Cipher: AES-256 in GCM (Galois/Counter Mode)", style = MaterialTheme.typography.bodyMedium)
                    Text(text = "• Zero-Trust Design: Master keys are never persisted. They are cached solely in-memory inside StateFlow and completely wiped upon locking or auto-locking.", style = MaterialTheme.typography.bodyMedium)
                    Text(text = "• Hardware Security: Device credentials are encrypted via Android Keystore TEE/HSM.", style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(text = "Version: 1.0 (Production Ready)", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                }
            },
            confirmButton = {
                Button(onClick = { showAboutDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
fun SettingsRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    testTag: String
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(text = title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                }
            }
            Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null, tint = Color.Gray)
        }
    }
}

@Composable
fun ThemeOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
fun AutoLockOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}
