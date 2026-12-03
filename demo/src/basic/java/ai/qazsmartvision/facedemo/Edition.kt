package ai.qazsmartvision.facedemo

import ai.qazsmartvision.facesdk.Face
import ai.qazsmartvision.facesdk.QsvFace
import android.graphics.Bitmap

/** Face Demo (Face SDK, basic edition). */
internal object Edition {
    /**
     * Face SDK license ("face") for this app (ai.qazsmartvision.facedemo, Android).
     * Development license, valid through 2027-12-31.
     */
    val LICENSE = BuildConfig.QSV_LICENSE

    /** The basic SDK has no attribute analysis. */
    @Suppress("UNUSED_PARAMETER")
    fun analyzeAttributes(qsv: QsvFace, image: Bitmap, face: Face): AttributeInfo? = null
}
