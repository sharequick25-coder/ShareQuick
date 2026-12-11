package uk.ac.tees.mad.sharequick.station.beam

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import uk.ac.tees.mad.sharequick.capability.sharing.TransferUiState
import uk.ac.tees.mad.sharequick.capability.sharing.TransferViewModel
import uk.ac.tees.mad.sharequick.hub.entity.FilePayload
import uk.ac.tees.mad.sharequick.hub.entity.TransferDirection
import uk.ac.tees.mad.sharequick.hub.entity.TransferProgress
import uk.ac.tees.mad.sharequick.ui.theme.*

@Composable
fun TransferScreen(
    viewModel: TransferViewModel,
    onNavigateBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    // Key on the ViewModel instance — runs once per ViewModel lifetime.
    // transferStarted guard in ViewModel prevents double execution.
    LaunchedEffect(viewModel) {
        viewModel.startTransfer(context)
    }

    TransferContent(
        uiState = uiState,
        fileName = viewModel.fileName,
        fileSize = viewModel.fileSize,
        fileMime = viewModel.fileMime,
        deviceName = viewModel.deviceName,
        isSender = viewModel.isSender,
        onCancel = {
            viewModel.cancel()
            onNavigateBack()
        },
        onBack = onNavigateBack
    )
}

@Composable
private fun TransferContent(
    uiState: TransferUiState,
    fileName: String,
    fileSize: Long,
    fileMime: String,
    deviceName: String,
    isSender: Boolean,
    onCancel: () -> Unit,
    onBack: () -> Unit
) {

    val filePayload = FilePayload(
        name = fileName,
        sizeBytes = fileSize,
        mimeType = fileMime,
        uriString = ""
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    "Back"
                )
            }

            Text(
                text = if (isSender)
                    "Sending File"
                else
                    "Receiving File",

                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold
                ),

                modifier = Modifier.padding(start = 4.dp)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),

            horizontalAlignment = Alignment.CenterHorizontally,

            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            FileInfoCard(filePayload)

            DeviceCard(deviceName)

            TransferProgressRing(
                uiState = uiState,
                isSender = isSender
            )

            StatusMessageCard(uiState)

            when (uiState) {

                is TransferUiState.WaitingForReceiver,
                is TransferUiState.Connecting,
                is TransferUiState.InProgress -> {

                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Cancel")
                    }
                }

                is TransferUiState.Completed,
                is TransferUiState.Failed,
                is TransferUiState.Cancelled -> {

                    Button(
                        onClick = onBack,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Done")
                    }
                }

                else -> {}
            }
        }
    }
}

@Composable
private fun FileInfoCard(payload: FilePayload) {

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(14.dp),

        verticalAlignment = Alignment.CenterVertically
    ) {

        Box(
            Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(VioletCore.copy(alpha = 0.15f)),

            contentAlignment = Alignment.Center
        ) {

            Text(
                payload.mimeType
                    .substringAfterLast("/")
                    .take(4)
                    .uppercase(),

                color = VioletCore
            )
        }

        Spacer(Modifier.width(12.dp))

        Column {

            Text(
                payload.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                payload.formattedSize(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DeviceCard(deviceName: String) {

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(14.dp),

        verticalAlignment = Alignment.CenterVertically
    ) {

        Icon(
            Icons.Default.Bluetooth,
            null,
            tint = CyanAccent
        )

        Spacer(Modifier.width(12.dp))

        Column {

            Text("Bluetooth Transfer")

            Text(
                if (deviceName.isBlank())
                    "Waiting for nearby device"
                else
                    deviceName,

                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StatusMessageCard(uiState: TransferUiState) {

    val status = when (uiState) {

        is TransferUiState.WaitingForReceiver ->
            "Waiting for receiver..."

        is TransferUiState.Connecting ->
            "Connecting..."

        is TransferUiState.InProgress ->
            "${uiState.progress.percentage}%"

        is TransferUiState.Completed ->
            "Transfer completed"

        is TransferUiState.Failed ->
            uiState.reason

        is TransferUiState.Cancelled ->
            "Transfer cancelled"

        else ->
            "Preparing transfer"
    }

    Text(
        status,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun TransferProgressRing(
    uiState: TransferUiState,
    isSender: Boolean
) {

    val progress = when (uiState) {

        is TransferUiState.InProgress ->
            uiState.progress.percentage / 100f

        is TransferUiState.Completed ->
            1f

        else ->
            0f
    }

    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(300),
        label = "progress"
    )

    CircularProgressIndicator(
        progress = { animatedProgress },

        modifier = Modifier.size(160.dp),

        strokeWidth = 10.dp,

        strokeCap = StrokeCap.Round,

        color = if (isSender)
            VioletCore
        else
            CyanAccent
    )
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun TransferSenderPreview() {

    ShareQuickTheme {

        TransferContent(
            uiState = TransferUiState.WaitingForReceiver,
            fileName = "video.mp4",
            fileSize = 45_000_000L,
            fileMime = "video/mp4",
            deviceName = "Galaxy S24",
            isSender = true,
            onCancel = {},
            onBack = {}
        )
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun TransferReceiverProgressPreview() {

    ShareQuickTheme {

        TransferContent(
            uiState = TransferUiState.InProgress(
                TransferProgress(
                    28_000_000L,
                    45_000_000L,
                    3_200_000L,
                    TransferDirection.RECEIVE
                )
            ),

            fileName = "video.mp4",
            fileSize = 45_000_000L,
            fileMime = "video/mp4",
            deviceName = "Pixel 8",
            isSender = false,
            onCancel = {},
            onBack = {}
        )
    }
}

@Preview(
    showBackground = true,
    showSystemUi = true,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES
)
@Composable
fun TransferCompletedDarkPreview() {

    ShareQuickTheme(darkTheme = true) {

        TransferContent(
            uiState = TransferUiState.Completed(
                "Downloads/video.mp4",
                TransferDirection.RECEIVE
            ),

            fileName = "video.mp4",
            fileSize = 45_000_000L,
            fileMime = "video/mp4",
            deviceName = "OnePlus 12",
            isSender = false,
            onCancel = {},
            onBack = {}
        )
    }
}