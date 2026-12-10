package uk.ac.tees.mad.sharequick.platform.util

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.location.LocationManager
import android.net.wifi.WifiManager

object SystemServicesChecker {

    fun isLocationEnabled(context: Context): Boolean {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    }

    fun isWifiEnabled(context: Context): Boolean {
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        return wm.isWifiEnabled
    }

    fun isBluetoothEnabled(context: Context): Boolean {
        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return bm?.adapter?.isEnabled == true
    }

    fun readinessFor(context: Context, transport: String): ServiceReadiness {
        val locationOn = isLocationEnabled(context)
        val wifiOn = isWifiEnabled(context)
        val btOn = isBluetoothEnabled(context)

        return when (transport) {
            "HOTSPOT" -> when {
                !locationOn -> ServiceReadiness.LocationOff
                !wifiOn -> ServiceReadiness.WifiOff
                else -> ServiceReadiness.Ready
            }
            "WIFI_DIRECT" -> when {
                !locationOn -> ServiceReadiness.LocationOff
                !wifiOn -> ServiceReadiness.WifiOff
                else -> ServiceReadiness.Ready
            }
            "BLUETOOTH" -> when {
                !btOn -> ServiceReadiness.BluetoothOff
                else -> ServiceReadiness.Ready
            }
            else -> ServiceReadiness.Ready
        }
    }
}

sealed class ServiceReadiness {
    data object Ready : ServiceReadiness()
    data object LocationOff : ServiceReadiness()
    data object WifiOff : ServiceReadiness()
    data object BluetoothOff : ServiceReadiness()
}