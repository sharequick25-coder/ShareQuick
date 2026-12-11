package uk.ac.tees.mad.sharequick.station.dock

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import uk.ac.tees.mad.sharequick.app.AppContainer
import uk.ac.tees.mad.sharequick.capability.sharing.*
import uk.ac.tees.mad.sharequick.ui.theme.*
import uk.ac.tees.mad.sharequick.hub.entity.*
import uk.ac.tees.mad.sharequick.plaform.permission.PermissionHandler
import uk.ac.tees.mad.sharequick.plaform.util.StreamHolder
import uk.ac.tees.mad.sharequick.platform.storage.StorageGateway
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    container: AppContainer,                          // ADD
    onNavigateToTransfer: (filePath: String, fileName: String, fileSize: Long, fileMime: String, deviceId: String, deviceName: String, transport: String, role: String) -> Unit,
    onNavigateToSettings: () -> Unit
){
    val uiState by viewModel.uiState.collectAsState()
    val history by viewModel.history.collectAsState()
    val context = LocalContext.current

    var permissionsGranted by remember { mutableStateOf(PermissionHandler.allGranted(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results -> permissionsGranted = results.values.all { it } }

    // FIX: Bluetooth enable launcher
    val bluetoothEnableLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { /* result handled — HomeViewModel re-checks on next scan */ }

    // FIX: Watch for ServiceDisabled state and prompt to enable BT automatically
    val scanState = uiState.scanState
    LaunchedEffect(scanState) {
        if (scanState is ScanState.ServiceDisabled && scanState.settingsAction == "bluetooth") {
            val enableBtIntent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
            bluetoothEnableLauncher.launch(enableBtIntent)
        }
    }

    val storageGateway = remember { StorageGateway(context) }
    // In HomeScreen composable

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (e: Exception) {
                Log.w("FILE_PICKER", "Persistable grant failed: ${e.message}")
            }

            // Open stream NOW on main thread while grant is live
            val stream = try {
                context.contentResolver.openInputStream(uri)
            } catch (e: Exception) {
                Log.e("FILE_PICKER", "Failed to open stream: ${e.message}", e)
                null
            }

            viewModel.setPendingInputStream(stream)
            viewModel.onFilePicked(it) { u -> storageGateway.resolveFilePayload(u) }
        }
    }

    DisposableEffect(Unit) { onDispose { viewModel.stopScan() } }

    if (!permissionsGranted) {
        PermissionGateScreen(onRequestPermissions = {
            permissionLauncher.launch(PermissionHandler.requiredPermissions())
        })
        return
    }

    HomeContent(
        uiState = uiState,
        history = history,
        onPickFile = { filePicker.launch(arrayOf("*/*")) },
        onClearFile = {
            viewModel.clearSelectedFile()
        },
        onStartScan = { viewModel.startBluetoothScan(context) },
        onStopScan = viewModel::stopScan,
        onPeerSelected = { peer ->
            val file = uiState.selectedFile ?: return@HomeContent
            // Store stream in AppContainer — transferViewModel() will claim it
            container.pendingInputStream = viewModel.consumePendingInputStream()
            onNavigateToTransfer(
                file.uriString, file.name, file.sizeBytes, file.mimeType,
                peer.id, peer.name, TransportType.BLUETOOTH.name, TransferRole.SENDER.name
            )
        },
        onReceivePressed = {
            onNavigateToTransfer(
                "", "", 0L, "", "", "",
                TransportType.BLUETOOTH.name, TransferRole.RECEIVER.name
            )
        },
        onNavigateToSettings = onNavigateToSettings
    )
}

@Composable
private fun PermissionGateScreen(onRequestPermissions: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier.size(80.dp).clip(RoundedCornerShape(20.dp))
                    .background(VioletCore.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Bluetooth, null, tint = VioletCore, modifier = Modifier.size(40.dp))
            }
            Text(
                "Permissions Required",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center
            )
            Text(
                "ShareQuick needs Bluetooth and Location permissions to discover nearby devices and transfer files.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            PermissionRow(Icons.Default.Bluetooth, "Bluetooth", "Discover and connect to nearby devices")
            PermissionRow(Icons.Default.LocationOn, "Location", "Required by Android for Bluetooth scanning")
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onRequestPermissions,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VioletCore)
            ) {
                Text("Grant Permissions", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun PermissionRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, desc: String) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp))
                .background(VioletCore.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, tint = VioletCore, modifier = Modifier.size(20.dp)) }
        Column {
            Text(label, style = MaterialTheme.typography.titleSmall)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun HomeContent(
    uiState: HomeUiState,
    history: List<LocalTransferRecord>,
    onPickFile: () -> Unit,
    onClearFile: () -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onPeerSelected: (P2pPeer) -> Unit,
    onReceivePressed: () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        item {
            Box(
                modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primary)
                    .padding(horizontal = 20.dp, vertical = 24.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "ShareQuick",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        IconButton(onClick = onNavigateToSettings) {
                            Icon(Icons.Default.Settings, "Settings", tint = MaterialTheme.colorScheme.onPrimary)
                        }
                    }
                    Text(
                        "Bluetooth file sharing — no internet needed",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f)
                    )
                }
            }
        }

        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                HowItWorksCard()
            }
        }

        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Text(
                    "FILE TO SEND",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                FilePickerCard(uiState.selectedFile, onPickFile, onClearFile)
            }
        }

        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "NEARBY DEVICES",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = if (uiState.scanState is ScanState.Scanning) onStopScan else onStartScan,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (uiState.scanState is ScanState.Scanning)
                                MaterialTheme.colorScheme.error
                            else
                                MaterialTheme.colorScheme.primary
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            if (uiState.scanState is ScanState.Scanning) "Stop" else "Scan",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                NearbyDevicesPanel(
                    scanState = uiState.scanState,
                    fileSelected = uiState.selectedFile != null,
                    onPeerSelected = onPeerSelected
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onReceivePressed,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.Download, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Wait to Receive", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        if (history.isNotEmpty()) {
            item {
                Text(
                    "RECENT TRANSFERS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                )
                Spacer(Modifier.height(8.dp))
            }
            items(history.take(10)) { record ->
                TransferHistoryItem(record, Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
            }
        }
    }
}

