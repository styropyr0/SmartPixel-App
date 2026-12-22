package com.matrix.smartpixel.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Movie
import android.graphics.Paint
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import androidx.exifinterface.media.ExifInterface
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

class ClipReader(private val context: Context) {
    suspend fun read(uri: Uri, onProgress: (Float) -> Unit): Clip? = withContext(Dispatchers.IO) {
        val type = context.contentResolver.getType(uri).orEmpty()
        when {
            type.startsWith("video/") -> video(uri) { ensureActive(); onProgress(it) }
            type == "image/gif" -> gif(uri) { ensureActive(); onProgress(it) } ?: picture(uri)
            else -> picture(uri)
        }
    }

    private fun bytes(uri: Uri) = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }

    private fun picture(uri: Uri): Clip? {
        val data = bytes(uri) ?: return null
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(data, 0, data.size, size)
        if (size.outWidth <= 0 || size.outHeight <= 0) return null
        var sample = 1
        while (maxOf(size.outWidth, size.outHeight) / (sample * 2) >= PICTURE_SIZE) sample *= 2
        val whole = BitmapFactory.decodeByteArray(data, 0, data.size, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val turn = when (data.inputStream().use { runCatching { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) }.getOrDefault(1) }) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        val scale = (PICTURE_SIZE.toFloat() / maxOf(whole.width, whole.height)).coerceAtMost(1f)
        val matrix = Matrix().apply { postScale(scale, scale); postRotate(turn) }
        val small = Bitmap.createBitmap(whole, 0, 0, whole.width, whole.height, matrix, true)
        return Clip(small.width, small.height, listOf(small.pixels()), listOf(0))
    }

    @Suppress("DEPRECATION")
    private fun gif(uri: Uri, onProgress: (Float) -> Unit): Clip? {
        val data = bytes(uri) ?: return null
        val times = gifTimes(data) ?: return null
        val movie = Movie.decodeByteArray(data, 0, data.size) ?: return null
        if (movie.width() <= 0 || movie.height() <= 0) return null
        val scale = (FRAME_SIZE.toFloat() / maxOf(movie.width(), movie.height())).coerceAtMost(1f)
        val w = (movie.width() * scale).roundToInt().coerceAtLeast(1)
        val h = (movie.height() * scale).roundToInt().coerceAtLeast(1)
        val bitmap = createBitmap(w, h)
        val canvas = Canvas(bitmap).apply { scale(w.toFloat() / movie.width(), h.toFloat() / movie.height()) }
        val smooth = Paint(Paint.FILTER_BITMAP_FLAG)
        val frames = ArrayList<IntArray>()
        var start = 0
        for (time in times) {
            if (start >= MAX_TIME) break
            movie.setTime(start + time / 2)
            bitmap.eraseColor(0)
            movie.draw(canvas, 0f, 0f, smooth)
            frames += bitmap.pixels()
            start += time
            onProgress(frames.size.toFloat() / times.size)
        }
        return Clip(w, h, frames, times.take(frames.size), frames.size < times.size)
    }

    private fun video(uri: Uri, onProgress: (Float) -> Unit): Clip? {
        val reader = MediaMetadataRetriever()
        try {
            reader.setDataSource(context, uri)
            val duration = reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toIntOrNull() ?: return null
            val end = duration.coerceIn(1, MAX_TIME)
            var w = 0
            var h = 0
            val frames = ArrayList<IntArray>()
            for (t in 0 until end step VIDEO_STEP) {
                onProgress(t.toFloat() / end)
                val at = t * 1000L
                val shot = (if (Build.VERSION.SDK_INT >= 27) {
                    reader.getScaledFrameAtTime(at, MediaMetadataRetriever.OPTION_CLOSEST, FRAME_SIZE, FRAME_SIZE)
                } else {
                    reader.getFrameAtTime(at, MediaMetadataRetriever.OPTION_CLOSEST)
                }) ?: continue
                if (w == 0) {
                    val scale = (FRAME_SIZE.toFloat() / maxOf(shot.width, shot.height)).coerceAtMost(1f)
                    w = (shot.width * scale).roundToInt().coerceAtLeast(1)
                    h = (shot.height * scale).roundToInt().coerceAtLeast(1)
                }
                frames += shot.scale(w, h).pixels()
            }
            if (frames.isEmpty()) return null
            return Clip(w, h, frames, List(frames.size) { VIDEO_STEP }, duration > MAX_TIME)
        } finally {
            reader.release()
        }
    }

    private fun Bitmap.pixels() = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }

    companion object {
        const val MAX_TIME = 15_000
        private const val VIDEO_STEP = 100
        private const val PICTURE_SIZE = 400
        private const val FRAME_SIZE = 160
    }
}
