package com.ascend.workout.ui.screens

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ascend.workout.data.preferences.AppSettings
import com.ascend.workout.data.security.BiometricCapability
import com.ascend.workout.domain.model.AppThemeMode
import com.ascend.workout.domain.model.WeightUnit
import com.ascend.workout.domain.util.WaterCalculator
import com.ascend.workout.health.HealthConnectStatus
import com.ascend.workout.ui.components.TermInfoButton

private val REST_TIMER_OPTIONS = listOf(60, 90, 120, 150)

@Composable
internal fun SettingsProfileAndUnitsCard(
    weightUnit: WeightUnit,
    onEditPhysiqueProfile: () -> Unit,
    onSelectWeightUnit: (WeightUnit) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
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
                        selected = weightUnit == unit,
                        onClick = { onSelectWeightUnit(unit) },
                        label = { Text("${unit.label.uppercase()} / ${unit.lengthLabel}") }
                    )
                }
            }
        }
    }
}

@Composable
internal fun SettingsTimerAndThemeCard(
    settings: AppSettings,
    onSelectDefaultRestSeconds: (Int) -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onToggleAmoledBackground: (Boolean) -> Unit,
    onToggleTimerSound: (Boolean) -> Unit,
    onToggleTimerVibration: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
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
                        onClick = { onSelectDefaultRestSeconds(sec) },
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
                        onClick = { onSelectThemeMode(mode) },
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
                    onCheckedChange = onToggleDynamicColor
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
                onCheckedChange = onToggleAmoledBackground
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
                onCheckedChange = onToggleTimerSound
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
                onCheckedChange = onToggleTimerVibration
            )
        }
    }
}

@Composable
internal fun SettingsHydrationCard(
    settings: AppSettings,
    onOpenWaterCalculator: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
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
}

@Composable
internal fun SettingsSecurityCard(
    appLockEnabled: Boolean,
    biometricLockEnabled: Boolean,
    biometricCapability: BiometricCapability,
    onToggleAppLock: (Boolean) -> Unit,
    onToggleBiometricLock: (Boolean) -> Unit,
    onChangeBackupPinClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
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
                    if (appLockEnabled) {
                        "Locks when minimized or relaunched"
                    } else {
                        "Protect workout logs with fingerprint + backup PIN"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = appLockEnabled,
                onCheckedChange = onToggleAppLock
            )
        }

        if (appLockEnabled) {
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
                    checked = biometricLockEnabled && biometricCapability == BiometricCapability.AVAILABLE,
                    enabled = biometricCapability == BiometricCapability.AVAILABLE,
                    onCheckedChange = onToggleBiometricLock
                )
            }

            OutlinedButton(
                onClick = onChangeBackupPinClick,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Change Backup PIN")
            }
        }
    }
}

@Composable
internal fun SettingsHealthConnectCard(
    healthStatus: HealthConnectStatus,
    healthPermissionsGranted: Boolean,
    healthConnectAutoSync: Boolean,
    isHealthSyncing: Boolean,
    healthSyncFeedback: String?,
    onToggleAutoSync: (Boolean) -> Unit,
    onGrantAccessClick: () -> Unit,
    onSyncNowClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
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
                checked = healthConnectAutoSync,
                enabled = healthStatus == HealthConnectStatus.AVAILABLE,
                onCheckedChange = onToggleAutoSync
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (healthStatus == HealthConnectStatus.AVAILABLE && !healthPermissionsGranted) {
                FilledTonalButton(
                    onClick = onGrantAccessClick,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Grant Access")
                }
            }
            OutlinedButton(
                onClick = onSyncNowClick,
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
}

@Composable
internal fun SettingsBackupFooter(
    backupFeedback: String?,
    onExportBackupClick: () -> Unit,
    onImportBackupClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onExportBackupClick,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Export JSON")
            }

            OutlinedButton(
                onClick = onImportBackupClick,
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
    }
}
