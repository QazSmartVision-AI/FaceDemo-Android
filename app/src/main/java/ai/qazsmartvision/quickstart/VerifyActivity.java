package ai.qazsmartvision.quickstart;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.activity.ComponentActivity;
import ai.qazsmartvision.facesdk.FaceException;
import ai.qazsmartvision.facesdk.FaceTemplate;
import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 1:1 verification: are the people in two photos the same person?
 *
 * <p>For each photo the app runs detect(), checkLiveness() and extractTemplate()
 * ({@link PhotoAnalysis}), then compares the two templates with {@link FaceTemplate#verify}.
 */
public final class VerifyActivity extends ComponentActivity {
    private static final int MAX_IMAGE_EDGE = 1600;

    /** Inference runs here, never on the UI thread. */
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Slot[] slots = new Slot[2];
    private PhotoPicker picker;
    private TextView sdkStatus;
    private TextView verdict;
    private TextView verdictDetail;

    /** One of the two photos being compared. Fields are used on the UI thread. */
    private static final class Slot {
        ImageView image;
        TextView status;
        /** Null until the photo has exactly one face. */
        FaceTemplate template;
        boolean live;
        int generation;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_verify);
        picker = new PhotoPicker(this, (request, photo) -> analyze(slots[request], photo));
        picker.restore(savedInstanceState);
        sdkStatus = findViewById(R.id.sdk_status);
        verdict = findViewById(R.id.verdict);
        verdictDetail = findViewById(R.id.verdict_detail);
        bindSlot(0, R.id.photo1_image, R.id.photo1_status, R.id.photo1_gallery, R.id.photo1_camera);
        bindSlot(1, R.id.photo2_image, R.id.photo2_status, R.id.photo2_gallery, R.id.photo2_camera);
        showComparison();
    }

    private void bindSlot(int index, int image, int status, int gallery, int camera) {
        Slot slot = new Slot();
        slot.image = findViewById(image);
        slot.status = findViewById(status);
        findViewById(gallery).setOnClickListener(view -> picker.fromGallery(index));
        findViewById(camera).setOnClickListener(view -> picker.fromCamera(index));
        slots[index] = slot;
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        picker.save(state);
    }

    /** Decodes the photo and runs the SDK on the worker, then shows the result. */
    private void analyze(Slot slot, Uri uri) {
        int generation = ++slot.generation;
        slot.template = null;
        slot.status.setText(R.string.analyzing);
        showComparison();
        worker.execute(() -> {
            String status;
            Bitmap preview = null;
            FaceTemplate template = null;
            boolean live = false;
            try {
                PhotoAnalysis analysis;
                Bitmap photo = Images.decode(this, uri, MAX_IMAGE_EDGE);
                try {
                    analysis = PhotoAnalysis.run(Sdk.get(this), photo);
                    preview = Images.withFaceBoxes(photo, analysis.faces);
                } finally {
                    photo.recycle();
                }
                template = analysis.template;
                StringBuilder text = new StringBuilder(analysis.log);
                if (analysis.liveness != null) {
                    live = analysis.liveness.score >= Sdk.LIVENESS_THRESHOLD;
                    text.append('\n').append(getString(live ? R.string.live : R.string.spoof,
                            analysis.liveness.score, Sdk.LIVENESS_THRESHOLD));
                }
                status = text.toString();
            } catch (FaceException error) {
                status = getString(R.string.sdk_error, error.code.name(), error.getMessage());
            } catch (IOException | SecurityException error) {
                status = getString(R.string.image_error);
            }
            String finalStatus = status;
            Bitmap finalPreview = preview;
            FaceTemplate finalTemplate = template;
            boolean finalLive = live;
            runOnUiThread(() -> {
                if (isDestroyed() || generation != slot.generation) return;
                sdkStatus.setText(R.string.sdk_loaded);
                if (finalPreview != null) slot.image.setImageBitmap(finalPreview);
                slot.status.setText(finalStatus);
                slot.template = finalTemplate;
                slot.live = finalLive;
                showComparison();
            });
        });
    }

    /** 1:1 verification: compares the two templates once both photos are analyzed. */
    private void showComparison() {
        FaceTemplate first = slots[0].template;
        FaceTemplate second = slots[1].template;
        if (first == null || second == null) {
            verdict.setText(R.string.verdict_waiting);
            verdict.setTextColor(Color.GRAY);
            verdictDetail.setText(R.string.verdict_waiting_detail);
            return;
        }

        float score = FaceTemplate.verify(first, second);
        boolean same = score >= Sdk.MATCH_THRESHOLD;
        verdict.setText(same ? R.string.verdict_same : R.string.verdict_different);
        verdict.setTextColor(same ? Color.rgb(27, 127, 59) : Color.rgb(186, 26, 26));

        StringBuilder detail = new StringBuilder(String.format(Locale.US,
                "FaceTemplate.verify(template1, template2) → %.2f%n", score));
        detail.append(getString(R.string.verdict_rule, score, same ? "≥" : "<", Sdk.MATCH_THRESHOLD));
        if (!slots[0].live || !slots[1].live) {
            detail.append('\n').append(getString(R.string.verdict_spoof_note));
        }
        verdictDetail.setText(detail);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        worker.shutdown();
    }
}
