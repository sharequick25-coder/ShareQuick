package uk.ac.tees.mad.sharequick.platform.storage

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import uk.ac.tees.mad.sharequick.hub.entity.FilePayload
import uk.ac.tees.mad.sharequick.hub.port.FilePort

class StorageGateway(private val context: Context) : FilePort {

    fun resolveFilePayload(uri: Uri): FilePayload? = try {
        context.contentResolver.query(uri, null, null, null, null)?.use {
            if (it.moveToFirst()) {
                val nameIndex = it.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                val sizeIndex = it.getColumnIndex(android.provider.OpenableColumns.SIZE)
                FilePayload(
                    name = if (nameIndex >= 0) it.getString(nameIndex) else "unknown",
                    sizeBytes = if (sizeIndex >= 0) it.getLong(sizeIndex) else 0L,
                    mimeType = context.contentResolver.getType(uri) ?: "application/octet-stream",
                    uriString = uri.toString()
                )
            } else null
        }
    } catch (e: Exception) { null }

    override suspend fun saveToDownloads(payload: FilePayload, bytes: ByteArray): Result<String> = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, payload.name)
                put(MediaStore.Downloads.MIME_TYPE, payload.mimeType)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: return Result.failure(Exception("Failed to create MediaStore entry"))
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            values.clear(); values.put(MediaStore.Downloads.IS_PENDING, 0)
            context.contentResolver.update(uri, values, null, null)
            Result.success(uri.toString())
        } else {
            val dir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
            dir.mkdirs()
            val file = java.io.File(dir, payload.name).also { it.writeBytes(bytes) }
            Result.success(file.absolutePath)
        }
    } catch (e: Exception) { Result.failure(e) }

    fun openInputStream(uri: Uri) = context.contentResolver.openInputStream(uri)
}