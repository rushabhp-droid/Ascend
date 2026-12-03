package com.ascend.workout.ui.screens

import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.health.connect.client.PermissionController
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ascend.workout.data.security.BiometricCapability
import com.ascend.workout.domain.model.AppThemeMode
import com.ascend.workout.domain.model.WeightUnit
import com.ascend.workout.domain.security.PinHasher
import com.ascend.workout.domain.util.WaterCalculator
import com.ascend.workout.health.HealthConnectStatus
import com.ascend.workout.ui.components.TermInfoButton
import com.ascend.workout.ui.viewmodel.ProgressAndLibraryViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets

private val REST_TIMER_OPTIONS = listOf(60, 90, 120, 150)
private const val MAX_BACKUP_READ_BYTES = 10 * 1024 * 1024

private sealed interface BackupReadOutcome {
    data class Content(val text: String) : BackupReadOutcome
    data class Failure(val message: String) : BackupReadOutcome
}

private fun readBoundedUtf8Text(stream: InputStream, maxBytes: Int = MAX_BACKUP_READ_BYTES): BackupReadOutcome {
    val buffer = ByteArray(8192)
    val output = ByteArrayOutputStream()
    var total = 0
    while (true) {
        val read = stream.read(buffer)
        if (read <= 0) break
        total += read
        if (total > maxBytes) {
            return BackupReadOutcome.Failure("Backup file exceeds the 10 MB size limit.")
        }
        output.write(buffer, 0, read)
    }
    return BackupReadOutcome.Content(output.toString(StandardCharsets.UTF_8.name()))
}

