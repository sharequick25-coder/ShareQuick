package uk.ac.tees.mad.sharequick

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import uk.ac.tees.mad.sharequick.navigation.ShareQuickNavGraph
import uk.ac.tees.mad.sharequick.ui.theme.ShareQuickTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as ShareQuickApp).container
        setContent {
            val permissionsGranted = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) { permissions ->
                permissions.forEach { permission, granted ->
                    println("$permissions = $granted")
                }
            }

            LaunchedEffect(Unit) {
                permissionsGranted.launch(
                    buildPermissionsList()
                )
            }

            ShareQuickTheme {

                ShareQuickNavGraph(container = container)
            }
        }
    }

    private fun buildPermissionsList(): Array<String> {

        val permissions = mutableListOf(

            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,

            Manifest.permission.ACCESS_WIFI_STATE,
            Manifest.permission.CHANGE_WIFI_STATE,
        )

        // Android 13+ Wi-Fi permissions
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {

            permissions.add(
                Manifest.permission.NEARBY_WIFI_DEVICES
            )
        }

        // Android 12+ Bluetooth permissions
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {

            permissions.add(
                Manifest.permission.BLUETOOTH_SCAN
            )

            permissions.add(
                Manifest.permission.BLUETOOTH_CONNECT
            )

            permissions.add(
                Manifest.permission.BLUETOOTH_ADVERTISE
            )
        }

        // Android 13+ media permissions
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {

            permissions.add(
                Manifest.permission.READ_MEDIA_IMAGES
            )

            permissions.add(
                Manifest.permission.READ_MEDIA_VIDEO
            )

            permissions.add(
                Manifest.permission.READ_MEDIA_AUDIO
            )

        } else {

            permissions.add(
                Manifest.permission.READ_EXTERNAL_STORAGE
            )
        }

        return permissions.toTypedArray()
    }
}