package com.cloudreel.mobile.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cloudreel.mobile.theme.ErrorRed

private val DIALOG_BUTTON_HEIGHT = 44.dp

/**
 * Every confirm popup in the app: a title, one plain line, then Cancel (outlined) and the action
 * (brand gradient, or red when it stops or deletes something) side by side.
 */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissText: String = "Cancel",
    isDestructive: Boolean = false
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SecondaryButton(
                    text = dismissText,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    height = DIALOG_BUTTON_HEIGHT,
                    cornerRadius = DIALOG_BUTTON_HEIGHT / 2
                )
                if (isDestructive) {
                    Button(
                        onClick = onConfirm,
                        colors = ButtonDefaults.buttonColors(containerColor = ErrorRed, contentColor = Color.White),
                        shape = RoundedCornerShape(DIALOG_BUTTON_HEIGHT / 2),
                        modifier = Modifier.weight(1f).height(DIALOG_BUTTON_HEIGHT)
                    ) { Text(confirmText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
                } else {
                    GradientButton(
                        text = confirmText,
                        onClick = onConfirm,
                        modifier = Modifier.weight(1f),
                        height = DIALOG_BUTTON_HEIGHT,
                        cornerRadius = DIALOG_BUTTON_HEIGHT / 2
                    )
                }
            }
        }
    )
}
