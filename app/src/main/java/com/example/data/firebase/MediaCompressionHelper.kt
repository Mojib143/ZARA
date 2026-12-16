package com.example.data.firebase

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID

class MediaCompressionHelper(private val context: Context) {

    suspend fun uploadImageOrCompress(
        uri: Uri,
        storageFolder: String,
        maxDimension: Int = 1080,
        quality: Int = 76
    ): String = withContext(Dispatchers.IO) {
        val bytes = compressImage(uri, maxDimension, quality)
            ?: throw IllegalArgumentException("Could not decode selected image")

        // Try Firebase Storage first if configured in Firebase Console
        try {
            val fileName = "${UUID.randomUUID()}.jpg"
            val ref = FirebaseStorage.getInstance().reference
                .child("$storageFolder/$fileName")
            ref.putBytes(bytes).await()
            return@withContext ref.downloadUrl.await().toString()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Fallback to compact JPEG data-URI within Firestore's 200KB rule bound
            val compactBytes = compressImage(uri, 540, 58) ?: bytes
            val trimmed = if (compactBytes.size > 120_000) {
                compressImage(uri, 360, 48) ?: compactBytes
            } else {
                compactBytes
            }
            val b64 = Base64.encodeToString(trimmed, Base64.NO_WRAP)
            return@withContext "data:image/jpeg;base64,$b64"
        }
    }

    suspend fun uploadVideo(
        uri: Uri,
        storageFolder: String
    ): String = withContext(Dispatchers.IO) {
        val fileName = "${UUID.randomUUID()}.mp4"
        val ref = FirebaseStorage.getInstance().reference
            .child("$storageFolder/$fileName")
        ref.putFile(uri).await()
        ref.downloadUrl.await().toString()
    }

    private fun compressImage(uri: Uri, maxDimension: Int, quality: Int): ByteArray? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val origW = boundsOpts.outWidth
        val origH = boundsOpts.outHeight
        if (origW <= 0 || origH <= 0) return null

        var sampleSize = 1
        while (origW / sampleSize > maxDimension * 2 || origH / sampleSize > maxDimension * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val scale = minOf(
            1f,
            maxDimension.toFloat() / maxOf(decoded.width, decoded.height).toFloat()
        )
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).toInt().coerceAtLeast(1),
                (decoded.height * scale).toInt().coerceAtLeast(1),
                true
            ).also {
                if (it != decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        scaled.recycle()
        return out.toByteArray()
    }
}
