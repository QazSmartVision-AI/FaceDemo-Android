package ai.qazsmartvision.quickstart;

import android.graphics.Bitmap;
import ai.qazsmartvision.facesdk.Face;
import ai.qazsmartvision.facesdk.QsvFace;

/** Face SDK Quickstart (basic edition): recognition and liveness. */
final class Edition {
    /**
     * Face SDK license ("face") for ai.qazsmartvision.quickstart and ai.qazsmartvision.facedemo
     * (Android). Development license, valid through 2027-12-31.
     */
    static final String LICENSE = BuildConfig.QSV_LICENSE;

    private Edition() {}

    /** The basic SDK has no attribute analysis, so there is nothing to log. */
    static String analyzeAttributes(QsvFace qsv, Bitmap photo, Face face) {
        return null;
    }
}
