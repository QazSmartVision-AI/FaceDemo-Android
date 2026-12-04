package ai.qazsmartvision.facedemo

import android.graphics.Bitmap
import ai.qazsmartvision.facesdk.FaceException
import ai.qazsmartvision.facesdk.FaceTemplate
import ai.qazsmartvision.facesdk.LivenessResult
import ai.qazsmartvision.facesdk.QsvFace

/** Detection, liveness, template and face attributes for one photo. */
internal class FaceAnalysis private constructor(
    val status: Status,
    val faceCount: Int,
    val faceCrop: Bitmap? = null,
    val liveness: LivenessResult? = null,
    /** Face sharpness (OFIQ, 0..100) from detection. */
    val sharpness: Float? = null,
    val template: FaceTemplate? = null,
    /** Face attributes (Face Demo Pro only; null in Face Demo). */
    val attributes: AttributeInfo? = null,
) {
    enum class Status { OK, NO_FACE, MULTIPLE_FACES }

    val isLive: Boolean
        get() = liveness != null && liveness.score >= Config.LIVENESS_THRESHOLD

    companion object {
        /**
         * Runs on a worker thread. The photo must contain exactly one face to be analyzed.
         * mirrorCrop flips the face crop left-right (a front camera photo, shown like the preview).
         */
        @Throws(FaceException::class)
        fun run(qsv: QsvFace, image: Bitmap, mirrorCrop: Boolean = false): FaceAnalysis {
            val faces = qsv.detect(image)
            if (faces.isEmpty()) return FaceAnalysis(Status.NO_FACE, 0)
            if (faces.size > 1) return FaceAnalysis(Status.MULTIPLE_FACES, faces.size)
            val face = faces[0]
            val liveness = qsv.checkLiveness(image, face)
            val template = qsv.extractTemplate(image, face)
            val attributes = Edition.analyzeAttributes(qsv, image, face)
            val crop = Images.cropFace(image, face.bounds(), 320, mirrorCrop)
            return FaceAnalysis(Status.OK, 1, crop, liveness, face.sharpness, template, attributes)
        }
    }
}
