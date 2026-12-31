package com.example.sabu.ui.importbook

import android.content.ActivityNotFoundException
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.example.sabu.data.local.CoverImageEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private const val COVER_DIR = "covers"
private const val MAX_CAMERA_COVERS = 5
private const val PREVIEW_MAX_SIDE_PX = 360

@Composable
fun rememberCoverPicker(
    onPicked: (String?) -> Unit,
    onUnavailable: (String) -> Unit,
    onRemove: () -> Unit,
): CoverActions {
    val context = LocalContext.current
    var pendingCameraUri by rememberSaveable { mutableStateOf<String?>(null) }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        onPicked(uri?.toString())
    }
    val files = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        onPicked(uri?.toString())
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        if (saved) onPicked(pendingCameraUri)
        pendingCameraUri = null
    }

    return CoverActions(
        pickFromGallery = {
            try {
                gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            } catch (_: ActivityNotFoundException) {
                onUnavailable("Galeri tidak tersedia di perangkat ini.")
            }
        },
        pickFromFiles = {
            try {
                files.launch("image/*")
            } catch (_: ActivityNotFoundException) {
                onUnavailable("Pengelola file tidak tersedia di perangkat ini.")
            }
        },
        takePhoto = {
            val uri = runCatching { newCameraCoverUri(context) }.getOrNull()
            if (uri == null) {
                onUnavailable("Tidak bisa menyiapkan file foto.")
            } else {
                pendingCameraUri = uri.toString()
                try {
                    camera.launch(uri)
                } catch (_: ActivityNotFoundException) {
                    pendingCameraUri = null
                    onUnavailable("Aplikasi kamera tidak ditemukan.")
                }
            }
        },
        remove = onRemove,
    )
}

private fun newCameraCoverUri(context: Context): Uri {
    val dir = File(context.cacheDir, COVER_DIR).apply { mkdirs() }
    dir.listFiles()
        ?.sortedByDescending { it.lastModified() }
        ?.drop(MAX_CAMERA_COVERS - 1)
        ?.forEach { it.delete() }
    val file = File(dir, "cover_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

sealed interface CoverPreview {
    data object None : CoverPreview
    data object Loading : CoverPreview
    data class Ready(val bitmap: ImageBitmap) : CoverPreview
    data object Failed : CoverPreview
}

@Composable
fun rememberCoverPreview(uri: String?): CoverPreview {
    val context = LocalContext.current
    val preview by produceState<CoverPreview>(initialValue = if (uri == null) CoverPreview.None else CoverPreview.Loading, uri) {
        if (uri == null) {
            value = CoverPreview.None
            return@produceState
        }
        value = CoverPreview.Loading
        val bitmap = withContext(Dispatchers.IO) {
            runCatching<Bitmap?> {
                CoverImageEncoder.decode(context.contentResolver, Uri.parse(uri), PREVIEW_MAX_SIDE_PX)
            }.getOrNull()
        }
        value = bitmap?.let { CoverPreview.Ready(it.asImageBitmap()) } ?: CoverPreview.Failed
    }
    return preview
}
