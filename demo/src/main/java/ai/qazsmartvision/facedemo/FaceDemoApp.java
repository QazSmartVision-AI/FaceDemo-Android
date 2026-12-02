package ai.qazsmartvision.facedemo;

import android.app.Application;
import ai.qazsmartvision.facesdk.FaceException;
import ai.qazsmartvision.facesdk.QsvFace;
import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Owns the SDK instance, the enrolled-face store and the background worker. */
public final class FaceDemoApp extends Application {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private QsvFace qsvFace;
    private FaceStore store;

    static FaceDemoApp from(android.content.Context context) {
        return (FaceDemoApp) context.getApplicationContext();
    }

    /** Background thread for image decoding, inference and storage. */
    ExecutorService worker() {
        return worker;
    }

    /**
     * Returns the shared SDK instance, loading the models on first use. Call off the main
     * thread. QsvFace is thread-safe, so the camera and the worker can share it.
     */
    synchronized QsvFace face() throws FaceException {
        if (qsvFace == null) {
            qsvFace = QsvFace.create(this, Edition.LICENSE);
        }
        return qsvFace;
    }

    /** Returns the enrolled-face store, loading it on first use. Call off the main thread. */
    synchronized FaceStore store() {
        if (store == null) {
            store = new FaceStore(new File(getFilesDir(), "faces"));
        }
        return store;
    }
}