@Composable
fun SettingsSheetContent(
    viewModel: ProgressAndLibraryViewModel,
    onEditPhysiqueProfile: () -> Unit,
    onOpenWaterCalculator: () -> Unit = {}
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val healthStatus by viewModel.healthStatus.collectAsStateWithLifecycle()
    val healthPermissionsGranted by viewModel.healthPermissionsGranted.collectAsStateWithLifecycle()
    val healthSyncFeedback by viewModel.healthSyncFeedback.collectAsStateWithLifecycle()
    val isHealthSyncing by viewModel.isHealthSyncing.collectAsStateWithLifecycle()
    val backupPreview by viewModel.backupPreview.collectAsStateWithLifecycle()
    val backupFeedback by viewModel.backupFeedback.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val scope = rememberCoroutineScope()

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        readBoundedUtf8Text(stream)
                    } ?: BackupReadOutcome.Failure("Unable to read selected backup file.")
                }.getOrElse {
                    BackupReadOutcome.Failure("Unable to read selected backup file.")
                }
            }
            when (outcome) {
                is BackupReadOutcome.Content -> viewModel.previewBackupJson(outcome.text)
                is BackupReadOutcome.Failure -> viewModel.setBackupError(outcome.message)
            }
        }
    }

    val healthPermissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) {
        viewModel.refreshHealthConnectState()
    }

    LaunchedEffect(Unit) {
        viewModel.refreshHealthConnectState()
    }

    val appLockManager = remember(viewModel) { viewModel.getAppLockManager() }
    val biometricCapability by produceState(initialValue = BiometricCapability.UNAVAILABLE, context, appLockManager) {
        value = withContext(Dispatchers.IO) { appLockManager.getBiometricCapability(context) }
    }

    var showSetupPinDialog by remember { mutableStateOf(false) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var showDisableLockDialog by remember { mutableStateOf(false) }

    backupPreview?.let { snapshot ->
        AlertDialog(
            onDismissRequest = viewModel::dismissBackupPreview,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Restore Backup (v${snapshot.schemaVersion})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Found ${snapshot.exercises.size} exercise(s), ${snapshot.routines.size} routine(s), " +
                            "${snapshot.workoutSessions.size} workout session(s), ${snapshot.bodyMetrics.size} body metric log(s), and ${snapshot.waterLogs.size} water log(s).",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Merge adds only missing entries. Replace All erases current local workout data before importing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(onClick = { viewModel.restoreBackup(snapshot, replaceAll = false) }) {
                    Text("Merge")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = viewModel::dismissBackupPreview) {
                        Text("Cancel")
                    }
                    OutlinedButton(onClick = { viewModel.restoreBackup(snapshot, replaceAll = true) }) {
                        Text("Replace All", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        )
    }

    if (showSetupPinDialog) {
        SetupBackupPinDialog(
            canUseBiometric = biometricCapability == BiometricCapability.AVAILABLE,
            onDismiss = { showSetupPinDialog = false },
            onConfirm = { pin, useBio ->
                viewModel.enableAppLock(pin, useBio)
                showSetupPinDialog = false
            }
        )
    }

    if (showChangePinDialog) {
        ChangeBackupPinDialog(
            onDismiss = { showChangePinDialog = false },
            pinCooldownSeconds = viewModel::pinCooldownSeconds,
            onSubmit = { currentPin, newPin ->
                val ok = viewModel.updateBackupPin(currentPin, newPin)
                if (ok) showChangePinDialog = false
                ok
            }
        )
    }

    if (showDisableLockDialog) {
        VerifyPinToDisableDialog(
            canUseBiometric = settings.biometricLockEnabled &&
                biometricCapability == BiometricCapability.AVAILABLE &&
                activity != null,
            onDismiss = { showDisableLockDialog = false },
            pinCooldownSeconds = viewModel::pinCooldownSeconds,
            onVerifyPin = { currentPin ->
                val ok = viewModel.disableAppLockWithPin(currentPin)
                if (ok) showDisableLockDialog = false
                ok
            },
            onTriggerBiometric = {
                val host = activity ?: return@VerifyPinToDisableDialog
                appLockManager.launchBiometricPrompt(
                    activity = host,
                    title = "Disable App Lock",
                    subtitle = "Confirm fingerprint to turn off App Lock",
                    onAuthenticated = {
                        viewModel.disableAppLockAfterBiometric()
                        showDisableLockDialog = false
                    },
                    onFallbackToPin = {},
                    onErrorMessage = {}
                )
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.titleLarge)

        FilledTonalButton(
            onClick = onEditPhysiqueProfile,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.PersonOutline, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Edit Physique & Goals Profile")
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Units",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                WeightUnit.entries.forEach { unit ->
                    FilterChip(
                        selected = settings.weightUnit == unit,
                        onClick = { viewModel.setWeightUnit(unit) },
                        label = { Text("${unit.label.uppercase()} / ${unit.lengthLabel}") }
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Default Rest Timer",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                REST_TIMER_OPTIONS.forEach { sec ->
                    FilterChip(
                        selected = settings.defaultRestSeconds == sec,
                        onClick = { viewModel.setDefaultRestSeconds(sec) },
                        label = { Text("${sec}s") }
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Appearance",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.themeMode == mode,
                        onClick = { viewModel.setThemeMode(mode) },
                        label = { Text(mode.displayName) }
                    )
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Material You Color Scheme")
                    Text(
                        text = if (settings.dynamicColorEnabled) {
                            "Default — dynamic colors from your wallpaper"
                        } else {
                            "Using Ascend tonal fallback palette"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.dynamicColorEnabled,
                    onCheckedChange = viewModel::setDynamicColorEnabled
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text("AMOLED Background")
                    TermInfoButton(
                        term = "AMOLED Background",
                        explanation = "Switches dark mode surfaces to pure black to reduce OLED pixel power draw while preserving your Material You accent colors."
                    )
                }
                Text(
                    text = "Use pure black canvas in dark mode",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = settings.amoledBackgroundEnabled,
                onCheckedChange = viewModel::setAmoledBackgroundEnabled
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Rest Timer Sound")
            Switch(
                checked = settings.timerSoundEnabled,
                onCheckedChange = viewModel::setTimerSoundEnabled
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Rest Timer Vibration")
            Switch(
                checked = settings.timerVibrationEnabled,
                onCheckedChange = viewModel::setTimerVibrationEnabled
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Hydration",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Water Intake Calculator & Reminders")
                    val goalLabel = WaterCalculator.formatTotalVolume(settings.waterDailyGoalMl, settings.weightUnit)
                    val reminderLabel = if (settings.waterReminderEnabled) {
                        "Reminders every ${settings.waterReminderIntervalMinutes}m"
                    } else {
                        "Reminders off"
                    }
                    Text(
                        text = "Goal: $goalLabel · $reminderLabel",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(onClick = onOpenWaterCalculator) {
                    Icon(Icons.Rounded.WaterDrop, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Configure")
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "Security",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("App Lock (Fingerprint & PIN)")
                    Text(
                        if (settings.appLockEnabled) {
                            "Locks when minimized or relaunched"
                        } else {
                            "Protect workout logs with fingerprint + backup PIN"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.appLockEnabled,
                    onCheckedChange = { wantEnabled ->
                        if (wantEnabled) {
                            showSetupPinDialog = true
                        } else {
                            showDisableLockDialog = true
                        }
                    }
                )
            }

            if (settings.appLockEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Fingerprint Unlock")
                        val bioStatus = when (biometricCapability) {
                            BiometricCapability.AVAILABLE -> "Biometric prompt enabled with PIN backup"
                            BiometricCapability.NONE_ENROLLED -> "No fingerprint enrolled on device — using PIN"
                            BiometricCapability.UNAVAILABLE -> "Biometric hardware unavailable — using PIN"
                        }
                        Text(
                            bioStatus,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.biometricLockEnabled && biometricCapability == BiometricCapability.AVAILABLE,
                        enabled = biometricCapability == BiometricCapability.AVAILABLE,
                        onCheckedChange = viewModel::setBiometricLockEnabled
                    )
                }

                OutlinedButton(
                    onClick = { showChangePinDialog = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Change Backup PIN")
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "Health Connect & Smartwatch Sync",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            val statusLabel = when (healthStatus) {
                HealthConnectStatus.AVAILABLE -> if (healthPermissionsGranted) {
                    "Connected on-device — workouts & watch weights ready"
                } else {
                    "Available on-device (offline IPC, zero cloud upload)"
                }
                HealthConnectStatus.UPDATE_REQUIRED -> "Health Connect app needs update on this device"
                HealthConnectStatus.UNAVAILABLE -> "Health Connect is unavailable on this device"
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Auto-sync Workouts & Weight")
                    Text(
                        statusLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.healthConnectAutoSync,
                    enabled = healthStatus == HealthConnectStatus.AVAILABLE,
                    onCheckedChange = viewModel::setHealthConnectAutoSync
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (healthStatus == HealthConnectStatus.AVAILABLE && !healthPermissionsGranted) {
                    FilledTonalButton(
                        onClick = {
                            healthPermissionLauncher.launch(viewModel.requiredHealthPermissions)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Grant Access")
                    }
                }
                OutlinedButton(
                    onClick = viewModel::syncHealthConnectNow,
                    enabled = healthStatus == HealthConnectStatus.AVAILABLE && !isHealthSyncing,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Sync, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isHealthSyncing) "Syncing..." else "Sync Now")
                }
            }

            healthSyncFeedback?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    scope.launch {
                        val jsonPayload = viewModel.exportBackupJson()
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/json"
                            putExtra(Intent.EXTRA_SUBJECT, "Ascend Workout Backup")
                            putExtra(Intent.EXTRA_TEXT, jsonPayload)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Export Ascend JSON Backup"))
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Export JSON")
            }

            OutlinedButton(
                onClick = { openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Restore, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Import JSON")
            }
        }

        backupFeedback?.let { msg ->
            Text(
                text = msg,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SetupBackupPinDialog(
    canUseBiometric: Boolean,
    onDismiss: () -> Unit,
    onConfirm: suspend (String, Boolean) -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var useBiometric by remember(canUseBiometric) { mutableStateOf(canUseBiometric) }
    var error by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
        title = { Text("Set Backup PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Choose a ${PinHasher.MIN_PIN_LENGTH}–${PinHasher.MAX_PIN_LENGTH} digit PIN as a backup when fingerprint isn't used.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { input ->
                        pin = input.filter(Char::isDigit).take(PinHasher.MAX_PIN_LENGTH)
                        error = null
                    },
                    label = { Text("Backup PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { input ->
                        confirmPin = input.filter(Char::isDigit).take(PinHasher.MAX_PIN_LENGTH)
                        error = null
                    },
                    label = { Text("Confirm PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (canUseBiometric) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Use Fingerprint Unlock")
                        Switch(checked = useBiometric, onCheckedChange = { useBiometric = it })
                    }
                }
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving,
                onClick = {
                    when {
                        !PinHasher.isValidPinFormat(pin) ->
                            error = "PIN must be ${PinHasher.MIN_PIN_LENGTH}–${PinHasher.MAX_PIN_LENGTH} digits."
                        pin != confirmPin ->
                            error = "PINs do not match."
                        else -> {
                            isSaving = true
                            scope.launch {
                                onConfirm(pin, useBiometric)
                                isSaving = false
                            }
                        }
                    }
                }
            ) { Text("Enable Lock") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ChangeBackupPinDialog(
    onDismiss: () -> Unit,
    pinCooldownSeconds: () -> Int,
    onSubmit: suspend (String, String) -> Boolean
) {
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
        title = { Text("Change Backup PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = currentPin,
                    onValueChange = {
                        currentPin = it.filter(Char::isDigit).take(PinHasher.MAX_PIN_LENGTH)
                        error = null
                    },
                    label = { Text("Current PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newPin,
                    onValueChange = {
                        newPin = it.filter(Char::isDigit).take(PinHasher.MAX_PIN_LENGTH)
                        error = null
                    },
                    label = { Text("New PIN (${PinHasher.MIN_PIN_LENGTH}–${PinHasher.MAX_PIN_LENGTH} digits)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = {
                        confirmPin = it.filter(Char::isDigit).take(PinHasher.MAX_PIN_LENGTH)
                        error = null
                    },
                    label = { Text("Confirm New PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving,
                onClick = {
                    val cooldown = pinCooldownSeconds()
                    when {
                        cooldown > 0 ->
                            error = "Too many attempts. Wait ${cooldown}s."
                        !PinHasher.isValidPinFormat(newPin) ->
                            error = "New PIN must be ${PinHasher.MIN_PIN_LENGTH}–${PinHasher.MAX_PIN_LENGTH} digits."
                        newPin != confirmPin ->
                            error = "New PINs do not match."
                        else -> {
                            isSaving = true
                            scope.launch {
                                val ok = onSubmit(currentPin, newPin)
                                isSaving = false
                                if (!ok) {
                                    val nextCooldown = pinCooldownSeconds()
                                    error = if (nextCooldown > 0) {
                                        "Too many attempts. Wait ${nextCooldown}s."
                                    } else {
                                        "Current PIN is incorrect."
                                    }
                                }
                            }
                        }
                    }
                }
            ) { Text("Update PIN") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun VerifyPinToDisableDialog(
    canUseBiometric: Boolean,
    onDismiss: () -> Unit,
    pinCooldownSeconds: () -> Int,
    onVerifyPin: suspend (String) -> Boolean,
    onTriggerBiometric: () -> Unit
) {
    var currentPin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var isVerifying by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
        title = { Text("Disable App Lock") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Verify your current PIN${if (canUseBiometric) " or fingerprint" else ""} to disable App Lock.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = currentPin,
                    onValueChange = {
                        currentPin = it.filter(Char::isDigit).take(PinHasher.MAX_PIN_LENGTH)
                        error = null
                    },
                    label = { Text("Current PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (canUseBiometric) {
                    TextButton(onClick = onTriggerBiometric) {
                        Text("Verify with Fingerprint")
                    }
                }
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isVerifying,
                onClick = {
                    val cooldown = pinCooldownSeconds()
                    if (cooldown > 0) {
                        error = "Too many attempts. Wait ${cooldown}s."
                        return@Button
                    }
                    isVerifying = true
                    scope.launch {
                        val ok = onVerifyPin(currentPin)
                        isVerifying = false
                        if (!ok) {
                            val nextCooldown = pinCooldownSeconds()
                            error = if (nextCooldown > 0) {
                                "Too many attempts. Wait ${nextCooldown}s."
                            } else {
                                "Incorrect PIN."
                            }
                        }
                    }
                }
            ) { Text("Disable") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
