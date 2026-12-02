package ai.qazsmartvision.facedemo;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;
import android.util.Size;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.core.resolutionselector.AspectRatioStrategy;
import androidx.camera.core.resolutionselector.ResolutionSelector;
import androidx.camera.core.resolutionselector.ResolutionStrategy;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import com.google.common.util.concurrent.ListenableFuture;
import ai.qazsmartvision.facesdk.Face;
import ai.qazsmartvision.facesdk.FaceTemplate;
import ai.qazsmartvision.facesdk.LivenessResult;
import ai.qazsmartvision.facesdk.QsvFace;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Real-time 1:N identification. For every camera frame with exactly one face it runs
 * liveness, extracts a template and searches the enrolled faces. Scores are smoothed over a
 * few frames so the result does not flicker.
 */
public final class LiveIdentifyActivity extends AppCompatActivity {
    private static final String TAG = "LiveIdentify";
    private static final String USE_FRONT = "useFront";
    /** Frames that vote on the identity. */
    private static final int VOTE_WINDOW = 5;
    /** Votes needed before a name (or "unknown") is shown. */
    private static final int VOTES_NEEDED = 3;
    /** Weight of the newest liveness score in the running average. */
    private static final float LIVENESS_SMOOTHING = 0.4f;
    private static final String UNKNOWN = "";

