package uk.ac.tees.mad.sharequick.station.beam

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import uk.ac.tees.mad.sharequick.capability.sharing.*
import uk.ac.tees.mad.sharequick.ui.theme.*
import uk.ac.tees.mad.sharequick.hub.entity.*

@Composable
fun TransferScreen(viewModel: TransferViewModel, onNavigateBack: () -> Unit) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        if (uiState is TransferUiState.Idle) viewModel.startTransfer(context)
    }

    TransferContent(
        uiState = uiState,
        filePayload = viewModel.filePayload,
        deviceName = viewModel.deviceName,
        transport = viewModel.transport,
        isSender = viewModel.isSender,
        onCancel = { viewModel.cancel(); onNavigateBack() },
        onBack = onNavigateBack
    )
}

@Composable
private fun TransferContent(
    uiState: TransferUiState,
    filePayload: FilePayload,
    deviceName: String,
    transport: String,
    isSender: Boolean,
    onCancel: () -> Unit,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }
            Text(
                text = if (isSender) "Sending File" else "Receiving File",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.padding(start = 4.dp)
            )
            Spacer(Modifier.weight(1f))
            Box(modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (isSender) VioletCore.copy(alpha = 0.15f) else CyanAccent.copy(alpha = 0.15f)).padding(horizontal = 10.dp, vertical = 4.dp)) {
                Text(if (isSender) "SENDER" else "RECEIVER", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = if (isSender) VioletCore else CyanAccent)
            }
            Spacer(Modifier.width(8.dp))
        }

        Column(modifier = Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {

            if (filePayload.name.isNotBlank()) FileInfoCard(filePayload)

            TransportInfoCard(transport = transport, isSender = isSender)

            Spacer(Modifier.height(4.dp))

            TransferProgressRing(uiState = uiState, isSender = isSender)

            StatusMessageCard(uiState = uiState)

            Spacer(Modifier.height(4.dp))

            when (uiState) {
                is TransferUiState.StartingHotspot,
                is TransferUiState.HotspotReady,
                is TransferUiState.WaitingForReceiver,
                is TransferUiState.ConnectingToSender,
                is TransferUiState.Connecting,
                is TransferUiState.InProgress -> {
                    OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                        Text("Cancel", style = MaterialTheme.typography.labelLarge)
                    }
                }
                is TransferUiState.Completed, is TransferUiState.Failed, is TransferUiState.Cancelled -> {
                    Button(onClick = onBack, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                        Text("Done", style = MaterialTheme.typography.labelLarge)
                    }
                }
                else -> {}
            }
        }
    }
}

