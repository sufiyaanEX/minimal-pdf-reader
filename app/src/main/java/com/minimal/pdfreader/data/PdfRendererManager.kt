package com.minimal.pdfreader.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class PdfRendererManager(private val context: Context) {

    private var fileDescriptor: ParcelFileDescriptor? = null
    private var pdfRenderer: PdfRenderer? = null
    var pageCount: Int = 0
        private set

    // Keep up to 15 pages in memory (~25MB max) for instant 120Hz scrolling
    private val maxMemory = (Runtime.getRuntime().maxMemory() / 1024).toInt()
    private val cacheSize = maxMemory / 8 // Use 1/8th of available memory for cache
    private val bitmapCache = object : LruCache<Int, Bitmap>(cacheSize) {
        override fun sizeOf(key: Int, bitmap: Bitmap): Int {
            return bitmap.byteCount / 1024
        }
    }

    suspend fun openUri(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            close()
            
            val pfd = try {
                context.contentResolver.openFileDescriptor(uri, "r")
            } catch (e: Exception) {
                // If direct contentResolver read fails (e.g. specific WhatsApp stream), copy to local cache
                val tempFile = File(context.cacheDir, "current_reading.pdf")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        input.copyTo(output)
                    }
                }
                ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)
            } ?: throw IllegalStateException("Could not open file descriptor for URI")

            fileDescriptor = pfd
            val renderer = PdfRenderer(pfd)
            pdfRenderer = renderer
            pageCount = renderer.pageCount
            bitmapCache.evictAll()
            pageCount
        }
    }

    suspend fun getPageBitmap(pageIndex: Int, targetWidth: Int = 1080): Bitmap? = withContext(Dispatchers.IO) {
        if (pageIndex < 0 || pageIndex >= pageCount) return@withContext null

        bitmapCache.get(pageIndex)?.let { return@withContext it }

        val renderer = pdfRenderer ?: return@withContext null

        synchronized(renderer) {
            try {
                renderer.openPage(pageIndex).use { page ->
                    val aspectRatio = page.height.toFloat() / page.width.toFloat()
                    val width = targetWidth.coerceAtLeast(720)
                    val height = (width * aspectRatio).toInt()

                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    // Pre-fill with pure white so transparent PDFs render cleanly
                    val canvas = android.graphics.Canvas(bitmap)
                    canvas.drawColor(Color.WHITE)

                    val matrix = Matrix()
                    matrix.setScale(width.toFloat() / page.width.toFloat(), height.toFloat() / page.height.toFloat())

                    page.render(bitmap, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmapCache.put(pageIndex, bitmap)
                    bitmap
                }
            } catch (e: Exception) {
                null
            }
        }
    }

    fun close() {
        try {
            bitmapCache.evictAll()
            pdfRenderer?.close()
            pdfRenderer = null
            fileDescriptor?.close()
            fileDescriptor = null
            pageCount = 0
        } catch (_: Exception) {}
    }
}
