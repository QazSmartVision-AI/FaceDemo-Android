package ai.qazsmartvision.facedemo

import android.content.res.ColorStateList
import android.view.View
import android.widget.TextView
import androidx.annotation.IdRes
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import ai.qazsmartvision.facesdk.LivenessResult
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Small shared UI helpers. */
internal object Ui {
    /** Shows "Live 0.95" or "Spoof 0.31" in green or red on a pill-shaped label. */
    fun showLiveness(label: TextView, liveness: LivenessResult) = showLiveness(label, liveness.score)

    /** Shows "Live 0.95" or "Spoof 0.31" for a liveness score. */
    fun showLiveness(label: TextView, score: Float) {
        val context = label.context
        val live = score >= Config.LIVENESS_THRESHOLD
        label.text = context.getString(if (live) R.string.liveness_live else R.string.liveness_spoof,
            score)
        label.setCompoundDrawablesRelativeWithIntrinsicBounds(
            if (live) R.drawable.ic_verified else R.drawable.ic_error, 0, 0, 0)
        val color = ContextCompat.getColor(context, if (live) R.color.live else R.color.spoof)
        val container = ContextCompat.getColor(context,
            if (live) R.color.live_container else R.color.spoof_container)
        label.setTextColor(color)
        label.compoundDrawableTintList = ColorStateList.valueOf(color)
        label.backgroundTintList = ColorStateList.valueOf(container)
    }

    /** "Y +6°  P −8°  R +12°" (yaw, pitch, roll) for a face's head pose. */
    fun formatPose(yaw: Float, pitch: Float, roll: Float): String =
        String.format(Locale.US, "Y %+d°  P %+d°  R %+d°",
            yaw.roundToInt(), pitch.roundToInt(), roll.roundToInt())
            .replace('-', '−')

    /** A short description, e.g. "Facing the camera" or "Turned right, looking up". */
    fun describePose(yaw: Float, pitch: Float, roll: Float): String {
        val parts = mutableListOf<String>()
        if (abs(yaw) >= 15) parts += if (yaw > 0) "turned right" else "turned left"
        if (abs(pitch) >= 15) parts += if (pitch > 0) "looking up" else "looking down"
        if (abs(roll) >= 15) parts += "head tilted"
        if (parts.isEmpty()) return "Facing the camera"
        return parts.joinToString(", ").replaceFirstChar { it.uppercaseChar() }
    }

    /**
     * Fills an attribute container (card_attributes / live panel), or hides it in Face Demo.
     *
     * @param mirrored whether the image is shown mirrored (front camera preview), so left/right
     *     and the signs of yaw and roll match what the user sees.
     */
    fun showAttributes(container: View, a: AttributeInfo?, mirrored: Boolean = false) {
        if (a == null) {
            container.visibility = View.GONE
            return
        }
        container.visibility = View.VISIBLE
        val context = container.context
        val leftEyeOpen = if (mirrored) a.rightEyeOpen else a.leftEyeOpen
        val rightEyeOpen = if (mirrored) a.leftEyeOpen else a.rightEyeOpen
        val yaw = if (mirrored) -a.yaw else a.yaw
        val roll = if (mirrored) -a.roll else a.roll

        val eyes = when {
            leftEyeOpen && rightEyeOpen -> R.string.eyes_open
            !leftEyeOpen && !rightEyeOpen -> R.string.eyes_closed
            leftEyeOpen -> R.string.eyes_right_closed
            else -> R.string.eyes_left_closed
        }

        setAttribute(container, R.id.attr_age, R.string.attr_age,
            String.format(Locale.getDefault(), "%d", a.ageYears.roundToInt()))
        setAttribute(container, R.id.attr_gender, R.string.attr_gender,
            context.getString(if (a.female) R.string.gender_female else R.string.gender_male))
        setAttribute(container, R.id.attr_expression, R.string.attr_expression,
            context.getString(a.emotionLabel))
        setAttribute(container, R.id.attr_mask, R.string.attr_mask,
            context.getString(if (a.mask) R.string.mask_present else R.string.mask_absent))
        setAttribute(container, R.id.attr_eyewear, R.string.attr_eyewear,
            context.getString(a.eyewearLabel))
        setAttribute(container, R.id.attr_eyes, R.string.attr_eyes, context.getString(eyes))
        setAttribute(container, R.id.attr_pose, R.string.attr_head_pose,
            describePose(yaw, a.pitch, roll))
        container.findViewById<TextView>(R.id.attr_pose_angles).text = formatPose(yaw, a.pitch, roll)
    }

    private fun setAttribute(container: View, @IdRes id: Int, @StringRes label: Int, value: CharSequence) {
        val item = container.findViewById<View>(id)
        item.findViewById<TextView>(R.id.attribute_label).setText(label)
        item.findViewById<TextView>(R.id.attribute_value).text = value
    }
}
