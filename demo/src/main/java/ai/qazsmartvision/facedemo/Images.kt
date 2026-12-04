package ai.qazsmartvision.facedemo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import java.io.IOException
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

internal object Images {
    /** Decodes an upright software bitmap no larger than maxEdge on its longest side. */
    @Throws(IOException::class)
    fun decode(context: Context, uri: Uri, maxEdge: Int): Bitmap {
        if (Build.VERSION.SDK_INT >= 28) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val width = info.size.width
                val height = info.size.height
                val edge = max(width, height)
                if (edge > maxEdge) {
                    val scale = maxEdge.toFloat() / edge
                    decoder.setTargetSize(max(1, (width * scale).roundToInt()),
                        max(1, (height * scale).roundToInt()))
                }
            }
        }

        val options = BitmapFactory.Options()
        options.inJustDecodeBounds = true
        context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, options) }
        val edge = max(options.outWidth, options.outHeight)
        if (edge <= 0) throw IOException("Image dimensions are unavailable.")
        options.inJustDecodeBounds = false
        options.inSampleSize = 1
        while (edge / options.inSampleSize > maxEdge) options.inSampleSize *= 2
        val image = context.contentResolver.openInputStream(uri).use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: throw IOException("Image could not be decoded.")
        return applyExif(context, uri, image)
    }

    private fun applyExif(context: Context, uri: Uri, image: Bitmap): Bitmap {
        val orientation = try {
            context.contentResolver.openInputStream(uri).use { input ->
                if (input == null) return image
                ExifInterface(input).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            }
        } catch (error: IOException) {
            return image
        }
        val transform = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> transform.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> transform.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> transform.setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { transform.setRotate(90f); transform.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_90 -> transform.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> { transform.setRotate(-90f); transform.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_270 -> transform.setRotate(-90f)
            else -> return image
        }
        val upright = Bitmap.createBitmap(image, 0, 0, image.width, image.height, transform, true)
        if (upright != image) image.recycle()
        return upright
    }

    /** Returns a square crop around the face, with margin, scaled to size x size. */
    fun cropFace(image: Bitmap, face: RectF, size: Int, mirror: Boolean = false): Bitmap {
        val side = max(face.width(), face.height()) * 1.6f
        // Keep the square inside the image.
        val edge = min(side.roundToInt(), min(image.width, image.height))
        val left = max(0, min((face.centerX() - side / 2).roundToInt(), image.width - edge))
        val top = max(0, min((face.centerY() - side / 2).roundToInt(), image.height - edge))
        val crop = Bitmap.createBitmap(image, left, top, edge, edge)
        val scaled = if (mirror) {
            // Flipped left-right, as the front camera preview shows it.
            val transform = Matrix().apply { setScale(-size.toFloat() / edge, size.toFloat() / edge) }
            Bitmap.createBitmap(crop, 0, 0, edge, edge, transform, true)
        } else {
            Bitmap.createScaledBitmap(crop, size, size, true)
        }
        if (crop != image && scaled != crop) crop.recycle()
        // The caller recycles the input after analysis. Android may return it for a full crop.
        return if (scaled == image) image.copy(Bitmap.Config.ARGB_8888, false) else scaled
    }

    /** Mean brightness (luma, 0..255) of the image, sampled on a 64 x 48 grid. */
    fun meanBrightness(image: Bitmap): Int {
        val columns = 64
        val rows = 48
        var sum = 0L
        for (j in 0 until rows) {
            val y = (j * 2 + 1) * image.height / (rows * 2)
            for (i in 0 until columns) {
                val c = image.getPixel((i * 2 + 1) * image.width / (columns * 2), y)
                sum += (299 * ((c shr 16) and 0xFF) + 587 * ((c shr 8) and 0xFF) + 114 * (c and 0xFF)) / 1000
            }
        }
        return (sum / (columns * rows)).toInt()
    }

    /** Rotates a camera bitmap upright; the result is unmirrored, as the SDK expects. */
    fun upright(raw: Bitmap, rotation: Int): Bitmap {
        if (rotation == 0) return raw
        val transform = Matrix().apply { postRotate(rotation.toFloat()) }
        val upright = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, transform, true)
        if (upright != raw) raw.recycle()
        return upright
    }

    /** Scales the bitmap down so its longest edge is at most maxEdge. */
    fun limit(image: Bitmap, maxEdge: Int): Bitmap {
        val edge = max(image.width, image.height)
        if (edge <= maxEdge) return image
        val scale = maxEdge.toFloat() / edge
        val scaled = Bitmap.createScaledBitmap(image,
            max(1, (image.width * scale).roundToInt()),
            max(1, (image.height * scale).roundToInt()), true)
        if (scaled != image) image.recycle()
        return scaled
    }
}
