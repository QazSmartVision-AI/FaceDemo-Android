package ai.qazsmartvision.facedemo;

import ai.qazsmartvision.facesdk.Face;
import ai.qazsmartvision.facesdk.QsvFace;
import android.graphics.Bitmap;

/** Face Demo (Face SDK, basic edition). */
final class Edition {
    /**
     * Face SDK license ("face") for this app (ai.qazsmartvision.facedemo, Android).
     * Development license, valid through 2027-12-31.
     */
    static final String LICENSE = BuildConfig.QSV_LICENSE;

    private Edition() {}

    /** The basic SDK has no attribute analysis. */
    static AttributeInfo analyzeAttributes(QsvFace qsv, Bitmap image, Face face) {
        return null;
    }
}
