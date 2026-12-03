package com.ascend.workout.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.health.connect.client.PermissionController
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ascend.workout.data.security.BiometricCapability
import com.ascend.workout.ui.viewmodel.ProgressAndLibraryViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets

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

        SettingsProfileAndUnitsCard(
            weightUnit = settings.weightUnit,
            onEditPhysiqueProfile = onEditPhysiqueProfile,
            onSelectWeightUnit = viewModel::setWeightUnit
        )

        SettingsTimerAndThemeCard(
            settings = settings,
            onSelectDefaultRestSeconds = viewModel::setDefaultRestSeconds,
            onSelectThemeMode = viewModel::setThemeMode,
            onToggleDynamicColor = viewModel::setDynamicColorEnabled,
            onToggleAmoledBackground = viewModel::setAmoledBackgroundEnabled,
            onToggleTimerSound = viewModel::setTimerSoundEnabled,
            onToggleTimerVibration = viewModel::setTimerVibrationEnabled
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        SettingsHydrationCard(
            settings = settings,
            onOpenWaterCalculator = onOpenWaterCalculator
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        SettingsSecurityCard(
            appLockEnabled = settings.appLockEnabled,
            biometricLockEnabled = settings.biometricLockEnabled,
            biometricCapability = biometricCapability,
            onToggleAppLock = { wantEnabled ->
                if (wantEnabled) {
                    showSetupPinDialog = true
                } else {
                    showDisableLockDialog = true
                }
            },
            onToggleBiometricLock = viewModel::setBiometricLockEnabled,
            onChangeBackupPinClick = { showChangePinDialog = true }
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        SettingsHealthConnectCard(
            healthStatus = healthStatus,
            healthPermissionsGranted = healthPermissionsGranted,
            healthConnectAutoSync = settings.healthConnectAutoSync,
            isHealthSyncing = isHealthSyncing,
            healthSyncFeedback = healthSyncFeedback,
            onToggleAutoSync = viewModel::setHealthConnectAutoSync,
            onGrantAccessClick = {
                healthPermissionLauncher.launch(viewModel.requiredHealthPermissions)
            },
            onSyncNowClick = viewModel::syncHealthConnectNow
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        SettingsBackupFooter(
            backupFeedback = backupFeedback,
            onExportBackupClick = {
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
            onImportBackupClick = {
                openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            }
        )

        Spacer(Modifier.height(16.dp))
    }
}