@Composable
private fun HowItWorksCard() {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant).padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(VioletCore))
                Text("Sender", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = VioletCore)
            }
            Spacer(Modifier.height(4.dp))
            Text("Select a file → Scan → tap a device", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box(Modifier.width(1.dp).height(44.dp).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(CyanAccent))
                Text("Receiver", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = CyanAccent)
            }
            Spacer(Modifier.height(4.dp))
            Text("Tap Wait to Receive → file arrives automatically", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun FilePickerCard(file: FilePayload?, onPickFile: () -> Unit, onClearFile: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(enabled = file == null, onClick = onPickFile).padding(16.dp)
    ) {
        if (file == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(48.dp).clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Default.AttachFile, null, tint = MaterialTheme.colorScheme.primary) }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Tap to select a file", style = MaterialTheme.typography.titleSmall)
                    Text("Any type · Any size", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(48.dp).clip(RoundedCornerShape(12.dp))
                        .background(SuccessGreen.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Default.AttachFile, null, tint = SuccessGreen) }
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
private fun NearbyDevicesPanel(
    scanState: ScanState,
    fileSelected: Boolean,
    onPeerSelected: (P2pPeer) -> Unit
) {
    val context = LocalContext.current
    Box(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant).padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        when (scanState) {
            is ScanState.Idle -> Text(
                "Tap Scan to discover nearby Bluetooth devices",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            is ScanState.Scanning -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = CyanAccent)
                    Text("Scanning for Bluetooth devices...", style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    "Both devices need Bluetooth ON · Other device must be discoverable",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            is ScanState.Found -> Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "${scanState.peers.size} device(s) found${if (!fileSelected) " — select a file to send" else ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                scanState.peers.forEach { peer ->
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable(enabled = fileSelected) { onPeerSelected(peer) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(if (fileSelected) CyanAccent else MaterialTheme.colorScheme.onSurfaceVariant))
                            Column {
                                Text(peer.name, style = MaterialTheme.typography.titleSmall)
                                Text(peer.id, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (fileSelected)
                            Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        else
                            Text("Select file first", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            is ScanState.Error -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(scanState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
            }
            is ScanState.ServiceDisabled -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.Warning, null, tint = WarningAmber, modifier = Modifier.size(28.dp))
                Text(scanState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                Button(
                    onClick = {
                        val intent = when (scanState.settingsAction) {
                            "bluetooth" -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
                            else -> Intent(Settings.ACTION_SETTINGS)
                        }
                        context.startActivity(intent)
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = WarningAmber, contentColor = MaterialTheme.colorScheme.background)
                ) {
                    Text("Open Bluetooth Settings", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun TransferHistoryItem(record: LocalTransferRecord, modifier: Modifier = Modifier) {
    val df = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
    Row(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.size(36.dp).clip(RoundedCornerShape(8.dp))
                    .background(if (record.direction == TransferDirection.SEND) VioletCore.copy(alpha = 0.15f) else CyanAccent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (record.direction == TransferDirection.SEND) "↑" else "↓",
                    color = if (record.direction == TransferDirection.SEND) VioletCore else CyanAccent,
                    style = MaterialTheme.typography.titleMedium
                )
            }
            Column {
                Text(record.fileName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${record.peerName} · ${df.format(Date(record.timestampMs))}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Box(
            Modifier.clip(RoundedCornerShape(6.dp))
                .background(if (record.success) SuccessGreen.copy(alpha = 0.15f) else MaterialTheme.colorScheme.error.copy(alpha = 0.15f))
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                if (record.success) "Done" else "Failed",
                style = MaterialTheme.typography.labelSmall,
                color = if (record.success) SuccessGreen else MaterialTheme.colorScheme.error
            )
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun HomeScreenPreview() {
    ShareQuickTheme {
        HomeContent(
            uiState = HomeUiState(
                selectedFile = FilePayload("document.pdf", 2_400_000, "application/pdf", "content://"),
                scanState = ScanState.Found(listOf(
                    P2pPeer("AA:BB:CC:DD:EE:01", "Pixel 8 Pro", TransportType.BLUETOOTH, -48),
                    P2pPeer("AA:BB:CC:DD:EE:02", "Galaxy S24", TransportType.BLUETOOTH, -65)
                ))
            ),
            history = listOf(LocalTransferRecord("1", "photo.jpg", 3_200_000, TransferDirection.SEND, System.currentTimeMillis(), "AA:BB:CC", "Pixel 8", true)),
            onPickFile = {}, onClearFile = {}, onStartScan = {}, onStopScan = {},
            onPeerSelected = {}, onReceivePressed = {}, onNavigateToSettings = {}
        )
    }
}

@Preview(showBackground = true, showSystemUi = true, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
fun HomeScreenScanningDarkPreview() {
    ShareQuickTheme(darkTheme = true) {
        HomeContent(
            uiState = HomeUiState(scanState = ScanState.Scanning),
            history = emptyList(),
            onPickFile = {}, onClearFile = {}, onStartScan = {}, onStopScan = {},
            onPeerSelected = {}, onReceivePressed = {}, onNavigateToSettings = {}
        )
    }
}