    private final ExecutorService analysisExecutor = Executors.newSingleThreadExecutor();
    private final ActivityResultLauncher<String> permission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    startCamera();
                } else {
                    Toast.makeText(this, R.string.camera_permission_denied, Toast.LENGTH_LONG).show();
                    finish();
                }
            });

    private PreviewView previewView;
    private FaceBoxView boxes;
    private View panel;
    private ImageView panelPhoto;
    private TextView panelTitle;
    private TextView panelDetail;
    private TextView panelLiveness;
    private View panelAttributes;
    private TextView hint;
    private TextView stats;
    private ProcessCameraProvider cameraProvider;
    private boolean useFront = true;

    // Used only on analysisExecutor.
    private final ArrayDeque<String> votes = new ArrayDeque<>();
    private final Map<String, Bitmap> thumbnails = new HashMap<>();
    private float smoothedLiveness = -1;
    private long lastFrameAt;
    private float fps;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_live_identify);
        if (savedInstanceState != null) useFront = savedInstanceState.getBoolean(USE_FRONT, true);
        previewView = findViewById(R.id.preview);
        boxes = findViewById(R.id.boxes);
        panel = findViewById(R.id.panel);
        panelPhoto = findViewById(R.id.panel_photo);
        panelTitle = findViewById(R.id.panel_title);
        panelDetail = findViewById(R.id.panel_detail);
        panelLiveness = findViewById(R.id.panel_liveness);
        panelAttributes = findViewById(R.id.attributes);
        hint = findViewById(R.id.hint);
        stats = findViewById(R.id.stats);
        findViewById(R.id.close).setOnClickListener(view -> finish());
        findViewById(R.id.switch_camera).setOnClickListener(view -> {
            useFront = !useFront;
            analysisExecutor.execute(this::resetTracking);
            boxes.clear();
            bindCamera();
        });
        panel.setVisibility(View.GONE);

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            permission.launch(Manifest.permission.CAMERA);
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean(USE_FRONT, useFront);
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(this);
        future.addListener(() -> {
            try {
                cameraProvider = future.get();
                bindCamera();
            } catch (Exception error) {
                Toast.makeText(this, R.string.camera_unavailable, Toast.LENGTH_LONG).show();
                finish();
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void bindCamera() {
        if (cameraProvider == null || isFinishing()) return;
        CameraSelector selector = useFront
                ? CameraSelector.DEFAULT_FRONT_CAMERA : CameraSelector.DEFAULT_BACK_CAMERA;
        try {
            if (!cameraProvider.hasCamera(selector)) {
                useFront = !useFront;
                selector = useFront
                        ? CameraSelector.DEFAULT_FRONT_CAMERA : CameraSelector.DEFAULT_BACK_CAMERA;
            }
        } catch (Exception error) {
            Log.w(TAG, "Camera information unavailable.", error);
        }
        // Preview and analysis share 4:3 so boxes line up with the preview.
        ResolutionSelector previewSize = new ResolutionSelector.Builder()
                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                .build();
        ResolutionSelector analysisSize = new ResolutionSelector.Builder()
                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                .setResolutionStrategy(new ResolutionStrategy(new Size(640, 480),
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
                .build();
        Preview preview = new Preview.Builder().setResolutionSelector(previewSize).build();
        preview.setSurfaceProvider(previewView.getSurfaceProvider());
        ImageAnalysis analysis = new ImageAnalysis.Builder()
                .setResolutionSelector(analysisSize)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                .build();
        boolean mirrored = useFront;
        analysis.setAnalyzer(analysisExecutor, image -> analyze(image, mirrored));
        cameraProvider.unbindAll();
        try {
            cameraProvider.bindToLifecycle(this, selector, preview, analysis);
        } catch (IllegalArgumentException | IllegalStateException error) {
            Toast.makeText(this, R.string.camera_unavailable, Toast.LENGTH_LONG).show();
            finish();
        }
    }

    /** Runs on analysisExecutor for every frame. */
    private void analyze(ImageProxy image, boolean mirrored) {
        long start = SystemClock.elapsedRealtime();
        Bitmap frame;
        try {
            frame = upright(image.toBitmap(), image.getImageInfo().getRotationDegrees());
        } finally {
            image.close();
        }
        try {
            FaceDemoApp app = FaceDemoApp.from(this);
            QsvFace qsv = app.face();
            FaceStore store = app.store();
            List<Face> faces = qsv.detect(frame);
            int width = frame.getWidth();
            int height = frame.getHeight();

            if (faces.size() != 1) {
                resetTracking();
                List<FaceBoxView.Box> plain = new ArrayList<>();
                for (Face face : faces) {
                    plain.add(new FaceBoxView.Box(face.bounds(), color(R.color.brand_accent), null));
                }
                int hintText = faces.isEmpty() ? R.string.live_hint_no_face : R.string.live_hint_many;
                post(start, () -> {
                    boxes.showBoxes(plain, width, height, mirrored);
                    panel.setVisibility(View.GONE);
                    hint.setVisibility(View.VISIBLE);
                    hint.setText(hintText);
                });
                return;
            }

            Face face = faces.get(0);
            LivenessResult liveness = qsv.checkLiveness(frame, face);
            smoothedLiveness = smoothedLiveness < 0 ? liveness.score
                    : (1 - LIVENESS_SMOOTHING) * smoothedLiveness + LIVENESS_SMOOTHING * liveness.score;
            boolean live = smoothedLiveness >= Config.LIVENESS_THRESHOLD;

            FaceTemplate template = qsv.extractTemplate(frame, face);
            AttributeInfo attributes = Edition.analyzeAttributes(qsv, frame, face);
            List<Match> top = store.search(template, 1);
            Match best = top.isEmpty() ? null : top.get(0);
            vote(best != null && best.score >= Config.MATCH_THRESHOLD ? best.id : UNKNOWN);
            String decided = decidedIdentity();

            Result result = new Result();
            result.attributes = attributes;
            result.enrolled = store.size();
            result.livenessScore = smoothedLiveness;
            result.live = live;
            result.bestScore = best == null ? 0 : best.score;
            if (decided != null && !decided.equals(UNKNOWN)) {
                Person person = store.get(decided);
                if (person != null) {
                    result.person = person;
                    result.thumbnail = thumbnail(person);
                    // Score shown is the latest frame's score for the decided person.
                    result.bestScore = best != null && best.id.equals(decided) ? best.score : result.bestScore;
                }
            }
            result.decided = decided != null;

            String label;
            int boxColor;
            if (!live) {
                label = getString(R.string.live_label_spoof);
                boxColor = color(R.color.spoof);
            } else if (result.person != null) {
                label = result.person.name;
                boxColor = color(R.color.live);
            } else if (result.decided) {
                label = getString(R.string.identify_unknown);
                boxColor = color(R.color.unknown);
            } else {
                label = getString(R.string.live_label_checking);
                boxColor = color(R.color.brand_bright);
            }
            List<FaceBoxView.Box> labelled = new ArrayList<>(1);
            labelled.add(new FaceBoxView.Box(face.bounds(), boxColor, label));
            post(start, () -> {
                boxes.showBoxes(labelled, width, height, mirrored);
                hint.setVisibility(View.GONE);
                showPanel(result, mirrored);
            });
        } catch (Exception error) {
            Log.w(TAG, "Frame analysis failed.", error);
        } finally {
            frame.recycle();
        }
    }

    /** What the bottom panel shows for one frame. */
    private static final class Result {
        int enrolled;
        boolean decided;
        boolean live;
        float livenessScore;
        float bestScore;
        Person person;
        Bitmap thumbnail;
        AttributeInfo attributes;
    }

    private void showPanel(Result result, boolean mirrored) {
        panel.setVisibility(View.VISIBLE);
        panelLiveness.setText(getString(result.live ? R.string.liveness_live : R.string.liveness_spoof,
                result.livenessScore));
        panelLiveness.setTextColor(color(result.live ? R.color.camera_live : R.color.camera_spoof));
        Ui.showAttributes(panelAttributes, result.attributes, mirrored);
        if (!result.live) {
            panelTitle.setText(R.string.identify_spoof);
            panelTitle.setTextColor(color(R.color.camera_spoof));
            panelDetail.setText(R.string.identify_spoof_detail);
            panelPhoto.setImageResource(R.drawable.ic_error);
        } else if (result.enrolled == 0) {
            panelTitle.setText(R.string.identify_empty);
            panelTitle.setTextColor(color(R.color.camera_on_panel));
            panelDetail.setText(R.string.identify_empty_detail);
            panelPhoto.setImageResource(R.drawable.ic_person_placeholder);
        } else if (result.person != null) {
            panelTitle.setText(result.person.name);
            panelTitle.setTextColor(color(R.color.camera_live));
            panelDetail.setText(getString(R.string.identify_match, result.bestScore, Config.MATCH_THRESHOLD));
            if (result.thumbnail != null) {
                panelPhoto.setImageBitmap(result.thumbnail);
            } else {
                panelPhoto.setImageResource(R.drawable.ic_person_placeholder);
            }
        } else if (result.decided) {
            panelTitle.setText(R.string.identify_unknown);
            panelTitle.setTextColor(color(R.color.camera_on_panel));
            panelDetail.setText(getString(R.string.live_unknown_detail, result.bestScore, Config.MATCH_THRESHOLD));
            panelPhoto.setImageResource(R.drawable.ic_person_placeholder);
        } else {
            panelTitle.setText(R.string.live_label_checking);
            panelTitle.setTextColor(color(R.color.camera_on_panel));
            panelDetail.setText(R.string.live_checking_detail);
            panelPhoto.setImageResource(R.drawable.ic_person_placeholder);
        }
    }

    /** Posts a UI update and refreshes the frame-rate readout. */
    private void post(long frameStart, Runnable update) {
        long now = SystemClock.elapsedRealtime();
        long frameMillis = now - frameStart;
        if (lastFrameAt > 0) {
            float instant = 1000f / Math.max(1, now - lastFrameAt);
            fps = fps == 0 ? instant : 0.8f * fps + 0.2f * instant;
        }
        lastFrameAt = now;
        String statsText = String.format(Locale.US, "%.1f fps · %d ms", fps, frameMillis);
        runOnUiThread(() -> {
            if (isFinishing()) return;
            update.run();
            stats.setText(statsText);
        });
    }

    private void vote(String id) {
        votes.addLast(id);
        while (votes.size() > VOTE_WINDOW) votes.removeFirst();
    }

    /** The identity with at least VOTES_NEEDED of the recent votes, or null while undecided. */
    private String decidedIdentity() {
        Map<String, Integer> counts = new HashMap<>();
        for (String id : votes) {
            int count = counts.containsKey(id) ? counts.get(id) + 1 : 1;
            if (count >= VOTES_NEEDED) return id;
            counts.put(id, count);
        }
        return null;
    }

    /** Called when the tracked face is lost, so a new person starts fresh. */
    private void resetTracking() {
        votes.clear();
        smoothedLiveness = -1;
    }

    private Bitmap thumbnail(Person person) {
        Bitmap cached = thumbnails.get(person.id);
        if (cached == null) {
            cached = BitmapFactory.decodeFile(person.thumbnail.getPath());
            if (cached != null) thumbnails.put(person.id, cached);
        }
        return cached;
    }

    private int color(int id) {
        return ContextCompat.getColor(this, id);
    }

    /** Rotates a camera bitmap upright; the result is unmirrored, as the SDK expects. */
    private static Bitmap upright(Bitmap raw, int rotation) {
        if (rotation == 0) return raw;
        Matrix transform = new Matrix();
        transform.postRotate(rotation);
        Bitmap upright = Bitmap.createBitmap(raw, 0, 0, raw.getWidth(), raw.getHeight(), transform, true);
        if (upright != raw) raw.recycle();
        return upright;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        analysisExecutor.shutdown();
    }
}
