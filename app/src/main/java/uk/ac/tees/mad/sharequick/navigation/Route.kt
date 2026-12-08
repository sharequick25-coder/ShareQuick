package uk.ac.tees.mad.sharequick.navigation

sealed class Route(val path: String) {
    data object Splash : Route("splash")
    data object Auth : Route("auth")
    data object Home : Route("home")
    data object Settings : Route("settings")

    data object Transfer : Route("transfer/{filePath}/{fileName}/{fileSize}/{fileMime}/{deviceId}/{deviceName}/{transport}/{role}") {
        const val ARG_FILE_PATH = "filePath"
        const val ARG_FILE_NAME = "fileName"
        const val ARG_FILE_SIZE = "fileSize"
        const val ARG_FILE_MIME = "fileMime"
        const val ARG_DEVICE_ID = "deviceId"
        const val ARG_DEVICE_NAME = "deviceName"
        const val ARG_TRANSPORT = "transport"
        const val ARG_ROLE = "role"

        fun buildRoute(filePath: String, fileName: String, fileSize: Long, fileMime: String, deviceId: String, deviceName: String, transport: String, role: String): String {
            val encodedPath = java.net.URLEncoder.encode(filePath, "UTF-8")
            val encodedName = java.net.URLEncoder.encode(fileName, "UTF-8")
            val encodedMime = java.net.URLEncoder.encode(fileMime, "UTF-8")
            val encodedDeviceName = java.net.URLEncoder.encode(deviceName, "UTF-8")
            return "transfer/$encodedPath/$encodedName/$fileSize/$encodedMime/$deviceId/$encodedDeviceName/$transport/$role"
        }
    }
}