package com.potpals.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Shader
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.util.UUID
import kotlin.math.max

/** Cartoon cutouts made from the person's own photos. The photos themselves are not kept. */
object PhotoStore {
    const val WIDE = 500
    const val TALL = 418
    private val seen = HashMap<String, ImageBitmap?>()

    fun load(context: Context, name: String): ImageBitmap? = seen.getOrPut(name) {
        listOf(File(context.filesDir, name), File(context.cacheDir, name)).firstOrNull { it.exists() }
            ?.let { BitmapFactory.decodeFile(it.path) }?.asImageBitmap()
    }

    /** Reads a photo upright and at a sensible size, or null if it can't be read. */
    fun read(context: Context, uri: Uri): Bitmap? = runCatching {
        val open = { context.contentResolver.openInputStream(uri)!! }
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open().use { BitmapFactory.decodeStream(it, null, size) }
        val options = BitmapFactory.Options().apply {
            inSampleSize = 1
            while (max(size.outWidth, size.outHeight) / (inSampleSize * 2) >= 1400) inSampleSize *= 2
        }
        val bitmap = open().use { BitmapFactory.decodeStream(it, null, options) }!!
        val turn = runCatching {
            when (open().use { ExifInterface(it) }.getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        }.getOrDefault(0f)
        if (turn == 0f) bitmap
        else Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(turn) }, true)
    }.getOrNull()

    /** Draws the framed part of the photo as a cartoon and returns its file name, or null if no plant was found. */
    fun cartoon(context: Context, photo: Bitmap, left: Float, top: Float, scale: Float): String? {
        val framed = Bitmap.createBitmap(WIDE, TALL, Bitmap.Config.ARGB_8888)
        Canvas(framed).apply {
            // Where the photo doesn't reach, its edge colours carry on, so a gap still reads as background.
            drawPaint(Paint(Paint.FILTER_BITMAP_FLAG).apply {
                shader = BitmapShader(photo, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                    .apply { setLocalMatrix(Matrix().apply { setScale(scale, scale); postTranslate(left, top) }) }
            })
        }
        val px = IntArray(WIDE * TALL)
        framed.getPixels(px, 0, WIDE, 0, 0, WIDE, TALL)
        val art = Cartoon.draw(px, WIDE, TALL) ?: return null
        val cut = Cartoon.trim(art, WIDE, TALL)
        val out = Bitmap.createBitmap(cut.pixels, cut.width, cut.height, Bitmap.Config.ARGB_8888)
        val name = "plant-${UUID.randomUUID()}.png"
        File(context.cacheDir, name).outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return name
    }

    /** A cartoon only becomes permanent once its plant is added. */
    fun keep(context: Context, name: String) {
        val draft = File(context.cacheDir, name)
        if (draft.exists()) { draft.copyTo(File(context.filesDir, name), overwrite = true); draft.delete() }
    }

    fun delete(context: Context, name: String) { File(context.filesDir, name).delete(); seen.remove(name) }

    /** A fresh file for the camera app to write into. */
    fun cameraFile(context: Context): File {
        val folder = File(context.cacheDir, "camera").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        return File(folder, "${UUID.randomUUID()}.jpg")
    }
}
