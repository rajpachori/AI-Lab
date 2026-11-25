package com.rajpachori.expensemanager.ui.sms

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

private const val PrefsName = "sms_onboarding"
private const val KeyDisclosureShown = "disclosure_shown"
private const val KeyPermissionRequested = "permission_requested"

/**
 * Everything the tree needs to run the SMS onboarding: whether access is granted,
 * whether disclosure has been shown, and the correct follow-up action (ask again
 * while Android still offers a rationale, otherwise open system settings).
 */
data class SmsPermissionState(
    val granted: Boolean,
    val disclosureShown: Boolean,
    val enableSms: () -> Unit,
    val markDisclosureShown: () -> Unit,
)

@Composable
fun rememberSmsPermissionState(): SmsPermissionState {
    val context = LocalContext.current
    val preferences = remember(context) {
        context.getSharedPreferences(PrefsName, Context.MODE_PRIVATE)
    }
    var granted by remember { mutableStateOf(context.hasReadSmsPermission()) }
    var disclosureShown by remember {
        mutableStateOf(preferences.getBoolean(KeyDisclosureShown, false))
    }
    var permissionRequested by remember {
        mutableStateOf(preferences.getBoolean(KeyPermissionRequested, false))
    }
    var canAskAgain by remember { mutableStateOf(context.shouldShowRationale()) }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { result ->
        granted = result
        canAskAgain = context.shouldShowRationale()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        // Covers returning from the system permission dialog or app settings.
        granted = context.hasReadSmsPermission()
        canAskAgain = context.shouldShowRationale()
    }

    val requestPermission = {
        permissionRequested = true
        preferences.edit().putBoolean(KeyPermissionRequested, true).apply()
        launcher.launch(Manifest.permission.READ_SMS)
    }

    val openSettings = {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    return SmsPermissionState(
        granted = granted,
        disclosureShown = disclosureShown,
        enableSms = {
            if (!permissionRequested || canAskAgain) requestPermission() else openSettings()
        },
        markDisclosureShown = {
            disclosureShown = true
            preferences.edit().putBoolean(KeyDisclosureShown, true).apply()
        },
    )
}

private fun Context.hasReadSmsPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.READ_SMS) ==
        PackageManager.PERMISSION_GRANTED

private fun Context.shouldShowRationale(): Boolean {
    val activity = findActivity() ?: return false
    return ActivityCompat.shouldShowRequestPermissionRationale(
        activity,
        Manifest.permission.READ_SMS,
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
