package ai.qazsmartvision.quickstart;

import ai.qazsmartvision.facesdk.FaceException;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.TextView;
import androidx.activity.ComponentActivity;

/** Face SDK Quickstart home: license state, then 1:1 verification or 1:N identification. */
public final class MainActivity extends ComponentActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        findViewById(R.id.open_verify).setOnClickListener(
                view -> startActivity(new Intent(this, VerifyActivity.class)));
        findViewById(R.id.open_identify).setOnClickListener(
                view -> startActivity(new Intent(this, IdentifyActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        // QsvFace.create (inside Sdk.get) activates the license and loads the models, so it
        // runs off the main thread. It throws FaceException if the license cannot be used.
        new Thread(() -> {
            try {
                Sdk.get(this);
                runOnUiThread(this::showActivated);
            } catch (FaceException error) {
                runOnUiThread(() -> showLicenseError(error));
            }
        }).start();
    }

    private void showActivated() {
        if (isDestroyed()) return;
        TextView status = findViewById(R.id.license_status);
        status.setText(R.string.license_valid);
        status.setTextColor(Color.rgb(27, 127, 59));
        ((TextView) findViewById(R.id.license_details)).setText(
                "QsvFace.create(context, license)\n→ license activated, models loaded");
    }

    private void showLicenseError(FaceException error) {
        if (isDestroyed()) return;
        TextView status = findViewById(R.id.license_status);
        status.setText(R.string.license_not_valid);
        status.setTextColor(Color.rgb(186, 26, 26));
        ((TextView) findViewById(R.id.license_details)).setText(
                "QsvFace.create(context, license)\nthrows FaceException " + error.code + "\n" + error.getMessage());
    }
}
