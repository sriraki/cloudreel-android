package com.cloudreel.mobile.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.cloudreel.mobile.theme.LocalThemeController

/**
 * For screens that are dark in both themes (the splash, the camera, a meeting, the clip preview): a black navigation bar and light
 * icons in both system bars. The theme's own look comes back when the screen closes.
 */
@Suppress("DEPRECATION") // navigationBarColor still colours a three-button bar, which is where it shows.
@Composable
fun DarkSystemBars() {
    val view = LocalView.current
    val isDarkTheme = LocalThemeController.current.isDark
    val themeColor = MaterialTheme.colorScheme.background.toArgb()
    DisposableEffect(view, isDarkTheme) {
        val window = view.context.findWindow()
        val insets = window?.let { WindowCompat.getInsetsController(it, view) }
        window?.navigationBarColor = Color.BLACK
        insets?.isAppearanceLightNavigationBars = false
        insets?.isAppearanceLightStatusBars = false
        onDispose {
            window?.navigationBarColor = themeColor
            insets?.isAppearanceLightNavigationBars = !isDarkTheme
            insets?.isAppearanceLightStatusBars = !isDarkTheme
        }
    }
}

private tailrec fun Context.findWindow(): android.view.Window? = when (this) {
    is Activity -> window
    is ContextWrapper -> baseContext.findWindow()
    else -> null
}
