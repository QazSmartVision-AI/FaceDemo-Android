package ai.qazsmartvision.facedemo;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import com.google.android.material.appbar.MaterialToolbar;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Analyzes a photo and identifies its face against the enrolled people (1:N). */
public final class IdentifyActivity extends AppCompatActivity {
    private View progress;
    private View content;
    private View errorView;
    private TextView errorText;

    /** A search result with the person's details resolved on the worker. */
    private static final class Candidate {
        final Person person;
        final float score;

        Candidate(Person person, float score) {
            this.person = person;
            this.score = score;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_identify);
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(view -> finish());
        progress = findViewById(R.id.progress);
        content = findViewById(R.id.content);
        errorView = findViewById(R.id.error);
        errorText = findViewById(R.id.error_text);
        findViewById(R.id.error_button).setOnClickListener(view -> finish());
        findViewById(R.id.done).setOnClickListener(view -> finish());
        identify(getIntent().getData());
    }

    private void identify(Uri uri) {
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
                List<Candidate> candidates = new ArrayList<>();
                long searchStart = System.nanoTime();
                if (result.status == FaceAnalysis.Status.OK) {
                    for (Match match : store.search(result.template, Config.TOP_MATCHES)) {
                        Person person = store.get(match.id);
                        if (person != null) candidates.add(new Candidate(person, match.score));
                    }
                }
                float searchMillis = (System.nanoTime() - searchStart) / 1e6f;
                int enrolled = store.size();
                Bitmap matchThumb = candidates.isEmpty() ? null
                        : BitmapFactory.decodeFile(candidates.get(0).person.thumbnail.getPath());
                runOnUiThread(() -> show(result, candidates, matchThumb, enrolled, searchMillis));
            } catch (Exception error) {
                runOnUiThread(() -> showError(getString(R.string.error_processing, error.getMessage())));
            }
        });
    }

    private void show(FaceAnalysis result, List<Candidate> candidates, Bitmap matchThumb,
            int enrolled, float searchMillis) {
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
        showOnly(content);
        ((ImageView) findViewById(R.id.probe)).setImageBitmap(result.faceCrop);
        Ui.showLiveness(findViewById(R.id.liveness), result.liveness);
        Ui.showAttributes(findViewById(R.id.attributes), result.attributes);

        ImageView match = findViewById(R.id.match);
        TextView title = findViewById(R.id.result_title);
        TextView subtitle = findViewById(R.id.result_subtitle);
        View candidatesCard = findViewById(R.id.candidates_card);

        Candidate best = candidates.isEmpty() ? null : candidates.get(0);
        boolean identified = best != null && best.score >= Config.MATCH_THRESHOLD;
        if (!result.isLive()) {
            // Never identify a presentation attack.
            title.setText(R.string.identify_spoof);
            title.setTextColor(ContextCompat.getColor(this, R.color.spoof));
            subtitle.setText(R.string.identify_spoof_detail);
            match.setImageResource(R.drawable.ic_error);
            candidatesCard.setVisibility(View.GONE);
            return;
        }
        if (enrolled == 0) {
            title.setText(R.string.identify_empty);
            subtitle.setText(R.string.identify_empty_detail);
            match.setImageResource(R.drawable.ic_person_placeholder);
            candidatesCard.setVisibility(View.GONE);
            return;
        }
        if (identified) {
            title.setText(best.person.name);
            title.setTextColor(ContextCompat.getColor(this, R.color.live));
            subtitle.setText(getString(R.string.identify_match, best.score, Config.MATCH_THRESHOLD));
            if (matchThumb != null) match.setImageBitmap(matchThumb);
        } else {
            title.setText(R.string.identify_unknown);
            subtitle.setText(getString(R.string.identify_unknown_detail, Config.MATCH_THRESHOLD));
            match.setImageResource(R.drawable.ic_person_placeholder);
        }

        candidatesCard.setVisibility(View.VISIBLE);
        ((TextView) findViewById(R.id.candidates_title)).setText(getString(
                R.string.identify_candidates,
                getResources().getQuantityString(R.plurals.people_count, enrolled, enrolled),
                searchMillis));
        LinearLayout list = findViewById(R.id.candidates);
        list.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        for (Candidate candidate : candidates) {
            View row = inflater.inflate(R.layout.item_candidate, list, false);
            ((TextView) row.findViewById(R.id.candidate_name)).setText(candidate.person.name);
            ((TextView) row.findViewById(R.id.candidate_score)).setText(
                    String.format(Locale.US, "%.2f", candidate.score));
            com.google.android.material.progressindicator.LinearProgressIndicator bar =
                    row.findViewById(R.id.candidate_bar);
            bar.setProgress(Math.round(candidate.score * 100));
            bar.setIndicatorColor(ContextCompat.getColor(this,
                    candidate.score >= Config.MATCH_THRESHOLD ? R.color.live : R.color.neutral_bar));
            list.addView(row);
        }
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
