package uk.ac.tees.mad.sharequick.station.control

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import uk.ac.tees.mad.sharequick.capability.settings.*
import uk.ac.tees.mad.sharequick.ui.theme.*

@Composable
fun SettingsScreen(viewModel: SettingsViewModel, onNavigateToAuth: () -> Unit) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiState) {
        when (uiState) {
            is SettingsUiState.LoggedOut -> onNavigateToAuth()
            is SettingsUiState.HistoryCleared -> { snackbarHostState.showSnackbar("Transfer history cleared"); viewModel.resetState() }
            is SettingsUiState.Error -> { snackbarHostState.showSnackbar((uiState as SettingsUiState.Error).message); viewModel.resetState() }
            else -> {}
        }
    }
    SettingsContent(uiState, snackbarHostState, viewModel::logout, viewModel::clearHistory)
}

@Composable
private fun SettingsContent(uiState: SettingsUiState, snackbarHostState: SnackbarHostState, onLogout: () -> Unit, onClearHistory: () -> Unit) {
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    val isLoading = uiState is SettingsUiState.Loading

    Box(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
        Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Box(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 8.dp, vertical = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Settings", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.padding(start = 12.dp))
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("ACCOUNT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp))
            Spacer(Modifier.height(8.dp))
            Column(modifier = Modifier.padding(horizontal = 20.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                SettingsRow("Logout", Icons.Default.ExitToApp, ErrorRed, ErrorRed, isLoading) { showLogoutDialog = true }
            }
            Spacer(Modifier.height(24.dp))
            Text("DATA", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp))
            Spacer(Modifier.height(8.dp))
            Column(modifier = Modifier.padding(horizontal = 20.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                SettingsRow("Clear Transfer History", Icons.Default.DeleteSweep, WarningAmber, loading = isLoading) { showClearDialog = true }
            }
            Spacer(Modifier.height(40.dp))
            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("ShareQuick", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Version 1.0.0", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
            }
        }
        SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
    }

    if (showLogoutDialog) {
        AlertDialog(onDismissRequest = { showLogoutDialog = false }, title = { Text("Logout") }, text = { Text("Are you sure you want to logout?") },
            confirmButton = { TextButton(onClick = { showLogoutDialog = false; onLogout() }) { Text("Logout", color = ErrorRed) } },
            dismissButton = { TextButton(onClick = { showLogoutDialog = false }) { Text("Cancel") } })
    }
    if (showClearDialog) {
        AlertDialog(onDismissRequest = { showClearDialog = false }, title = { Text("Clear History") }, text = { Text("This will remove all transfer history. Cannot be undone.") },
            confirmButton = { TextButton(onClick = { showClearDialog = false; onClearHistory() }) { Text("Clear", color = WarningAmber) } },
            dismissButton = { TextButton(onClick = { showClearDialog = false }) { Text("Cancel") } })
    }
}

@Composable
private fun SettingsRow(label: String, icon: ImageVector, iconTint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface, labelColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface, loading: Boolean = false, onClick: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().clickable(enabled = !loading, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(icon, null, tint = iconTint, modifier = Modifier.size(22.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = labelColor, modifier = Modifier.weight(1f))
        if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun SettingsScreenPreview() {
    ShareQuickTheme { SettingsContent(SettingsUiState.Idle, remember { SnackbarHostState() }, {}, {}) }
}

@Preview(showBackground = true, showSystemUi = true, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
fun SettingsScreenDarkPreview() {
    ShareQuickTheme(darkTheme = true) { SettingsContent(SettingsUiState.Loading, remember { SnackbarHostState() }, {}, {}) }
}