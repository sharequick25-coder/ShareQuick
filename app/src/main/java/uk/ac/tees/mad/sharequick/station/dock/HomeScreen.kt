package uk.ac.tees.mad.sharequick.station.dock

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import uk.ac.tees.mad.sharequick.capability.sharing.*
import uk.ac.tees.mad.sharequick.ui.theme.*
import uk.ac.tees.mad.sharequick.hub.entity.*
import uk.ac.tees.mad.sharequick.platform.storage.StorageGateway
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onNavigateToTransfer: (filePath: String, fileName: String, fileSize: Long, fileMime: String, deviceId: String, deviceName: String, transport: String, role: String) -> Unit,
    onNavigateToSettings: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val history by viewModel.history.collectAsState()
    val context = LocalContext.current
    val storageGateway = StorageGateway(context)
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { viewModel.onFilePicked(it) { u -> storageGateway.resolveFilePayload(u) } }
    }

    DisposableEffect(Unit) { onDispose { viewModel.stopScan() } }

    HomeContent(
        uiState = uiState,
        history = history,
        onPickFile = { filePicker.launch("*/*") },
        onClearFile = viewModel::clearSelectedFile,
        onSelectTransport = viewModel::setTransport,
        onStartBluetoothScan = viewModel::startBluetoothScan,
        onStopScan = viewModel::stopScan,
        onSendPressed = { transport ->
            val file = uiState.selectedFile ?: return@HomeContent
            onNavigateToTransfer(file.uriString, file.name, file.sizeBytes, file.mimeType, "", "", transport.name, TransferRole.SENDER.name)
        },
        onReceivePressed = { transport ->
            onNavigateToTransfer("", "", 0L, "", "", "", transport.name, TransferRole.RECEIVER.name)
        },
        onBluetoothPeerSelected = { peer ->
            val file = uiState.selectedFile ?: return@HomeContent
            onNavigateToTransfer(file.uriString, file.name, file.sizeBytes, file.mimeType, peer.id, peer.name, peer.transport.name, TransferRole.SENDER.name)
        },
        onNavigateToSettings = onNavigateToSettings
    )
}

