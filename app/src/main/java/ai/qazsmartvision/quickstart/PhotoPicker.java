package ai.qazsmartvision.quickstart;

import android.net.Uri;
import android.os.Bundle;
import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.FileProvider;
import java.io.File;

/** Gets a photo from the gallery or the camera app. Not part of the SDK. */
final class PhotoPicker {
    interface Callback {
        /** request is the number passed to fromGallery/fromCamera. */
        void onPhoto(int request, Uri photo);
    }

    private static final String PENDING = "photoPicker.pending";

    private final ComponentActivity activity;
    private final ActivityResultLauncher<String> gallery;
    private final ActivityResultLauncher<Uri> camera;
    private int pending = -1;

    /** Create in the activity's onCreate. */
    PhotoPicker(ComponentActivity activity, Callback callback) {
        this.activity = activity;
        gallery = activity.registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
            if (uri != null && pending >= 0) callback.onPhoto(pending, uri);
        });
        camera = activity.registerForActivityResult(new ActivityResultContracts.TakePicture(), saved -> {
            if (Boolean.TRUE.equals(saved) && pending >= 0) callback.onPhoto(pending, cameraFile(pending));
        });
    }

    void fromGallery(int request) {
        pending = request;
        gallery.launch("image/*");
    }

    void fromCamera(int request) {
        pending = request;
        camera.launch(cameraFile(request));
    }

    void save(Bundle state) {
        state.putInt(PENDING, pending);
    }

    void restore(Bundle state) {
        if (state != null) pending = state.getInt(PENDING, -1);
    }

    /** Where the camera app saves the photo, shared through the app's FileProvider. */
    private Uri cameraFile(int request) {
        File dir = new File(activity.getCacheDir(), "captures");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        File file = new File(dir, "photo" + request + ".jpg");
        return FileProvider.getUriForFile(activity, activity.getPackageName() + ".captures", file);
    }
}
