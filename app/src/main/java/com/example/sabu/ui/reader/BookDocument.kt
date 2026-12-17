package com.example.sabu.ui.reader

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File

interface BookDocument : Closeable {
    val pageCount: Int

    fun pageAspect(index: Int): Float

    suspend fun render(index: Int, widthPx: Int): Bitmap?
}

class PdfBookDocument private constructor(
    private val descriptor: ParcelFileDescriptor,
    private val renderer: PdfRenderer,
    private val aspects: FloatArray,
) : BookDocument {

    private val mutex = Mutex()

    @Volatile
    private var closed = false
    private var released = false

    override val pageCount: Int get() = aspects.size

    override fun pageAspect(index: Int): Float = aspects.getOrElse(index) { DEFAULT_ASPECT }

    override suspend fun render(index: Int, widthPx: Int): Bitmap? = withContext(Dispatchers.IO) {
        mutex.withLock {
            try {
                if (closed || index !in aspects.indices || widthPx <= 0) return@withLock null
                val aspect = aspects[index]
                val maxWidthForPixels = kotlin.math.sqrt(MAX_RENDER_PIXELS * aspect).toInt()
                val width = widthPx.coerceAtMost(maxWidthForPixels).coerceAtLeast(1)
                val height = (width / aspect).toInt().coerceAtLeast(1)
                renderer.openPage(index).use { page ->
                    Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
                        eraseColor(Color.WHITE)
                        page.render(this, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    }
                }
            } finally {
                if (closed) release()
            }
        }
    }

    override fun close() {
        closed = true
        if (mutex.tryLock()) {
            try {
                release()
            } finally {
                mutex.unlock()
            }
        }
    }

    private fun release() {
        if (released) return
        released = true
        renderer.close()
        descriptor.close()
    }

    companion object {
        private const val DEFAULT_ASPECT = 0.707f
        private const val MAX_RENDER_PIXELS = 8_000_000f

        fun open(file: File): PdfBookDocument {
            val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = try {
                PdfRenderer(descriptor)
            } catch (e: Exception) {
                descriptor.close()
                throw e
            }
            val aspects = FloatArray(renderer.pageCount) { i ->
                renderer.openPage(i).use { page ->
                    if (page.height > 0) page.width.toFloat() / page.height else DEFAULT_ASPECT
                }
            }
            return PdfBookDocument(descriptor, renderer, aspects)
        }
    }
}