@Composable
private fun HomeContent(
    uiState: HomeUiState,
    history: List<LocalTransferRecord>,
    onPickFile: () -> Unit,
    onClearFile: () -> Unit,
    onSelectTransport: (TransportType) -> Unit,
    onStartBluetoothScan: () -> Unit,
    onStopScan: () -> Unit,
    onSendPressed: (TransportType) -> Unit,
    onReceivePressed: (TransportType) -> Unit,
    onBluetoothPeerSelected: (P2pPeer) -> Unit,
    onNavigateToSettings: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        item {
            Box(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primary).padding(horizontal = 20.dp, vertical = 24.dp)) {
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("ShareQuick", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onPrimary)
                        IconButton(onClick = onNavigateToSettings) { Icon(Icons.Default.Settings, "Settings", tint = MaterialTheme.colorScheme.onPrimary) }
                    }
                    Text("Fast local file sharing — no internet needed", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f))
                }
            }
        }

        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                Text("TRANSPORT MODE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                TransportSelector(uiState.activeTransport, onSelectTransport)
            }
        }

        when (uiState.activeTransport) {
            TransportType.HOTSPOT, TransportType.WIFI_DIRECT -> {
                item {
                    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                        Text("HOW IT WORKS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        HowItWorksCard(uiState.activeTransport)
                        Spacer(Modifier.height(16.dp))
                        Text("FILE TO SEND", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        FilePickerCard(uiState.selectedFile, onPickFile, onClearFile)
                        Spacer(Modifier.height(16.dp))
                        SendReceiveButtons(
                            canSend = uiState.selectedFile != null,
                            onSendPressed = { onSendPressed(uiState.activeTransport) },
                            onReceivePressed = { onReceivePressed(uiState.activeTransport) }
                        )
                    }
                }
            }
            TransportType.BLUETOOTH -> {
                item {
                    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                        Text("FILE TO SEND", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        FilePickerCard(uiState.selectedFile, onPickFile, onClearFile)
                        Spacer(Modifier.height(16.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("NEARBY DEVICES", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Button(
                                onClick = if (uiState.scanState is ScanState.Scanning) onStopScan else onStartBluetoothScan,
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = if (uiState.scanState is ScanState.Scanning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) { Text(if (uiState.scanState is ScanState.Scanning) "Stop" else "Scan", style = MaterialTheme.typography.labelMedium) }
                        }
                        Spacer(Modifier.height(8.dp))
                        NearbyDevicesPanel(uiState.scanState, uiState.selectedFile != null, onBluetoothPeerSelected)
                    }
                }
            }
        }

        if (history.isNotEmpty()) {
            item {
                Spacer(Modifier.height(12.dp))
                Text("RECENT TRANSFERS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp))
                Spacer(Modifier.height(8.dp))
            }
            items(history.take(10)) { record -> TransferHistoryItem(record, Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) }
        }
    }
}

@Composable
private fun HowItWorksCard(transport: TransportType) {
    val (senderStep, receiverStep) = when (transport) {
        TransportType.HOTSPOT -> "Tap Send → Your phone creates a hotspot" to "Tap Receive → Connect to sender's hotspot"
        TransportType.WIFI_DIRECT -> "Tap Send → Creates WiFi Direct group" to "Tap Receive → Join sender's group"
        TransportType.BLUETOOTH -> "Select file → Tap nearby device" to "On other device: tap Receive"
    }
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(VioletCore))
                Text("Sender", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = VioletCore)
            }
            Spacer(Modifier.height(4.dp))
            Text(senderStep, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box(Modifier.width(1.dp).height(48.dp).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(CyanAccent))
                Text("Receiver", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = CyanAccent)
            }
            Spacer(Modifier.height(4.dp))
            Text(receiverStep, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SendReceiveButtons(canSend: Boolean, onSendPressed: () -> Unit, onReceivePressed: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(
            onClick = onSendPressed,
            enabled = canSend,
            modifier = Modifier.weight(1f).height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = VioletCore)
        ) {
            Icon(Icons.Default.Upload, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Send", style = MaterialTheme.typography.labelLarge)
        }
        Button(
            onClick = onReceivePressed,
            modifier = Modifier.weight(1f).height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = MaterialTheme.colorScheme.background)
        ) {
            Icon(Icons.Default.Download, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Receive", style = MaterialTheme.typography.labelLarge)
        }
    }
    if (!canSend) {
        Spacer(Modifier.height(6.dp))
        Text("← Select a file first to enable Send", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun FilePickerCard(file: FilePayload?, onPickFile: () -> Unit, onClearFile: () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant).clickable(enabled = file == null, onClick = onPickFile).padding(16.dp)) {
        if (file == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) { Icon(Icons.Default.AttachFile, null, tint = MaterialTheme.colorScheme.primary) }
                Spacer(Modifier.width(12.dp))
                Column { Text("Tap to select a file", style = MaterialTheme.typography.titleSmall); Text("Any type · Any size", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(SuccessGreen.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) { Icon(Icons.Default.AttachFile, null, tint = SuccessGreen) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(file.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(file.formattedSize(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onClearFile) { Icon(Icons.Default.Close, null, Modifier.size(18.dp)) }
            }
        }
    }
}

@Composable
private fun TransportSelector(active: TransportType, onSelect: (TransportType) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        TransportChip("Hotspot", Icons.Default.WifiTethering, active == TransportType.HOTSPOT) { onSelect(TransportType.HOTSPOT) }
        TransportChip("WiFi Direct", Icons.Default.Wifi, active == TransportType.WIFI_DIRECT) { onSelect(TransportType.WIFI_DIRECT) }
        TransportChip("Bluetooth", Icons.Default.Bluetooth, active == TransportType.BLUETOOTH) { onSelect(TransportType.BLUETOOTH) }
    }
}

@Composable
private fun TransportChip(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    Box(modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(if (selected) VioletCore else MaterialTheme.colorScheme.surfaceVariant).border(if (selected) 0.dp else 1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, null, Modifier.size(16.dp), tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurface)
            Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun NearbyDevicesPanel(scanState: ScanState, fileSelected: Boolean, onPeerSelected: (P2pPeer) -> Unit) {
    Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(16.dp), contentAlignment = Alignment.Center) {
        when (scanState) {
            is ScanState.Idle -> Text("Tap Scan to find nearby Bluetooth devices", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            is ScanState.Scanning -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = CyanAccent)
                Text("Scanning...", style = MaterialTheme.typography.bodySmall)
            }
            is ScanState.Found -> Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                scanState.peers.forEach { peer ->
                    Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surface).clickable(enabled = fileSelected) { onPeerSelected(peer) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(CyanAccent))
                            Text(peer.name, style = MaterialTheme.typography.titleSmall)
                        }
                        if (!fileSelected) Text("Select file first", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            is ScanState.Error -> Text(scanState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun TransferHistoryItem(record: LocalTransferRecord, modifier: Modifier = Modifier) {
    val df = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
    Row(modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)).background(if (record.direction == TransferDirection.SEND) VioletCore.copy(alpha = 0.15f) else CyanAccent.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                Text(if (record.direction == TransferDirection.SEND) "↑" else "↓", color = if (record.direction == TransferDirection.SEND) VioletCore else CyanAccent, style = MaterialTheme.typography.titleMedium)
            }
            Column {
                Text(record.fileName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${record.peerName} · ${df.format(Date(record.timestampMs))}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Box(Modifier.clip(RoundedCornerShape(6.dp)).background(if (record.success) SuccessGreen.copy(alpha = 0.15f) else MaterialTheme.colorScheme.error.copy(alpha = 0.15f)).padding(horizontal = 8.dp, vertical = 4.dp)) {
            Text(if (record.success) "Done" else "Failed", style = MaterialTheme.typography.labelSmall, color = if (record.success) SuccessGreen else MaterialTheme.colorScheme.error)
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun HomeScreenHotspotPreview() {
    ShareQuickTheme {
        HomeContent(
            uiState = HomeUiState(selectedFile = FilePayload("video.mp4", 45_000_000, "video/mp4", "content://"), activeTransport = TransportType.HOTSPOT),
            history = listOf(LocalTransferRecord("1", "photo.jpg", 3_200_000, TransferDirection.SEND, System.currentTimeMillis(), "", "Nikhil's Phone", true)),
            onPickFile = {}, onClearFile = {}, onSelectTransport = {}, onStartBluetoothScan = {}, onStopScan = {},
            onSendPressed = {}, onReceivePressed = {}, onBluetoothPeerSelected = {}, onNavigateToSettings = {}
        )
    }
}

@Preview(showBackground = true, showSystemUi = true, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
fun HomeScreenBluetoothDarkPreview() {
    ShareQuickTheme(darkTheme = true) {
        HomeContent(
            uiState = HomeUiState(activeTransport = TransportType.BLUETOOTH, scanState = ScanState.Found(listOf(P2pPeer("aa:bb:cc", "Pixel 8 Pro", TransportType.BLUETOOTH)))),
            history = emptyList(),
            onPickFile = {}, onClearFile = {}, onSelectTransport = {}, onStartBluetoothScan = {}, onStopScan = {},
            onSendPressed = {}, onReceivePressed = {}, onBluetoothPeerSelected = {}, onNavigateToSettings = {}
        )
    }
}