@Composable
private fun FileInfoCard(payload: FilePayload) {
    Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(VioletCore.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
            Text(payload.mimeType.substringAfterLast("/").take(4).uppercase(), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = VioletCore)
        }
        Column(Modifier.weight(1f)) {
            Text(payload.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(payload.formattedSize(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TransportInfoCard(transport: String, isSender: Boolean) {
    val transportLabel = transport.replace("_", " ")
    val description = when {
        transport == "HOTSPOT" && isSender -> "Your device is broadcasting a hotspot"
        transport == "HOTSPOT" && !isSender -> "Connecting to sender's hotspot"
        transport == "WIFI_DIRECT" && isSender -> "Hosting WiFi Direct group"
        transport == "WIFI_DIRECT" && !isSender -> "Joining sender's WiFi Direct group"
        transport == "BLUETOOTH" && isSender -> "Sending via Bluetooth RFCOMM"
        else -> "Listening for incoming Bluetooth transfer"
    }
    Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(CyanAccent.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
            Icon(if (transport == "BLUETOOTH") Icons.Default.Bluetooth else Icons.Default.Wifi, null, tint = CyanAccent, modifier = Modifier.size(22.dp))
        }
        Column {
            Text(transportLabel, style = MaterialTheme.typography.titleSmall)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StatusMessageCard(uiState: TransferUiState) {
    // ✅ Explicit type annotation forces Pair<String, Color> instead of Serializable
    val status: Pair<String, androidx.compose.ui.graphics.Color>? = when (uiState) {
        is TransferUiState.StartingHotspot ->
            "Starting your hotspot..." to MaterialTheme.colorScheme.onSurfaceVariant
        is TransferUiState.HotspotReady ->
            "Hotspot active — waiting for receiver" to CyanAccent
        is TransferUiState.WaitingForReceiver ->
            "Waiting for receiver to connect..." to MaterialTheme.colorScheme.onSurfaceVariant
        is TransferUiState.ConnectingToSender ->
            "Connecting to sender's network..." to MaterialTheme.colorScheme.onSurfaceVariant
        is TransferUiState.Connecting ->
            "Establishing connection..." to MaterialTheme.colorScheme.onSurfaceVariant
        is TransferUiState.InProgress ->
            "${uiState.progress.percentage}% · ${uiState.progress.formattedSpeed()}" to CyanAccent
        is TransferUiState.Completed ->
            // ✅ Parentheses around the if-expression fix the precedence bug
            // Without them: only "File saved to Downloads" was paired with SuccessGreen
            (if (uiState.direction == TransferDirection.SEND) "File sent successfully!" else "File saved to Downloads") to SuccessGreen
        is TransferUiState.Failed ->
            "Error: ${uiState.reason}" to MaterialTheme.colorScheme.error
        is TransferUiState.Cancelled ->
            "Transfer cancelled" to MaterialTheme.colorScheme.onSurfaceVariant
        else -> null
    } ?: return

    // ✅ Use .first / .second — safe, no destructuring of inferred Serializable
    val message = status!!.first
    val color = status.second

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.1f))
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = color,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun TransferProgressRing(uiState: TransferUiState, isSender: Boolean) {
    val progress = when (uiState) { is TransferUiState.InProgress -> uiState.progress.percentage / 100f; is TransferUiState.Completed -> 1f; else -> 0f }
    val animatedProgress by animateFloatAsState(progress, animationSpec = tween(300), label = "progress")
    val isIndeterminate = uiState is TransferUiState.StartingHotspot || uiState is TransferUiState.WaitingForReceiver || uiState is TransferUiState.ConnectingToSender || uiState is TransferUiState.Connecting

    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(160.dp)) {
        if (isIndeterminate) {
            CircularProgressIndicator(modifier = Modifier.size(160.dp), strokeWidth = 10.dp, strokeCap = StrokeCap.Round, color = if (isSender) VioletCore else CyanAccent, trackColor = MaterialTheme.colorScheme.surfaceVariant)
        } else {
            CircularProgressIndicator(
                progress = { animatedProgress }, modifier = Modifier.size(160.dp), strokeWidth = 10.dp, strokeCap = StrokeCap.Round,
                color = when { uiState is TransferUiState.Completed -> SuccessGreen; uiState is TransferUiState.Failed -> MaterialTheme.colorScheme.error; else -> if (isSender) VioletCore else CyanAccent },
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            when (uiState) {
                is TransferUiState.InProgress -> {
                    Text("${uiState.progress.percentage}%", style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold))
                    Text(if (isSender) "Sending" else "Receiving", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                is TransferUiState.Completed -> { Icon(Icons.Default.CheckCircle, null, tint = SuccessGreen, modifier = Modifier.size(40.dp)); Text("Done!", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = SuccessGreen) }
                is TransferUiState.Failed -> { Icon(Icons.Default.Error, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(40.dp)); Text("Failed", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error) }
                is TransferUiState.Cancelled -> Text("Cancelled", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                is TransferUiState.WaitingForReceiver -> Text("Waiting\nfor receiver", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                is TransferUiState.ConnectingToSender -> Text("Finding\nsender", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                else -> Text("Please wait", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun TransferSenderHotspotPreview() {
    ShareQuickTheme {
        TransferContent(TransferUiState.WaitingForReceiver, FilePayload("video.mp4", 45_000_000, "video/mp4", "content://"), "", "HOTSPOT", isSender = true, onCancel = {}, onBack = {})
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun TransferReceiverProgressPreview() {
    ShareQuickTheme {
        TransferContent(TransferUiState.InProgress(TransferProgress(28_000_000L, 45_000_000L, 3_200_000L, TransferDirection.RECEIVE)), FilePayload("video.mp4", 45_000_000, "video/mp4", "content://"), "", "HOTSPOT", isSender = false, onCancel = {}, onBack = {})
    }
}

@Preview(showBackground = true, showSystemUi = true, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
fun TransferCompletedDarkPreview() {
    ShareQuickTheme(darkTheme = true) {
        TransferContent(TransferUiState.Completed("Downloads/video.mp4", TransferDirection.RECEIVE), FilePayload("video.mp4", 45_000_000, "video/mp4", "content://"), "", "HOTSPOT", isSender = false, onCancel = {}, onBack = {})
    }
}