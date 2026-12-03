package ai.qazsmartvision.quickstart

import android.content.Context
import ai.qazsmartvision.facesdk.FaceException
import ai.qazsmartvision.facesdk.QsvFace

/**
 * One QsvFace instance shared by the whole app. Loading the models takes a few hundred
 * milliseconds, so create it once and reuse it; QsvFace is thread-safe.
 */
internal object Sdk {
    /** The SDK returns scores; the app decides. Live when LivenessResult.score >= this. */
    const val LIVENESS_THRESHOLD = 0.76f
    /** Same person when FaceTemplate.verify(a, b) >= this. */
    const val MATCH_THRESHOLD = 0.80f

    private var instance: QsvFace? = null

    /** Loads the models on first use. Call on a worker thread. */
    @Synchronized
    @Throws(FaceException::class)
    fun get(context: Context): QsvFace =
        instance ?: QsvFace.create(context.applicationContext, Edition.LICENSE).also { instance = it }
}
