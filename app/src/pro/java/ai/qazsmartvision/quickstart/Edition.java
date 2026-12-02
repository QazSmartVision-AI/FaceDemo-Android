package ai.qazsmartvision.quickstart;

import android.graphics.Bitmap;
import ai.qazsmartvision.facesdk.Face;
import ai.qazsmartvision.facesdk.FaceAttributes;
import ai.qazsmartvision.facesdk.FaceException;
import ai.qazsmartvision.facesdk.QsvFace;
import java.util.Locale;

/** Face SDK Pro Quickstart: adds QsvFace.analyzeAttributes. */
final class Edition {
    /** Development license for the Android Pro Quickstart, valid through 2027-12-31. */
    static final String LICENSE = BuildConfig.QSV_LICENSE;

    private Edition() {}

    /**
     * 4. (Pro) Analyze face attributes. Returns the results for the screen.
     * Head pose in degrees: yaw positive when the face turns toward the image's right,
     * pitch positive when looking up, roll positive when tilted counterclockwise.
     */
    static String analyzeAttributes(QsvFace qsv, Bitmap photo, Face face) throws FaceException {
        FaceAttributes attributes = qsv.analyzeAttributes(photo, face);
        return String.format(Locale.US,
                "analyzeAttributes(photo, face) → yaw %+.0f°, pitch %+.0f°, roll %+.0f°"
                        + "\nEstimated age %d · %s"
                        + "\n%s · %s"
                        + "\nEyes: image-left %s · image-right %s"
                        + "\nExpression: %s",
                attributes.yaw, attributes.pitch, attributes.roll,
                Math.round(attributes.ageYears), label(attributes.gender),
                attributes.hasMask() ? "Mask" : "No mask",
                attributes.hasGlasses() || attributes.hasSunglasses() ? "Glasses" : "No eyewear",
                attributes.isImageLeftEyeOpen() ? "open" : "closed",
                attributes.isImageRightEyeOpen() ? "open" : "closed",
                label(attributes.emotion));
    }

    private static String label(Enum<?> value) {
        String name = value.name();
        return name.substring(0, 1) + name.substring(1).toLowerCase(Locale.ROOT);
    }
}
