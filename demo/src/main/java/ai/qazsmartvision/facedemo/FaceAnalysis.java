package ai.qazsmartvision.facedemo;

import android.graphics.Bitmap;
import ai.qazsmartvision.facesdk.Face;
import ai.qazsmartvision.facesdk.FaceException;
import ai.qazsmartvision.facesdk.FaceTemplate;
import ai.qazsmartvision.facesdk.LivenessResult;
import ai.qazsmartvision.facesdk.QsvFace;
import java.util.List;

/** Detection, liveness, template and face attributes for one photo. */
final class FaceAnalysis {
    enum Status { OK, NO_FACE, MULTIPLE_FACES }

    final Status status;
    final int faceCount;
    final Bitmap faceCrop;
    final LivenessResult liveness;
    final FaceTemplate template;
    /** Face attributes (Face Demo Pro only; null in Face Demo). */
    final AttributeInfo attributes;

    private FaceAnalysis(Status status, int faceCount, Bitmap faceCrop,
            LivenessResult liveness, FaceTemplate template, AttributeInfo attributes) {
        this.status = status;
        this.faceCount = faceCount;
        this.faceCrop = faceCrop;
        this.liveness = liveness;
        this.template = template;
        this.attributes = attributes;
    }

    boolean isLive() {
        return liveness != null && liveness.score >= Config.LIVENESS_THRESHOLD;
    }

    /** Runs on a worker thread. The photo must contain exactly one face to be analyzed. */
    static FaceAnalysis run(QsvFace qsv, Bitmap image) throws FaceException {
        List<Face> faces = qsv.detect(image);
        if (faces.isEmpty()) return new FaceAnalysis(Status.NO_FACE, 0, null, null, null, null);
        if (faces.size() > 1) {
            return new FaceAnalysis(Status.MULTIPLE_FACES, faces.size(), null, null, null, null);
        }
        Face face = faces.get(0);
        LivenessResult liveness = qsv.checkLiveness(image, face);
        FaceTemplate template = qsv.extractTemplate(image, face);
        AttributeInfo attributes = Edition.analyzeAttributes(qsv, image, face);
        Bitmap crop = Images.cropFace(image, face.bounds(), 320);
        return new FaceAnalysis(Status.OK, 1, crop, liveness, template, attributes);
    }
}
