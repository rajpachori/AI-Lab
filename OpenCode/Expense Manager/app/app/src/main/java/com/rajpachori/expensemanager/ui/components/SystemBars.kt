package com.rajpachori.expensemanager.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat

/**
 * The blue app bar needs white status-bar icons, while Login and Terms keep the
 * default dark icons on their light background. Calling this from a screen switches
 * them for as long as that screen is composed and restores the previous setting on
 * the way out, so no screen has to know what came before it.
 */
@Composable
fun WhiteStatusBarIcons() {
    val view = LocalView.current
    val context = LocalContext.current
    if (view.isInEditMode) return

    DisposableEffect(view) {
        val activity = context.findActivity()
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window
        val window = dialogWindow ?: activity?.window
        if (window == null) {
            onDispose { }
        } else {
            val controller = WindowCompat.getInsetsController(window, view)
            val wasLight = controller.isAppearanceLightStatusBars
            controller.isAppearanceLightStatusBars = false
            onDispose { controller.isAppearanceLightStatusBars = wasLight }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
