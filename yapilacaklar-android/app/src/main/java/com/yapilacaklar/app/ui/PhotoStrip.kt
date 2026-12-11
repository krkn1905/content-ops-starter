package com.yapilacaklar.app.ui

import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.yapilacaklar.app.R
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.yapilacaklar.app.data.FamilyStore
import com.yapilacaklar.app.sync.Photo
import com.yapilacaklar.app.sync.Photos
import kotlinx.coroutines.launch
import java.io.File

/**
 * Bir kayda (iş, kalem, satın alma) ait fotoğrafları gösterir; galeriden ya da
 * kamerayla yeni fotoğraf eklemeye izin verir. Fotoğraflar ortaktır.
 */
@Composable
fun PhotoStrip(familyCode: String?, memberId: String, parentId: String, title: String = "Fotoğraflar") {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember(familyCode) { familyCode?.let { FamilyStore(it) } } ?: return
    var photos by remember(parentId) { mutableStateOf(emptyList<Photo>()) }
    var uploading by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<Photo?>(null) }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }

    DisposableEffect(store, parentId) {
        val reg = store.photos.whereEqualTo("parentId", parentId).addSnapshotListener { snap, _ ->
            if (snap != null) photos = snap.documents.mapNotNull { Photos.from(it) }.sortedBy { it.createdAt }
        }
        onDispose { reg.remove() }
    }

    fun upload(uri: Uri) {
        uploading = true
        scope.launch {
            try {
                val bytes = Photos.compress(context, uri)
                Photos.add(store, parentId, bytes, memberId)
            } catch (e: Exception) {
                Toast.makeText(context, "Fotoğraf eklenemedi: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                uploading = false
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) upload(uri)
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = cameraUri
        if (ok && uri != null) upload(uri)
    }

    Column(Modifier.fillMaxWidth()) {
        Text(
            if (photos.isEmpty()) title else "$title (${photos.size})",
            style = MaterialTheme.typography.labelLarge,
        )
        if (photos.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                items(photos, key = { it.id }) { p ->
                    val bmp = remember(p.id) { decodeThumb(p.bytes) }
                    if (bmp != null) {
                        Image(
                            bmp.asImageBitmap(),
                            contentDescription = "Fotoğraf",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { viewing = p },
                        )
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(
                enabled = !uploading,
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Galeri")
            }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(enabled = !uploading, onClick = {
                try {
                    val dir = File(context.cacheDir, "kamera").apply { mkdirs() }
                    val file = File(dir, "foto_${System.currentTimeMillis()}.jpg")
                    val uri = FileProvider.getUriForFile(context, context.packageName + ".fotolar", file)
                    cameraUri = uri
                    camera.launch(uri)
                } catch (e: Exception) {
                    Toast.makeText(context, "Kamera açılamadı", Toast.LENGTH_SHORT).show()
                }
            }) {
                Icon(painterResource(R.drawable.ic_camera), contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Kamera")
            }
            if (uploading) {
                Spacer(Modifier.width(8.dp))
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            }
        }
    }

    viewing?.let { p ->
        val full = remember(p.id) { BitmapFactory.decodeByteArray(p.bytes, 0, p.bytes.size) }
        var confirmDelete by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { viewing = null },
            text = {
                Box(Modifier.fillMaxWidth().heightIn(max = 520.dp), contentAlignment = Alignment.Center) {
                    if (full != null) {
                        Image(full.asImageBitmap(), contentDescription = "Fotoğraf", contentScale = ContentScale.Fit)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { viewing = null }) { Text("Kapat") } },
            dismissButton = {
                TextButton(onClick = {
                    if (confirmDelete) {
                        Photos.delete(store, p.id)
                        viewing = null
                    } else {
                        confirmDelete = true
                    }
                }) {
                    Text(if (confirmDelete) "Emin misiniz? Sil" else "Sil", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }
}

private fun decodeThumb(bytes: ByteArray) = try {
    val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
} catch (e: Exception) {
    null
}
