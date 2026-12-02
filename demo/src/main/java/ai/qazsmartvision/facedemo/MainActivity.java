package ai.qazsmartvision.facedemo;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.content.res.ColorStateList;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import ai.qazsmartvision.facesdk.FaceException;
import androidx.core.content.ContextCompat;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** Home: Enroll, Identify and the list of enrolled faces. */
public final class MainActivity extends AppCompatActivity {
    private static final String PENDING_ACTION = "pendingAction";

    /** What the chosen photo is for. */
    private enum Action { ENROLL, IDENTIFY }

    private Action pending;
    private TextView enrolledCount;

    private final ActivityResultLauncher<String> pickImage = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) open(uri);
            });

    private final ActivityResultLauncher<Intent> capture = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null
                        && result.getData().getData() != null) {
                    open(result.getData().getData());
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        if (savedInstanceState != null && savedInstanceState.getString(PENDING_ACTION) != null) {
            pending = Action.valueOf(savedInstanceState.getString(PENDING_ACTION));
        }
        enrolledCount = findViewById(R.id.enrolled_count);
        findViewById(R.id.card_enroll).setOnClickListener(view -> chooseSource(Action.ENROLL));
        findViewById(R.id.card_identify).setOnClickListener(view -> chooseSource(Action.IDENTIFY));
        findViewById(R.id.card_enrolled).setOnClickListener(
                view -> startActivity(new Intent(this, EnrolledActivity.class)));
        findViewById(R.id.card_license).setOnClickListener(view -> showLicenseDetails());

        // Load the models early so the first photo is processed without delay.
        FaceDemoApp app = FaceDemoApp.from(this);
        app.worker().execute(() -> {
            try {
                app.face();
            } catch (Exception ignored) {
                // Reported when a photo is processed.
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        FaceDemoApp app = FaceDemoApp.from(this);
        app.worker().execute(() -> {
            // The SDK (and its license) is created once; FaceException means the license failed.
            try {
                app.face();
                runOnUiThread(() -> showLicense(null));
            } catch (FaceException error) {
                runOnUiThread(() -> showLicense(error));
            }
        });
        app.worker().execute(() -> {
            int count = app.store().size();
            runOnUiThread(() -> enrolledCount.setText(
                    getResources().getQuantityString(R.plurals.people_count, count, count)));
        });
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (pending != null) state.putString(PENDING_ACTION, pending.name());
    }

    private FaceException licenseError;

    /** error is null when QsvFace.create succeeded (the license is activated). */
    private void showLicense(FaceException error) {
        if (isFinishing()) return;
        licenseError = error;
        boolean active = error == null;
        TextView subtitle = findViewById(R.id.license_subtitle);
        ImageView icon = findViewById(R.id.license_icon);
        int color = ContextCompat.getColor(this, active ? R.color.live : R.color.spoof);
        subtitle.setText(active ? getString(R.string.license_active)
                : getString(R.string.license_problem, error.getMessage()));
        subtitle.setTextColor(color);
        icon.setImageResource(active ? R.drawable.ic_shield : R.drawable.ic_error);
        icon.setImageTintList(ColorStateList.valueOf(color));
        icon.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this,
                active ? R.color.live_container : R.color.spoof_container)));
    }

    private void showLicenseDetails() {
        StringBuilder text = new StringBuilder();
        if (licenseError == null) {
            text.append("Status: Activated\n");
        } else {
            text.append("Status: Not activated (").append(licenseError.code).append(")\n");
            text.append(licenseError.getMessage()).append('\n');
        }
        text.append("This app: ").append(getPackageName());
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.license_details_title)
                .setMessage(text.toString())
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    private void chooseSource(Action action) {
        pending = action;
        boolean identify = action == Action.IDENTIFY;
        new MaterialAlertDialogBuilder(this)
                .setTitle(identify ? R.string.identify_title : R.string.enroll_title)
                .setItems(new CharSequence[] {
                        getString(identify ? R.string.source_live_camera : R.string.source_camera),
                        getString(R.string.source_gallery)}, (dialog, which) -> {
                    if (which != 0) {
                        pickImage.launch("image/*");
                    } else if (identify) {
                        startActivity(new Intent(this, LiveIdentifyActivity.class));
                    } else {
                        capture.launch(new Intent(this, CaptureActivity.class));
                    }
                })
                .show();
    }

    private void open(Uri uri) {
        if (pending == null) return;
        Class<?> target = pending == Action.ENROLL ? EnrollActivity.class : IdentifyActivity.class;
        Intent intent = new Intent(this, target).setData(uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(intent);
    }
}
