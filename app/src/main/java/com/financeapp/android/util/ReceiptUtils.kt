package com.financeapp.android.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/** Folder where receipt photos are kept inside the app's private storage. */
private fun receiptDir(context: Context): File =
    File(context.filesDir, "receipts").apply { mkdirs() }

/**
 * Creates a fresh file and a content:// uri that the camera app can write to.
 * The uri is created through the app's FileProvider, so no storage permission
 * is needed on any Android version.
 */
fun createReceiptUri(context: Context): Pair<Uri, String> {
    val file = File(receiptDir(context), "receipt_${System.currentTimeMillis()}.jpg")
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file,
    )
    return uri to file.absolutePath
}

/** Copies a gallery image into app storage and returns the local path. */
fun importReceipt(context: Context, source: Uri): String? = runCatching {
    val target = File(receiptDir(context), "receipt_${System.currentTimeMillis()}.jpg")
    context.contentResolver.openInputStream(source)?.use { input ->
        target.outputStream().use { output -> input.copyTo(output) }
    } ?: return null
    target.absolutePath
}.getOrNull()

/** Decodes a down-sampled bitmap so large camera photos do not exhaust memory. */
fun decodeSampledBitmap(path: String, targetSize: Int): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (bounds.outWidth / sample > targetSize || bounds.outHeight / sample > targetSize) {
        sample *= 2
    }
    BitmapFactory.decodeFile(
        path,
        BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        },
    )
}.getOrNull()

fun deleteReceipt(path: String?) {
    if (path.isNullOrBlank()) return
    runCatching { File(path).delete() }
}
