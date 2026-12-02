package ai.qazsmartvision.facedemo;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.util.Size;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.core.resolutionselector.AspectRatioStrategy;
import androidx.camera.core.resolutionselector.ResolutionSelector;
import androidx.camera.core.resolutionselector.ResolutionStrategy;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.common.util.concurrent.ListenableFuture;
import ai.qazsmartvision.facesdk.Face;
import ai.qazsmartvision.facesdk.QsvFace;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * In-app camera. Shows live face boxes and enables the shutter only when exactly one face is
 * in view. Returns the photo as a file Uri.
 */
public final class CaptureActivity extends AppCompatActivity {
    private static final String TAG = "Capture";
    private static final String USE_FRONT = "useFront";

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
    private TextView hint;
    private FloatingActionButton shutter;
    private ProcessCameraProvider cameraProvider;
    private ImageCapture imageCapture;
    private boolean useFront = true;
    private boolean capturing;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_capture);
        if (savedInstanceState != null) useFront = savedInstanceState.getBoolean(USE_FRONT, true);
        previewView = findViewById(R.id.preview);
        boxes = findViewById(R.id.boxes);
        hint = findViewById(R.id.hint);
        shutter = findViewById(R.id.shutter);
        shutter.setOnClickListener(view -> takePhoto());
        findViewById(R.id.close).setOnClickListener(view -> finish());
        findViewById(R.id.switch_camera).setOnClickListener(view -> {
            useFront = !useFront;
            bindCamera();
        });
        setShutterEnabled(false);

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

        // All use cases share 4:3 so boxes from analysis frames line up with the preview.
        ResolutionSelector fourThree = new ResolutionSelector.Builder()
                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                .build();
        ResolutionSelector analysisSize = new ResolutionSelector.Builder()
                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                .setResolutionStrategy(new ResolutionStrategy(new Size(640, 480),
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
                .build();
        Preview preview = new Preview.Builder().setResolutionSelector(fourThree).build();
        preview.setSurfaceProvider(previewView.getSurfaceProvider());
        imageCapture = new ImageCapture.Builder()
                .setResolutionSelector(fourThree)
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .build();
        ImageAnalysis analysis = new ImageAnalysis.Builder()
                .setResolutionSelector(analysisSize)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                .build();
        boolean mirrored = useFront;
        analysis.setAnalyzer(analysisExecutor, image -> analyze(image, mirrored));

        cameraProvider.unbindAll();
        try {
            cameraProvider.bindToLifecycle(this, selector, preview, imageCapture, analysis);
        } catch (IllegalArgumentException | IllegalStateException error) {
            Toast.makeText(this, R.string.camera_unavailable, Toast.LENGTH_LONG).show();
            finish();
        }
    }

    /** Runs on analysisExecutor: live face boxes and shutter state. */
    private void analyze(ImageProxy image, boolean mirrored) {
        Bitmap frame;
        try {
            frame = upright(image.toBitmap(), image.getImageInfo().getRotationDegrees());
        } finally {
            image.close();
        }
        try {
            QsvFace qsv = FaceDemoApp.from(this).face();
            List<Face> faces = qsv.detect(frame);
            List<RectF> rects = new ArrayList<>(faces.size());
            for (Face face : faces) rects.add(face.bounds());
            int width = frame.getWidth();
            int height = frame.getHeight();
            runOnUiThread(() -> {
                if (isFinishing()) return;
                boxes.show(rects, width, height, mirrored);
                int count = rects.size();
                hint.setText(count == 0 ? R.string.capture_hint_no_face
                        : count == 1 ? R.string.capture_hint_ready : R.string.capture_hint_many);
                setShutterEnabled(count == 1 && !capturing);
            });
        } catch (Exception error) {
            Log.w(TAG, "Face detection failed.", error);
        } finally {
            frame.recycle();
        }
    }

    private void takePhoto() {
        if (imageCapture == null || capturing) return;
        capturing = true;
        setShutterEnabled(false);
        hint.setText(R.string.capture_hint_saving);
        imageCapture.takePicture(analysisExecutor, new ImageCapture.OnImageCapturedCallback() {
            @Override
            public void onCaptureSuccess(@NonNull ImageProxy image) {
                File file;
                try {
                    Bitmap photo = Images.limit(
                            upright(image.toBitmap(), image.getImageInfo().getRotationDegrees()),
                            Config.MAX_IMAGE_EDGE);
                    file = save(photo);
                    photo.recycle();
                } catch (IOException | RuntimeException error) {
                    Log.w(TAG, "Could not save the photo.", error);
                    runOnUiThread(() -> failed());
                    return;
                } finally {
                    image.close();
                }
                runOnUiThread(() -> {
                    setResult(RESULT_OK, new Intent().setData(Uri.fromFile(file)));
                    finish();
                });
            }

            @Override
            public void onError(@NonNull ImageCaptureException error) {
                Log.w(TAG, "Capture failed.", error);
                runOnUiThread(() -> failed());
            }
        });
    }

    private void failed() {
        capturing = false;
        Toast.makeText(this, R.string.capture_failed, Toast.LENGTH_LONG).show();
    }

    private File save(Bitmap photo) throws IOException {
        File dir = new File(getCacheDir(), "captures");
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("No capture directory.");
        // Keep only the latest capture.
        File[] old = dir.listFiles();
        if (old != null) for (File stale : old) //noinspection ResultOfMethodCallIgnored
            stale.delete();
        File file = new File(dir, "capture-" + System.currentTimeMillis() + ".jpg");
        try (FileOutputStream out = new FileOutputStream(file)) {
            photo.compress(Bitmap.CompressFormat.JPEG, 92, out);
        }
        return file;
    }

    private void setShutterEnabled(boolean enabled) {
        shutter.setEnabled(enabled);
        shutter.setAlpha(enabled ? 1f : 0.4f);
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
