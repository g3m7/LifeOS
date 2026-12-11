package com.personalos.app.ui.features

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.material3.MaterialTheme
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** One file attached to a note. [fileName] lives inside filesDir/note_attachments. */
data class NoteAttachment(val displayName: String, val fileName: String, val mime: String) {
    val isImage: Boolean get() = mime.startsWith("image/")
}

object NoteAttachments {
    private const val DIR = "note_attachments"
    private const val MAX_BYTES = 25L * 1024 * 1024

    fun parse(json: String): List<NoteAttachment> = runCatching {
        val arr = JSONArray(json)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            NoteAttachment(
                displayName = o.optString("name"),
                fileName = o.optString("file"),
                mime = o.optString("mime", "application/octet-stream")
            ).takeIf { it.fileName.isNotBlank() }
        }
    }.getOrDefault(emptyList())

    fun toJson(items: List<NoteAttachment>): String {
        val arr = JSONArray()
        items.forEach {
            arr.put(JSONObject().put("name", it.displayName).put("file", it.fileName).put("mime", it.mime))
        }
        return arr.toString()
    }

    private fun dir(context: Context): File =
        File(context.filesDir, DIR).apply { if (!exists()) mkdirs() }

    fun fileOf(context: Context, a: NoteAttachment): File = File(dir(context), a.fileName)

    /** Copies a picked document into app-private storage so it survives after the picker permission ends. */
    fun importFromUri(context: Context, uri: Uri): NoteAttachment? = runCatching {
        val resolver = context.contentResolver
        var name = "file"
        var size = -1L
        resolver.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val n = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val s = c.getColumnIndex(OpenableColumns.SIZE)
                if (n >= 0) name = c.getString(n) ?: name
                if (s >= 0 && !c.isNull(s)) size = c.getLong(s)
            }
        }
        if (size > MAX_BYTES) return null
        val mime = resolver.getType(uri)
            ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase())
            ?: "application/octet-stream"
        val safe = name.replace(Regex("[^\\p{L}\\p{N}._-]"), "_")
        val stored = "${UUID.randomUUID()}_$safe"
        val target = File(dir(context), stored)
        resolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { out -> input.copyTo(out) }
        } ?: return null
        NoteAttachment(name, stored, mime)
    }.getOrNull()

    /** Empty target file + FileProvider URI for the camera app to write into. */
    fun newCameraTarget(context: Context): Pair<NoteAttachment, Uri> {
        val stored = "${UUID.randomUUID()}_photo.jpg"
        val file = File(dir(context), stored)
        file.createNewFile()
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return NoteAttachment("photo.jpg", stored, "image/jpeg") to uri
    }

    fun open(context: Context, a: NoteAttachment): Boolean {
        val file = fileOf(context, a)
        if (!file.exists()) return false
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, a.mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    fun delete(context: Context, a: NoteAttachment) {
        runCatching { fileOf(context, a).delete() }
    }
}

@Composable
fun AttachmentThumb(context: Context, attachment: NoteAttachment, size: Dp, modifier: Modifier = Modifier) {
    val bitmap = remember(attachment.fileName) {
        runCatching {
            val file = NoteAttachments.fileOf(context, attachment)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = (maxOf(bounds.outWidth, bounds.outHeight) / 256).coerceAtLeast(1)
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()
        }.getOrNull()
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = attachment.displayName,
            contentScale = ContentScale.Crop,
            modifier = modifier.size(size).clip(MaterialTheme.shapes.small)
        )
    }
}
