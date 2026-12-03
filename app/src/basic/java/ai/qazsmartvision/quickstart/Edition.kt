package ai.qazsmartvision.quickstart

import android.graphics.Bitmap
import ai.qazsmartvision.facesdk.Face
import ai.qazsmartvision.facesdk.QsvFace

/** Face SDK Quickstart (basic edition): recognition and liveness. */
internal object Edition {
    /**
     * Face SDK license ("face") for ai.qazsmartvision.quickstart and ai.qazsmartvision.facedemo
     * (Android). Development license, valid through 2027-12-31.
     */
    val LICENSE = BuildConfig.QSV_LICENSE

    /** The basic SDK has no attribute analysis, so there is nothing to log. */
    @Suppress("UNUSED_PARAMETER")
    fun analyzeAttributes(qsv: QsvFace, photo: Bitmap, face: Face): String? = null
}
