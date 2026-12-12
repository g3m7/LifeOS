package com.personalos.app.data.security

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

/**
 * Card photos: downscaled, re-encoded as JPEG, then AES-256-GCM encrypted with the Android Keystore key
 * before touching disk. Files live in filesDir/card_images and are never readable as images outside the app.
 */
object CardImageStore {
    private const val DIR = "card_images"
    private const val MAX_SIDE = 1600
    private val crypto by lazy { KeystoreCryptoManager() }

    private fun dir(context: Context): File = File(context.filesDir, DIR).apply { if (!exists()) mkdirs() }

    /** Reads [uri], shrinks it, encrypts it and returns the stored file name (or null on failure). */
    fun importEncrypted(context: Context, uri: Uri): String? = runCatching {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / sample > MAX_SIDE * 2 || bounds.outHeight / sample > MAX_SIDE * 2) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val raw = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
        val scale = minOf(1f, MAX_SIDE.toFloat() / maxOf(raw.width, raw.height))
        val bmp = if (scale < 1f) {
            Bitmap.createScaledBitmap(raw, (raw.width * scale).toInt(), (raw.height * scale).toInt(), true)
        } else raw
        val jpeg = ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }.toByteArray()
        val name = "${UUID.randomUUID()}.enc"
        File(dir(context), name).writeBytes(crypto.encryptBytes(jpeg))
        name
    }.getOrNull()

    fun load(context: Context, name: String?): Bitmap? {
        if (name.isNullOrBlank()) return null
        return runCatching {
            val f = File(dir(context), name)
            if (!f.exists()) return null
            val plain = crypto.decryptBytes(f.readBytes()) ?: return null
            BitmapFactory.decodeByteArray(plain, 0, plain.size)
        }.getOrNull()
    }

    fun delete(context: Context, name: String?) {
        if (name.isNullOrBlank()) return
        runCatching { File(dir(context), name).delete() }
    }
}
