package ai.qazsmartvision.quickstart

import android.graphics.Bitmap
import ai.qazsmartvision.facesdk.Face
import ai.qazsmartvision.facesdk.FaceException
import ai.qazsmartvision.facesdk.FaceTemplate
import ai.qazsmartvision.facesdk.LivenessResult
import ai.qazsmartvision.facesdk.QsvFace
import java.util.Locale

/**
 * The Face SDK steps for one photo, in order:
 *
 * 1. [QsvFace.detect] finds the faces.
 * 2. [QsvFace.checkLiveness] scores whether the face is a live person.
 * 3. [QsvFace.extractTemplate] computes the face template used for comparison.
 * 4. Face SDK Pro only: `QsvFace.analyzeAttributes` estimates pose and other face attributes
 *    (see Edition).
 *
 * Two templates are then compared with [FaceTemplate.verify] (see MainActivity).
 * Each call is recorded in [log] so the screen can show what the SDK returned.
 */
internal class PhotoAnalysis private constructor(
    /** Faces found by detect(), largest first. */
    val faces: List<Face>,
    /** Null unless exactly one face was found. */
    val liveness: LivenessResult?,
    /** Null unless exactly one face was found. */
    val template: FaceTemplate?,
    /** One line per SDK call: what was called and what it returned. */
    val log: String,
) {
    companion object {
        /** Runs the SDK on one photo. Call on a worker thread. */
        @Throws(FaceException::class)
        fun run(qsv: QsvFace, photo: Bitmap): PhotoAnalysis {
            val log = StringBuilder()

            // 1. Detect faces.
            val faces = qsv.detect(photo)
            log.append(line("detect(photo)", if (faces.size == 1) "1 face" else "${faces.size} faces"))

            // Liveness and the template need exactly one face, so the result is unambiguous.
            if (faces.size != 1) {
                log.append("→ needs exactly one face; skipped liveness and template")
                return PhotoAnalysis(faces, null, null, log.toString())
            }
            val face = faces[0]

            // 2. Check liveness. The score is in [0, 1]; the app decides the threshold.
            val liveness = qsv.checkLiveness(photo, face)
            log.append(line("checkLiveness(photo, face)",
                String.format(Locale.US, "score %.2f", liveness.score)))

            // 3. Extract the face template (what verify() compares).
            val template = qsv.extractTemplate(photo, face)
            log.append(line("extractTemplate(photo, face)", "template"))

            // 4. Face SDK Pro only: face attributes. Null in the basic edition.
            Edition.analyzeAttributes(qsv, photo, face)?.let { log.append(it).append('\n') }

            return PhotoAnalysis(faces, liveness, template, log.toString().trim())
        }

        private fun line(call: String, result: String) = "$call → $result\n"
    }
}
