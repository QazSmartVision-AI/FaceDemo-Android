package ai.qazsmartvision.facedemo;

import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputLayout;
import java.util.ArrayList;
import java.util.List;

/** Analyzes a photo and enrolls its face under a name. */
public final class EnrollActivity extends AppCompatActivity {
    private View progress;
    private View content;
    private View errorView;
    private TextView errorText;
    private ImageView face;
    private TextView liveness;
    private TextView matchHint;
    private TextInputLayout nameLayout;
    private MaterialAutoCompleteTextView name;
    private MaterialButton save;

    private FaceAnalysis analysis;
    private boolean saving;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_enroll);
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(view -> finish());
        progress = findViewById(R.id.progress);
        content = findViewById(R.id.content);
        errorView = findViewById(R.id.error);
        errorText = findViewById(R.id.error_text);
        face = findViewById(R.id.face);
        liveness = findViewById(R.id.liveness);
        matchHint = findViewById(R.id.match_hint);
        nameLayout = findViewById(R.id.name_layout);
        name = findViewById(R.id.name);
        save = findViewById(R.id.save);
        findViewById(R.id.error_button).setOnClickListener(view -> finish());
        save.setOnClickListener(view -> enroll());
        name.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                nameLayout.setError(null);
                updateSave();
            }
        });
        analyze(getIntent().getData());
    }

    private void analyze(Uri uri) {
        showOnly(progress);
        FaceDemoApp app = FaceDemoApp.from(this);
        app.worker().execute(() -> {
            try {
                Bitmap image = Images.decode(this, uri, Config.MAX_IMAGE_EDGE);
                FaceAnalysis result;
                try {
                    result = FaceAnalysis.run(app.face(), image);
                } finally {
                    image.recycle();
                }
                FaceStore store = app.store();
                Match best = null;
                if (result.status == FaceAnalysis.Status.OK) {
                    List<Match> top = store.search(result.template, 1);
                    if (!top.isEmpty() && top.get(0).score >= Config.MATCH_THRESHOLD) best = top.get(0);
                }
                Person similar = best == null ? null : store.get(best.id);
                float similarScore = best == null ? 0 : best.score;
                List<String> names = new ArrayList<>();
                for (Person person : store.people()) names.add(person.name);
                runOnUiThread(() -> show(result, similar, similarScore, names));
            } catch (Exception error) {
                runOnUiThread(() -> showError(getString(R.string.error_processing, error.getMessage())));
            }
        });
    }

    private void show(FaceAnalysis result, Person similar, float similarScore, List<String> names) {
        if (isFinishing()) return;
        if (result.status == FaceAnalysis.Status.NO_FACE) {
            showError(getString(R.string.error_no_face));
            return;
        }
        if (result.status == FaceAnalysis.Status.MULTIPLE_FACES) {
            showError(getResources().getQuantityString(R.plurals.error_many_faces,
                    result.faceCount, result.faceCount));
            return;
        }
        analysis = result;
        showOnly(content);
        face.setImageBitmap(result.faceCrop);
        Ui.showLiveness(liveness, result.liveness);
        Ui.showAttributes(findViewById(R.id.attributes), result.attributes);
        name.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, names));
        if (similar != null) {
            // Probably someone already enrolled: suggest adding this photo to them.
            matchHint.setVisibility(View.VISIBLE);
            matchHint.setText(getString(R.string.enroll_similar, similar.name, similarScore));
            name.setText(similar.name, false);
        } else {
            matchHint.setVisibility(View.GONE);
            name.setText(Names.random(names), false);
        }
        updateSave();
    }

    private void enroll() {
        if (analysis == null || saving) return;
        String value = name.getText() == null ? "" : name.getText().toString().trim();
        if (value.isEmpty()) {
            nameLayout.setError(getString(R.string.enroll_name_required));
            return;
        }
        saving = true;
        updateSave();
        FaceDemoApp app = FaceDemoApp.from(this);
        FaceAnalysis current = analysis;
        app.worker().execute(() -> {
            try {
                FaceStore store = app.store();
                boolean existing = store.findByName(value) != null;
                Person person = store.enroll(value, current.template, current.faceCrop);
                runOnUiThread(() -> {
                    Toast.makeText(this, existing
                            ? getString(R.string.enroll_added_photo, person.name, person.photoCount)
                            : getString(R.string.enroll_done, person.name), Toast.LENGTH_LONG).show();
                    finish();
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    saving = false;
                    updateSave();
                    Toast.makeText(this, getString(R.string.error_processing, error.getMessage()),
                            Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void updateSave() {
        boolean hasName = name.getText() != null && name.getText().toString().trim().length() > 0;
        save.setEnabled(analysis != null && hasName && !saving);
    }

    private void showError(String message) {
        errorText.setText(message);
        showOnly(errorView);
    }

    private void showOnly(View visible) {
        progress.setVisibility(visible == progress ? View.VISIBLE : View.GONE);
        content.setVisibility(visible == content ? View.VISIBLE : View.GONE);
        errorView.setVisibility(visible == errorView ? View.VISIBLE : View.GONE);
    }
}
