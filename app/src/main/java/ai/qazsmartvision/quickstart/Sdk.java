package ai.qazsmartvision.quickstart;

import android.content.Context;
import ai.qazsmartvision.facesdk.FaceException;
import ai.qazsmartvision.facesdk.QsvFace;

/**
 * One QsvFace instance shared by the whole app. Loading the models takes a few hundred
 * milliseconds, so create it once and reuse it; QsvFace is thread-safe.
 */
final class Sdk {
    /** The SDK returns scores; the app decides. Live when LivenessResult.score >= this. */
    static final float LIVENESS_THRESHOLD = 0.76f;
    /** Same person when FaceTemplate.verify(a, b) >= this. */
    static final float MATCH_THRESHOLD = 0.80f;

    private static QsvFace instance;

    private Sdk() {}

    /** Loads the models on first use. Call on a worker thread. */
    static synchronized QsvFace get(Context context) throws FaceException {
        if (instance == null) {
            instance = QsvFace.create(context.getApplicationContext(), Edition.LICENSE);
        }
        return instance;
    }
}
