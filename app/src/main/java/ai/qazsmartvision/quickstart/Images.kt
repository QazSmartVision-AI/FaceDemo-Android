package ai.qazsmartvision.quickstart

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import ai.qazsmartvision.facesdk.Face
import java.io.IOException
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Image helpers that are not part of the SDK. */
internal object Images {
    /**
     * Decodes a photo as an upright software bitmap, at most maxEdge pixels on its longest
     * side. The SDK expects upright images, so EXIF rotation is applied.
     */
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
        return rotateByExif(context, uri, image)
    }

    private fun rotateByExif(context: Context, uri: Uri, image: Bitmap): Bitmap {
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

    /** Returns a square crop around the face, scaled to size x size, for display. */
    fun cropFace(photo: Bitmap, face: Face, size: Int): Bitmap {
        val box = face.bounds()
        val side = min((max(box.width(), box.height()) * 1.4f).roundToInt(), min(photo.width, photo.height))
        val left = max(0, min((box.centerX() - side / 2f).roundToInt(), photo.width - side))
        val top = max(0, min((box.centerY() - side / 2f).roundToInt(), photo.height - side))
        val crop = Bitmap.createBitmap(photo, left, top, side, side)
        val scaled = Bitmap.createScaledBitmap(crop, size, size, true)
        if (scaled != crop) crop.recycle()
        return scaled
    }

    /** Returns a copy of the photo with a box around each detected face. */
    fun withFaceBoxes(photo: Bitmap, faces: List<Face>): Bitmap {
        val copy = photo.copy(Bitmap.Config.ARGB_8888, true)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(3f, max(photo.width, photo.height) / 150f)
            color = Color.rgb(47, 116, 224)
        }
        val canvas = Canvas(copy)
        for (face in faces) canvas.drawRect(face.bounds(), paint)
        return copy
    }
}
