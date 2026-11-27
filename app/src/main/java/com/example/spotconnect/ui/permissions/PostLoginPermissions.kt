package com.example.spotconnect.ui.permissions

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.spotconnect.R
import com.example.spotconnect.ble.BlePermissions
import com.example.spotconnect.permissions.AppPermissions
import com.example.spotconnect.provider.LocalAppServices

/**
 * Asks for the permissions the signed-in app needs, once the user has reached Home.
 *
 * Home is where both signing in and finishing the welcome pages lead, so this is the first moment
 * after log-in/sign-in when a prompt cannot interrupt the gate or the onboarding pages. The request
 * covers everything the app needs — Bluetooth, notifications and physical activity — and is made
 * once per app process.
 *
 * If a Bluetooth permission was refused, nearby discovery cannot run, so a dialog explains what is
 * missing and points at the app's settings page.
 */
@Composable
fun PostLoginPermissions() {
    val context = LocalContext.current
    val discovery = LocalAppServices.current.discovery
    var showBluetoothDialog by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { _ ->
            if (BlePermissions.missingForDiscovery(context).isEmpty()) {
                // Discovery can start now instead of waiting for the next app open.
                discovery.recheckPermissions()
            } else {
                showBluetoothDialog = true
            }
        }

    LaunchedEffect(Unit) {
        val missing = AppPermissions.missing(context)
        if (missing.isEmpty()) {
            discovery.recheckPermissions()
            return@LaunchedEffect
        }
        if (PermissionPromptState.hasAsked) return@LaunchedEffect

        PermissionPromptState.hasAsked = true
        permissionLauncher.launch(missing)
    }

    LifecycleResumeEffect(Unit) {
        // The user may have granted or revoked a permission in Settings while the app was away.
        if (BlePermissions.missingForDiscovery(context).isEmpty()) discovery.recheckPermissions()
        onPauseOrDispose { }
    }

    if (showBluetoothDialog) {
        BluetoothPermissionDialog(
            onDismiss = { showBluetoothDialog = false },
            onOpenSettings = {
                showBluetoothDialog = false
                context.startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                    ),
                )
            },
        )
    }
}

/** Explains that nearby discovery needs Bluetooth, and points at where to restore it. */
@Composable
private fun BluetoothPermissionDialog(
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.bluetooth_permission_title)) },
        text = { Text(stringResource(R.string.bluetooth_permission_message)) },
        confirmButton = {
            TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.bluetooth_permission_settings)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.bluetooth_permission_not_now)) }
        },
    )
}

/** The prompt is shown once per app process, so coming back to Home does not ask again. */
private object PermissionPromptState {
    var hasAsked = false
}
