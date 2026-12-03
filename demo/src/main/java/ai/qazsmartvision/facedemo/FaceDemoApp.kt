package ai.qazsmartvision.facedemo

import android.app.Application
import android.content.Context
import ai.qazsmartvision.facesdk.FaceException
import ai.qazsmartvision.facesdk.QsvFace
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/** Owns the SDK instance, the enrolled-face store and the background worker. */
class FaceDemoApp : Application() {
    /** Background thread for image decoding, inference and storage. */
    internal val worker: ExecutorService = Executors.newSingleThreadExecutor()
    private var qsvFace: QsvFace? = null
    private var store: FaceStore? = null

    /**
     * Returns the shared SDK instance, loading the models on first use. Call off the main
     * thread. QsvFace is thread-safe, so the camera and the worker can share it.
     */
    @Synchronized
    @Throws(FaceException::class)
    internal fun face(): QsvFace =
        qsvFace ?: QsvFace.create(this, Edition.LICENSE).also { qsvFace = it }

    /** Returns the enrolled-face store, loading it on first use. Call off the main thread. */
    @Synchronized
    internal fun store(): FaceStore =
        store ?: FaceStore(File(filesDir, "faces")).also { store = it }

    internal companion object {
        fun from(context: Context): FaceDemoApp = context.applicationContext as FaceDemoApp
    }
}
