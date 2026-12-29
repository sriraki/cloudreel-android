package com.cloudreel.mobile.ui.relay

import com.cloudreel.mobile.ui.components.TwoPane
import com.cloudreel.mobile.ui.components.sideInsets
import com.cloudreel.mobile.ui.components.isPhoneSideways
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cloudreel.mobile.R
import com.cloudreel.mobile.theme.ErrorRed
import com.cloudreel.mobile.theme.SuccessGreen
import com.cloudreel.mobile.ui.components.BottomActionBar
import com.cloudreel.mobile.ui.components.contentWidth
import com.cloudreel.mobile.ui.components.CloudReelInputField
import com.cloudreel.mobile.ui.components.CloudReelTopBar
import com.cloudreel.mobile.ui.components.ConfirmDialog
import com.cloudreel.mobile.ui.components.GradientButton
import com.cloudreel.mobile.ui.components.SecondaryButton
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.delay

/**
 * Share mobile data: this phone gives a reporter's live stream an extra connection.
 * Enter or scan the reporter's relay code, confirm, then see the connection until Disconnect.
 */
@Composable
fun RelayScreen(
    onNavigateBack: () -> Unit
) {
    // Letters and digits only; the field draws the dash.
    var reporterCode by rememberSaveable { mutableStateOf("") }
    var isConfirming by rememberSaveable { mutableStateOf(false) }
    var isConnected by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .sideInsets()
    ) {
        CloudReelTopBar(
            title = stringResource(R.string.relay_title),
            onBackClick = onNavigateBack
        )
        if (isConnected) {
            ConnectedToReporter(reporterCode = formatRelayCode(reporterCode), onDisconnect = { isConnected = false })
        } else {
            EnterReporterCode(
                reporterCode = reporterCode,
                onCodeChange = { reporterCode = relayCodeCharacters(it) },
                onContinue = { isConfirming = true }
            )
        }
    }

    if (isConfirming) {
        ConfirmDialog(
            title = "Connect to ${formatRelayCode(reporterCode)}?",
            message = "Your mobile data will help send the reporter's video.",
            confirmText = "Connect",
            onConfirm = {
                isConfirming = false
                isConnected = true
            },
            onDismiss = { isConfirming = false }
        )
    }
}

@Composable
private fun ColumnScope.EnterReporterCode(
    reporterCode: String,
    onCodeChange: (String) -> Unit,
    onContinue: () -> Unit
) {
    val context = LocalContext.current
    // The name the user gave this phone in Android settings, else its model.
    var phoneName by rememberSaveable {
        mutableStateOf(Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME) ?: Build.MODEL)
    }

    val explanation: @Composable () -> Unit = {
        Text(
            "This device will send part of a reporter's live video over your mobile data, so their stream doesn't drop. Your camera isn't used.",
            style = MaterialTheme.typography.bodyLarge
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Enter the relay code shown on the reporter's screen, or scan its QR code. Keep both devices on the same Wi-Fi.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    val codeField: @Composable () -> Unit = {
        CloudReelInputField(
            value = reporterCode,
            onValueChange = onCodeChange,
            label = "Relay code",
            placeholder = "e.g. 3LVQ-BWU6",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
            visualTransformation = RelayCodeTransformation
        )
        Spacer(Modifier.height(12.dp))
        SecondaryButton(
            text = "Scan QR code",
            leadingIcon = Icons.Default.QrCodeScanner,
            onClick = {
                // Google's scanner runs in Play services, so this app needs no camera permission.
                val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
                GmsBarcodeScanning.getClient(context, options).startScan()
                    .addOnSuccessListener { barcode -> barcode.rawValue?.let(onCodeChange) }
                    .addOnFailureListener { Toast.makeText(context, "Couldn't open the scanner. Type the code instead.", Toast.LENGTH_SHORT).show() }
            }
        )
    }
    val nameField: @Composable () -> Unit = {
        CloudReelInputField(
            value = phoneName,
            onValueChange = { phoneName = it },
            label = "Name the reporter will see"
        )
    }
    val mobileDataNote: @Composable () -> Unit = {
        Text(
            "Uses your mobile data. You can stop any time.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
    }
    val continueButton: @Composable ColumnScope.() -> Unit = {
        GradientButton(text = "Continue", onClick = onContinue, enabled = isCompleteRelayCode(reporterCode))
    }

    if (isPhoneSideways()) {
        TwoPane(
            start = {
                Column { explanation() }
                Spacer(Modifier.height(16.dp))
                nameField()
            },
            end = {
                codeField()
                Spacer(Modifier.height(8.dp))
                mobileDataNote()
            },
            footer = continueButton
        )
        return
    }
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .contentWidth()
            .padding(horizontal = 16.dp)
    ) {
        explanation()
        Spacer(Modifier.height(20.dp))
        codeField()
        Spacer(Modifier.height(20.dp))
        nameField()
        Spacer(Modifier.height(16.dp))
    }
    BottomActionBar {
        continueButton()
        mobileDataNote()
    }
}

@Composable
private fun ColumnScope.ConnectedToReporter(reporterCode: String, onDisconnect: () -> Unit) {
    val context = LocalContext.current
    var isOnWifi by remember { mutableStateOf(false) }
    var hasMobileData by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            isOnWifi = context.hasNetwork(NetworkCapabilities.TRANSPORT_WIFI)
            hasMobileData = context.hasNetwork(NetworkCapabilities.TRANSPORT_CELLULAR)
            delay(3000)
        }
    }

    val reporter: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text("Connected to", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Reporter's device · $reporterCode", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            // shortcut: no bonding link yet, so this always waits; show the reporter's live state once the server reports it.
            Text("Waiting for the reporter to go live", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    val connection: @Composable () -> Unit = {
        StatusLine("Visible to the reporter on Wi-Fi", isOk = isOnWifi)
        StatusLine("Mobile data", isOk = hasMobileData)
        StatusLine("Reporter connected", isOk = false)
        ValueLine("Sent to the server", "0.0 MB")
        ValueLine("Received from the server", "0.0 MB")
        if (!hasMobileData) {
            Text(
                "No mobile data on this device. Turn on mobile data so it can be shared.",
                style = MaterialTheme.typography.bodyMedium,
                color = ErrorRed
            )
        }
    }
    val disconnectButton: @Composable ColumnScope.() -> Unit = {
        Button(
            onClick = onDisconnect,
            colors = ButtonDefaults.buttonColors(containerColor = ErrorRed, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth().height(54.dp)
        ) { Text("Disconnect", fontWeight = FontWeight.Bold) }
    }

    if (isPhoneSideways()) {
        TwoPane(
            start = { reporter() },
            end = { Column(verticalArrangement = Arrangement.spacedBy(14.dp)) { connection() } },
            footer = disconnectButton
        )
        return
    }
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .contentWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        reporter()
        connection()
    }
    BottomActionBar(disconnectButton)
}

@Composable
private fun StatusLine(label: String, isOk: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Box(Modifier.size(10.dp).clip(CircleShape).background(if (isOk) SuccessGreen else ErrorRed))
    }
}

@Composable
private fun ValueLine(label: String, value: String) {
    Row {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

@Suppress("DEPRECATION") // allNetworks: a relay checks every connected network, not only the default one.
private fun Context.hasNetwork(transport: Int): Boolean {
    val manager = getSystemService(ConnectivityManager::class.java)
    return manager.allNetworks.any { manager.getNetworkCapabilities(it)?.hasTransport(transport) == true }
}
