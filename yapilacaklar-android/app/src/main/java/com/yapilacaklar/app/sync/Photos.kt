package com.yapilacaklar.app.sync

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.DocumentSnapshot
import com.yapilacaklar.app.data.FamilyStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/** Bir kayda (iş, inşaat kalemi, satın alma) eklenmiş fotoğraf. */
data class Photo(
    val id: String,
    val parentId: String,
    val bytes: ByteArray,
    val createdBy: String,
    val createdAt: Long,
)

/**
 * Fotoğraflar küçültülüp (en fazla ~1280 px, JPEG) doğrudan Firestore'a yazılır;
 * böylece ücretli bir depolama hizmeti gerekmez ve eşinizin telefonunda da görünür.
 */
object Photos {
    private const val MAX_SIDE = 1280
    private const val MAX_BYTES = 700_000

    fun from(doc: DocumentSnapshot): Photo? {
        val blob = doc.getBlob("data") ?: return null
        return Photo(
            id = doc.id,
            parentId = doc.getString("parentId") ?: return null,
            bytes = blob.toBytes(),
            createdBy = doc.getString("createdBy") ?: "",
            createdAt = doc.getLong("createdAt") ?: 0L,
        )
    }

    /** Seçilen resmi küçültüp sıkıştırır. */
    suspend fun compress(context: Context, uri: Uri): ByteArray = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= MAX_SIDE || bounds.outHeight / (sample * 2) >= MAX_SIDE) sample *= 2
        val decoded = resolver.openInputStream(uri)!!.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: throw IllegalArgumentException("Resim okunamadı")
        val rotation = try {
            resolver.openInputStream(uri)!!.use {
                when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            }
        } catch (e: Exception) {
            0f
        }
        val scale = minOf(1f, MAX_SIDE.toFloat() / maxOf(decoded.width, decoded.height))
        val matrix = Matrix().apply {
            postScale(scale, scale)
            postRotate(rotation)
        }
        val bmp = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        var quality = 80
        var out: ByteArray
        do {
            val bos = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, quality, bos)
            out = bos.toByteArray()
            quality -= 15
        } while (out.size > MAX_BYTES && quality > 20)
        out
    }

    suspend fun add(store: FamilyStore, parentId: String, bytes: ByteArray, memberId: String) {
        store.photos.document().set(
            mapOf(
                "parentId" to parentId,
                "data" to Blob.fromBytes(bytes),
                "createdBy" to memberId,
                "createdAt" to System.currentTimeMillis(),
            )
        ).await()
    }

    fun delete(store: FamilyStore, id: String) {
        store.photos.document(id).delete()
    }

    /** Silinen bir kaydın fotoğraflarını da siler. */
    fun deleteFor(store: FamilyStore, parentIds: Collection<String>) {
        parentIds.chunked(10).forEach { chunk ->
            store.photos.whereIn("parentId", chunk).get().addOnSuccessListener { snap ->
                snap.documents.forEach { it.reference.delete() }
            }
        }
    }
}
