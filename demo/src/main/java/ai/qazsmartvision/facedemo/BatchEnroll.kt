package ai.qazsmartvision.facedemo

import android.graphics.Bitmap
import ai.qazsmartvision.facesdk.Face
import ai.qazsmartvision.facesdk.FaceException
import ai.qazsmartvision.facesdk.QsvFace

/** The result for one face in a photo with several faces. */
internal class EnrollOutcome(
    val crop: Bitmap,
    val name: String,
    /** True when the face matched an enrolled person and was added to them; false for a new person. */
    val added: Boolean,
    /** The match score against that person, when the face was added to them. */
    val score: Float,
    val photoCount: Int,
)

/**
 * Enrolls every face in a photo with more than one face, with no name prompt. A face that matches an enrolled
 * person (score at or above Config.MATCH_THRESHOLD) is added to that person; any other face becomes a new person
 * with a random name. Faces are handled in order, so two faces of the same person end up as one person.
 */
internal object BatchEnroll {
    @Throws(FaceException::class)
    fun run(qsv: QsvFace, store: FaceStore, image: Bitmap, faces: List<Face>, mirror: Boolean): List<EnrollOutcome> {
        val taken = store.people().map { it.name }.toMutableList()
        val outcomes = mutableListOf<EnrollOutcome>()
        for (face in faces) {
            val template = qsv.extractTemplate(image, face)
            val crop = Images.cropFace(image, face.bounds(), 320, mirror)
            val best = store.search(template, 1).firstOrNull()
            val existing = best?.takeIf { it.score >= Config.MATCH_THRESHOLD }?.let { store.get(it.id) }
            if (best != null && existing != null) {
                val person = store.enroll(existing.name, template, crop)
                outcomes += EnrollOutcome(crop, person.name, added = true, score = best.score, photoCount = person.photoCount)
            } else {
                val name = Names.random(taken)
                taken += name
                val person = store.enroll(name, template, crop)
                outcomes += EnrollOutcome(crop, person.name, added = false, score = 0f, photoCount = person.photoCount)
            }
        }
        return outcomes
    }
}
