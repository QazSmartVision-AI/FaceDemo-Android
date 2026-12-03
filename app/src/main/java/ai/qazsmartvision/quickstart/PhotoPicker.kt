package ai.qazsmartvision.quickstart

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import java.io.File

/**
 * Gets a photo from the gallery or the camera app. Not part of the SDK. Create it in the
 * activity's onCreate. The callback gets the request number passed to fromGallery/fromCamera.
 */
internal class PhotoPicker(
    private val activity: ComponentActivity,
    onPhoto: (request: Int, photo: Uri) -> Unit,
) {
    private var pending = -1

    private val gallery: ActivityResultLauncher<String> =
        activity.registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null && pending >= 0) onPhoto(pending, uri)
        }

    private val camera: ActivityResultLauncher<Uri> =
        activity.registerForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
            if (saved == true && pending >= 0) onPhoto(pending, cameraFile(pending))
        }

    fun fromGallery(request: Int) {
        pending = request
        gallery.launch("image/*")
    }

    fun fromCamera(request: Int) {
        pending = request
        camera.launch(cameraFile(request))
    }

    fun save(state: Bundle) {
        state.putInt(PENDING, pending)
    }

    fun restore(state: Bundle?) {
        if (state != null) pending = state.getInt(PENDING, -1)
    }

    /** Where the camera app saves the photo, shared through the app's FileProvider. */
    private fun cameraFile(request: Int): Uri {
        val dir = File(activity.cacheDir, "captures")
        dir.mkdirs()
        val file = File(dir, "photo$request.jpg")
        return FileProvider.getUriForFile(activity, activity.packageName + ".captures", file)
    }

    private companion object {
        const val PENDING = "photoPicker.pending"
    }
}
