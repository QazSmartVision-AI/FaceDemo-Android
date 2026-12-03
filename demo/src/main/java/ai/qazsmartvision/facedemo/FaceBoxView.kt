package ai.qazsmartvision.facedemo

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import kotlin.math.max
import kotlin.math.min

/** Draws face boxes, with optional labels, from an analysis frame over a FILL_CENTER preview. */
class FaceBoxView(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    /** One face box. label may be null. */
    internal class Box(val bounds: RectF, val color: Int, val label: String?)

    private val density = resources.displayMetrics.density
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3 * density
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 16 * density
        isFakeBoldText = true
    }
    private val defaultColor = ContextCompat.getColor(context, R.color.brand_accent)
    private var boxes: List<Box> = emptyList()
    private var imageWidth = 0
    private var imageHeight = 0
    private var mirrored = false

    /** Unlabelled boxes in the brand accent color. */
    internal fun show(faces: List<RectF>, imageWidth: Int, imageHeight: Int, mirrored: Boolean) {
        showBoxes(faces.map { Box(it, defaultColor, null) }, imageWidth, imageHeight, mirrored)
    }

    /** Boxes are in the upright, unmirrored frame; mirrored flips them to match the preview. */
    internal fun showBoxes(boxes: List<Box>, imageWidth: Int, imageHeight: Int, mirrored: Boolean) {
        this.boxes = boxes
        this.imageWidth = imageWidth
        this.imageHeight = imageHeight
        this.mirrored = mirrored
        invalidate()
    }

    internal fun clear() {
        boxes = emptyList()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (imageWidth == 0 || imageHeight == 0) return
        val scale = max(width / imageWidth.toFloat(), height / imageHeight.toFloat())
        val dx = (width - imageWidth * scale) / 2f
        val dy = (height - imageHeight * scale) / 2f
        val radius = 12 * density
        val pad = 8 * density
        for (box in boxes) {
            var left = box.bounds.left * scale + dx
            var right = box.bounds.right * scale + dx
            if (mirrored) {
                val flipped = width - right
                right = width - left
                left = flipped
            }
            val top = box.bounds.top * scale + dy
            val bottom = box.bounds.bottom * scale + dy
            stroke.color = box.color
            canvas.drawRoundRect(left, top, right, bottom, radius, radius, stroke)
            val label = box.label ?: continue

            // Label chip above the box (below it if there is no room).
            val textWidth = text.measureText(label)
            val chipHeight = text.textSize + 2 * pad
            var chipTop = top - chipHeight - 6 * density
            if (chipTop < 0) chipTop = bottom + 6 * density
            val chipLeft = max(0f, min(left, width - textWidth - 2 * pad))
            fill.color = box.color
            canvas.drawRoundRect(chipLeft, chipTop, chipLeft + textWidth + 2 * pad,
                chipTop + chipHeight, chipHeight / 2, chipHeight / 2, fill)
            canvas.drawText(label, chipLeft + pad,
                chipTop + pad + text.textSize - text.descent() / 2, text)
        }
    }
}
