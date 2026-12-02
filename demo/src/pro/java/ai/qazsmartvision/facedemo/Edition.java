package ai.qazsmartvision.facedemo;

import ai.qazsmartvision.facesdk.Face;
import ai.qazsmartvision.facesdk.FaceAttributes;
import ai.qazsmartvision.facesdk.FaceException;
import ai.qazsmartvision.facesdk.QsvFace;
import android.graphics.Bitmap;

/** Face Demo Pro (Face SDK Pro): adds face attributes. */
final class Edition {
    /**
     * Face SDK Pro license ("face-pro") for this app (ai.qazsmartvision.facedemo.pro, Android).
     * Development license, valid through 2027-12-31.
     */
    static final String LICENSE = BuildConfig.QSV_LICENSE;

    private Edition() {}

    private static final int[] EMOTION_LABELS = {
            R.string.emotion_angry, R.string.emotion_disgusted, R.string.emotion_scared,
            R.string.emotion_happy, R.string.emotion_neutral, R.string.emotion_sad,
            R.string.emotion_surprised,
    };

    /** Face attributes from QsvFace.analyzeAttributes. */
    static AttributeInfo analyzeAttributes(QsvFace qsv, Bitmap image, Face face) throws FaceException {
        FaceAttributes a = qsv.analyzeAttributes(image, face);
        int eyewear = a.hasSunglasses() ? R.string.eyewear_sunglasses
                : a.hasGlasses() ? R.string.eyewear_glasses : R.string.eyewear_none;
        return new AttributeInfo(a.yaw, a.pitch, a.roll, a.ageYears,
                a.gender == FaceAttributes.Gender.FEMALE, a.hasMask(), eyewear,
                a.isImageLeftEyeOpen(), a.isImageRightEyeOpen(), EMOTION_LABELS[a.emotion.ordinal()]);
    }
}
