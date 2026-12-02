package ai.qazsmartvision.quickstart;

import android.graphics.Bitmap;
import ai.qazsmartvision.facesdk.Face;
import ai.qazsmartvision.facesdk.FaceException;
import ai.qazsmartvision.facesdk.FaceTemplate;
import ai.qazsmartvision.facesdk.LivenessResult;
import ai.qazsmartvision.facesdk.QsvFace;
import java.util.List;
import java.util.Locale;

/**
 * The Face SDK steps for one photo, in order:
 *
 * <ol>
 *   <li>{@link QsvFace#detect} finds the faces.</li>
 *   <li>{@link QsvFace#checkLiveness} scores whether the face is a live person.</li>
 *   <li>{@link QsvFace#extractTemplate} computes the face template used for comparison.</li>
 *   <li>Face SDK Pro only: {@code QsvFace.analyzeAttributes} estimates pose and other face attributes (see Edition).</li>
 * </ol>
 *
 * Two templates are then compared with {@link FaceTemplate#verify} (see MainActivity).
 * Each call is recorded in {@link #log} so the screen can show what the SDK returned.
 */
final class PhotoAnalysis {
    /** Faces found by detect(), largest first. */
    final List<Face> faces;
    /** Null unless exactly one face was found. */
    final LivenessResult liveness;
    /** Null unless exactly one face was found. */
    final FaceTemplate template;
    /** One line per SDK call: what was called and what it returned. */
    final String log;

    private PhotoAnalysis(List<Face> faces, LivenessResult liveness, FaceTemplate template, String log) {
        this.faces = faces;
        this.liveness = liveness;
        this.template = template;
        this.log = log;
    }

    /** Runs the SDK on one photo. Call on a worker thread. */
    static PhotoAnalysis run(QsvFace qsv, Bitmap photo) throws FaceException {
        StringBuilder log = new StringBuilder();

        // 1. Detect faces.
        List<Face> faces = qsv.detect(photo);
        log.append(line("detect(photo)", faces.size() == 1 ? "1 face" : faces.size() + " faces"));

        // Liveness and the template need exactly one face, so the result is unambiguous.
        if (faces.size() != 1) {
            log.append("→ needs exactly one face; skipped liveness and template");
            return new PhotoAnalysis(faces, null, null, log.toString());
        }
        Face face = faces.get(0);

        // 2. Check liveness. The score is in [0, 1]; the app decides the threshold.
        LivenessResult liveness = qsv.checkLiveness(photo, face);
        log.append(line("checkLiveness(photo, face)",
                String.format(Locale.US, "score %.2f", liveness.score)));

        // 3. Extract the face template (what verify() compares).
        FaceTemplate template = qsv.extractTemplate(photo, face);
        log.append(line("extractTemplate(photo, face)", "template"));

        // 4. Face SDK Pro only: face attributes. Null in the basic edition.
        String attributes = Edition.analyzeAttributes(qsv, photo, face);
        if (attributes != null) log.append(attributes).append('\n');

        return new PhotoAnalysis(faces, liveness, template, log.toString().trim());
    }

    private static String line(String call, String result) {
        return call + " → " + result + "\n";
    }
}
