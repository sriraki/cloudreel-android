package com.cloudreel.mobile.ui.components

import androidx.compose.runtime.Composable

/** Go live without an account: offer Sign In. */
@Composable
fun SignInRequiredDialog(onSignIn: () -> Unit, onDismiss: () -> Unit) {
    ConfirmDialog(
        title = "Sign in to go live",
        message = "You need an account to go live.",
        confirmText = "Sign in",
        onConfirm = onSignIn,
        onDismiss = onDismiss,
        dismissText = "Not now"
    )
}

/** Signing out is confirmed, because going live needs the account again afterwards. */
@Composable
fun SignOutDialog(onSignOut: () -> Unit, onDismiss: () -> Unit) {
    ConfirmDialog(
        title = "Sign out?",
        message = "You'll need to sign in again to go live.",
        confirmText = "Sign out",
        onConfirm = onSignOut,
        onDismiss = onDismiss,
        isDestructive = true
    )
}
