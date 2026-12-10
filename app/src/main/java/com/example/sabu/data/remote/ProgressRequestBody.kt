package com.example.sabu.data.remote

import android.content.ContentResolver
import android.net.Uri
import okhttp3.MediaType
import okhttp3.RequestBody
import okio.BufferedSink
import java.io.FileNotFoundException

/**
 * Body upload yang membaca file langsung dari `content://` URI (tanpa memuat semuanya ke memori)
 * sambil melaporkan progres ke [onProgress] (0f..1f).
 */
class ProgressRequestBody(
    private val resolver: ContentResolver,
    private val uri: Uri,
    private val mediaType: MediaType?,
    private val length: Long,
    private val onProgress: (Float) -> Unit,
) : RequestBody() {

    override fun contentType(): MediaType? = mediaType

    override fun contentLength(): Long = if (length > 0) length else -1

    /** Body hanya boleh dibaca sekali; juga membuat logging interceptor tidak ikut membaca isinya. */
    override fun isOneShot(): Boolean = true

    override fun writeTo(sink: BufferedSink) {
        val input = resolver.openInputStream(uri) ?: throw FileNotFoundException("File tidak bisa dibuka: $uri")
        input.use {
            val buffer = ByteArray(BUFFER_SIZE)
            var written = 0L
            while (true) {
                val read = it.read(buffer)
                if (read == -1) break
                sink.write(buffer, 0, read)
                written += read
                if (length > 0) onProgress((written.toFloat() / length).coerceAtMost(1f))
            }
        }
        onProgress(1f)
    }

    private companion object {
        const val BUFFER_SIZE = 16 * 1024
    }
}
