package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object MediaStorageHelper {

    suspend fun saveBitmapToAppStorage(context: Context, bitmap: Bitmap): File =
        withContext(Dispatchers.IO) {
            val dir = File(context.filesDir, "generated_images").apply { mkdirs() }
            val file = File(dir, "img_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            file
        }

    fun createVideoOutputFile(context: Context): File {
        val dir = File(context.filesDir, "generated_videos").apply { mkdirs() }
        return File(dir, "veo_${System.currentTimeMillis()}.mp4")
    }

    suspend fun saveMediaToGallery(
        context: Context,
        sourcePath: String,
        isVideo: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val sourceFile = File(sourcePath)
            require(sourceFile.exists()) { "File not found" }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val mimeType = if (isVideo) "video/mp4" else "image/png"
                val relativePath = if (isVideo) {
                    "${Environment.DIRECTORY_MOVIES}/estick ia"
                } else {
                    "${Environment.DIRECTORY_PICTURES}/estick ia"
                }
                val fileName = if (isVideo) {
                    "estick_ia_${System.currentTimeMillis()}.mp4"
                } else {
                    "estick_ia_${System.currentTimeMillis()}.png"
                }
                val collection = if (isVideo) {
                    MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                }
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = resolver.insert(collection, values)
                    ?: error("No se pudo crear el archivo en la galería")
                try {
                    resolver.openOutputStream(uri)?.use { out ->
                        FileInputStream(sourceFile).use { input ->
                            input.copyTo(out)
                        }
                    } ?: error("No se pudo escribir el archivo en la galería")
                    values.clear()
                    values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                } catch (e: Exception) {
                    resolver.delete(uri, null, null)
                    throw e
                }
            } else {
                val targetDir = context.getExternalFilesDir(
                    if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
                ) ?: error("No hay almacenamiento disponible")
                targetDir.mkdirs()
                val dest = File(targetDir, sourceFile.name)
                sourceFile.copyTo(dest, overwrite = true)
            }
            Unit
        }
    }
}
