package ai.qazsmartvision.facedemo

import ai.qazsmartvision.facesdk.Face
import ai.qazsmartvision.facesdk.FaceAttributes
import ai.qazsmartvision.facesdk.FaceException
import ai.qazsmartvision.facesdk.QsvFace
import android.graphics.Bitmap

/** Face Demo Pro (Face SDK Pro): adds face attributes. */
internal object Edition {
    /**
     * Face SDK Pro license ("face-pro") for this app (ai.qazsmartvision.facedemo.pro, Android).
     * Development license, valid through 2027-12-31.
     */
    val LICENSE = BuildConfig.QSV_LICENSE

    private val EMOTION_LABELS = intArrayOf(
        R.string.emotion_angry, R.string.emotion_disgusted, R.string.emotion_scared,
        R.string.emotion_happy, R.string.emotion_neutral, R.string.emotion_sad,
        R.string.emotion_surprised,
    )

    /** Face attributes from QsvFace.analyzeAttributes. */
    @Throws(FaceException::class)
    fun analyzeAttributes(qsv: QsvFace, image: Bitmap, face: Face): AttributeInfo {
        val a = qsv.analyzeAttributes(image, face)
        return AttributeInfo(
            yaw = a.yaw, pitch = a.pitch, roll = a.roll, ageYears = a.ageYears,
            female = a.gender == FaceAttributes.Gender.FEMALE,
            mask = a.hasMask(),
            eyewearLabel = if (a.hasGlasses()) R.string.eyewear_glasses else R.string.eyewear_none,
            leftEyeOpen = a.isImageLeftEyeOpen, rightEyeOpen = a.isImageRightEyeOpen,
            emotionLabel = EMOTION_LABELS[a.emotion.ordinal],
        )
    }
}
