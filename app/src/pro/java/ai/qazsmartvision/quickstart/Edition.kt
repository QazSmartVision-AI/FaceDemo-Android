package ai.qazsmartvision.quickstart

import android.graphics.Bitmap
import ai.qazsmartvision.facesdk.Face
import ai.qazsmartvision.facesdk.FaceException
import ai.qazsmartvision.facesdk.QsvFace
import java.util.Locale
import kotlin.math.roundToInt

/** Face SDK Pro Quickstart: adds QsvFace.analyzeAttributes. */
internal object Edition {
    /** Development license for the Android Pro Quickstart, valid through 2027-12-31. */
    val LICENSE = BuildConfig.QSV_LICENSE

    /**
     * 4. (Pro) Analyze face attributes. Returns the results for the screen.
     * Head pose in degrees: yaw positive when the face turns toward the image's right,
     * pitch positive when looking up, roll positive when tilted counterclockwise.
     */
    @Throws(FaceException::class)
    fun analyzeAttributes(qsv: QsvFace, photo: Bitmap, face: Face): String {
        val attributes = qsv.analyzeAttributes(photo, face)
        return String.format(Locale.US,
            "analyzeAttributes(photo, face) → yaw %+.0f°, pitch %+.0f°, roll %+.0f°" +
                "\nEstimated age %d · %s" +
                "\n%s · %s" +
                "\nEyes: image-left %s · image-right %s" +
                "\nExpression: %s",
            attributes.yaw, attributes.pitch, attributes.roll,
            attributes.ageYears.roundToInt(), label(attributes.gender),
            if (attributes.hasMask()) "Mask" else "No mask",
            if (attributes.hasGlasses()) "Glasses" else "No eyewear",
            if (attributes.isImageLeftEyeOpen) "open" else "closed",
            if (attributes.isImageRightEyeOpen) "open" else "closed",
            label(attributes.emotion))
    }

    private fun label(value: Enum<*>): String =
        value.name.substring(0, 1) + value.name.substring(1).lowercase(Locale.ROOT)
}
