package ai.qazsmartvision.quickstart;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.activity.ComponentActivity;
import ai.qazsmartvision.facesdk.FaceException;
import ai.qazsmartvision.facesdk.FaceTemplate;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 1:N identification: who, among the enrolled people, is in this photo?
 *
 * <p>The SDK provides 1:1 verification; 1:N is built on it. Enrolling stores the face
 * template from {@link PhotoAnalysis}. Identifying compares the new template with every
 * enrolled one using {@link FaceTemplate#verify} and picks the highest score (see
 * {@link #identify}). In a real app, save templates with {@link FaceTemplate#toByteArray()}
 * and load them with {@link FaceTemplate#fromByteArray}; here they are kept in memory.
 */
public final class IdentifyActivity extends ComponentActivity {
    private static final int ENROLL = 0;
    private static final int IDENTIFY = 1;
    private static final int MAX_IMAGE_EDGE = 1600;
    private static final int TOP_RESULTS = 3;

    /** An enrolled person. Used on the UI thread. */
    private static final class Person {
        final String name;
        final FaceTemplate template;

        Person(String name, FaceTemplate template) {
            this.name = name;
            this.template = template;
        }
    }

    /** One 1:N result. */
    private static final class Match {
        final Person person;
        final float score;

        Match(Person person, float score) {
            this.person = person;
            this.score = score;
        }
    }

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final List<Person> enrolled = new ArrayList<>();
    private PhotoPicker picker;
    private TextView sdkStatus;
    private TextView enrollStatus;
    private LinearLayout enrolledFaces;
    private ImageView probeImage;
    private TextView identifyStatus;
    private TextView verdict;
    private TextView verdictDetail;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_identify);
        picker = new PhotoPicker(this, this::analyze);
        picker.restore(savedInstanceState);
        sdkStatus = findViewById(R.id.sdk_status);
        enrollStatus = findViewById(R.id.enroll_status);
        enrolledFaces = findViewById(R.id.enrolled_faces);
        probeImage = findViewById(R.id.probe_image);
        identifyStatus = findViewById(R.id.identify_status);
        verdict = findViewById(R.id.verdict);
        verdictDetail = findViewById(R.id.verdict_detail);
        findViewById(R.id.enroll_gallery).setOnClickListener(view -> picker.fromGallery(ENROLL));
        findViewById(R.id.enroll_camera).setOnClickListener(view -> picker.fromCamera(ENROLL));
        findViewById(R.id.identify_gallery).setOnClickListener(view -> picker.fromGallery(IDENTIFY));
        findViewById(R.id.identify_camera).setOnClickListener(view -> picker.fromCamera(IDENTIFY));
        showEnrolledCount();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        picker.save(state);
    }

    /** Runs the SDK on the photo, then enrolls it or identifies it. */
    private void analyze(int request, Uri uri) {
        TextView status = request == ENROLL ? enrollStatus : identifyStatus;
        status.setText(R.string.analyzing);
        worker.execute(() -> {
            String text;
            PhotoAnalysis analysis = null;
            Bitmap preview = null;
            Bitmap face = null;
            try {
                Bitmap photo = Images.decode(this, uri, MAX_IMAGE_EDGE);
                try {
                    analysis = PhotoAnalysis.run(Sdk.get(this), photo);
                    preview = Images.withFaceBoxes(photo, analysis.faces);
                    if (analysis.template != null) face = Images.cropFace(photo, analysis.faces.get(0), 160);
                } finally {
                    photo.recycle();
                }
                text = analysis.log;
                if (analysis.liveness != null) {
                    boolean live = analysis.liveness.score >= Sdk.LIVENESS_THRESHOLD;
                    text += "\n" + getString(live ? R.string.live : R.string.spoof,
                            analysis.liveness.score, Sdk.LIVENESS_THRESHOLD);
                }
            } catch (FaceException error) {
                text = getString(R.string.sdk_error, error.code.name(), error.getMessage());
            } catch (IOException | SecurityException error) {
                text = getString(R.string.image_error);
            }
            String finalText = text;
            FaceTemplate template = analysis == null ? null : analysis.template;
            Bitmap finalPreview = preview;
            Bitmap finalFace = face;
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                sdkStatus.setText(R.string.sdk_loaded);
                status.setText(finalText);
                if (request == ENROLL) {
                    if (template != null) enroll(template, finalFace);
                } else {
                    if (finalPreview != null) probeImage.setImageBitmap(finalPreview);
                    showIdentification(template);
                }
            });
        });
    }

    /** Enrolling = keeping the template (and a name) for later searches. */
    private void enroll(FaceTemplate template, Bitmap face) {
        Person person = new Person(getString(R.string.person_name, enrolled.size() + 1), template);
        enrolled.add(person);
        addEnrolledFace(person, face);
        enrollStatus.append("\n" + getString(R.string.enrolled_as, person.name));
        showEnrolledCount();
    }

    /**
     * 1:N identification: FaceTemplate.verify(probe, each enrolled template), highest score
     * first. This is the whole search.
     */
    private List<Match> identify(FaceTemplate probe) {
        List<Match> matches = new ArrayList<>(enrolled.size());
        for (Person person : enrolled) {
            matches.add(new Match(person, FaceTemplate.verify(probe, person.template)));
        }
        Collections.sort(matches, (a, b) -> Float.compare(b.score, a.score));
        return matches;
    }

    private void showIdentification(FaceTemplate probe) {
        if (probe == null) {
            verdict.setText(R.string.identify_no_face);
            verdict.setTextColor(Color.GRAY);
            verdictDetail.setText("");
            return;
        }
        if (enrolled.isEmpty()) {
            verdict.setText(R.string.identify_empty);
            verdict.setTextColor(Color.GRAY);
            verdictDetail.setText(R.string.identify_empty_detail);
            return;
        }

        List<Match> matches = identify(probe);

        Match best = matches.get(0);
        boolean known = best.score >= Sdk.MATCH_THRESHOLD;
        verdict.setText(known ? best.person.name : getString(R.string.identify_unknown));
        verdict.setTextColor(known ? Color.rgb(27, 127, 59) : Color.rgb(186, 26, 26));

        StringBuilder detail = new StringBuilder();
        for (int i = 0; i < Math.min(TOP_RESULTS, matches.size()); i++) {
            Match match = matches.get(i);
            detail.append(String.format(Locale.US, "verify(probe, %s) → %.2f%n",
                    match.person.name, match.score));
        }
        if (matches.size() > TOP_RESULTS) {
            detail.append(getString(R.string.identify_more, matches.size() - TOP_RESULTS)).append('\n');
        }
        detail.append(getString(R.string.identify_rule, best.score, known ? "≥" : "<",
                Sdk.MATCH_THRESHOLD, matches.size()));
        verdictDetail.setText(detail);
    }

    private void addEnrolledFace(Person person, Bitmap face) {
        float density = getResources().getDisplayMetrics().density;
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER_HORIZONTAL);
        item.setPadding(0, 0, Math.round(10 * density), 0);
        ImageView image = new ImageView(this);
        image.setImageBitmap(face);
        int size = Math.round(64 * density);
        item.addView(image, new LinearLayout.LayoutParams(size, size));
        TextView name = new TextView(this);
        name.setText(person.name);
        name.setTextSize(12);
        name.setTextColor(Color.rgb(68, 71, 78));
        item.addView(name);
        enrolledFaces.addView(item);
    }

    private void showEnrolledCount() {
        ((TextView) findViewById(R.id.enrolled_title)).setText(
                getResources().getQuantityString(R.plurals.enrolled_count, enrolled.size(), enrolled.size()));
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        worker.shutdown();
    }
}
