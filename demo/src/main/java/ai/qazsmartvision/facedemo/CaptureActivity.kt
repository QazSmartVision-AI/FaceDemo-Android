package ai.qazsmartvision.facedemo

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.util.Size
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.google.android.material.floatingactionbutton.FloatingActionButton
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.Executors

/**
 * In-app camera. Shows live face boxes and enables the shutter only when exactly one face is
 * in view. Returns the photo as a file Uri.
 */
class CaptureActivity : AppCompatActivity() {
    private val analysisExecutor = Executors.newSingleThreadExecutor()
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            startCamera()
        } else {
            Toast.makeText(this, R.string.camera_permission_denied, Toast.LENGTH_LONG).show()
            finish()
        }
    }

    private lateinit var previewView: PreviewView
    private lateinit var boxes: FaceBoxView
    private lateinit var hint: TextView
    private lateinit var shutter: FloatingActionButton
    private var cameraProvider: ProcessCameraProvider? = null
    private var imageCapture: ImageCapture? = null
    private var useFront = true
    private var capturing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_capture)
        if (savedInstanceState != null) useFront = savedInstanceState.getBoolean(USE_FRONT, true)
        previewView = findViewById(R.id.preview)
        boxes = findViewById(R.id.boxes)
        hint = findViewById(R.id.hint)
        shutter = findViewById(R.id.shutter)
        shutter.setOnClickListener { takePhoto() }
        findViewById<View>(R.id.close).setOnClickListener { finish() }
        findViewById<View>(R.id.switch_camera).setOnClickListener {
            useFront = !useFront
            bindCamera()
        }
        setShutterEnabled(false)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED) {
            startCamera()
        } else {
            permission.launch(Manifest.permission.CAMERA)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(USE_FRONT, useFront)
    }

    private fun startCamera() {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            try {
                cameraProvider = future.get()
                bindCamera()
            } catch (error: Exception) {
                Toast.makeText(this, R.string.camera_unavailable, Toast.LENGTH_LONG).show()
                finish()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun bindCamera() {
        val provider = cameraProvider ?: return
        if (isFinishing) return
        var selector = if (useFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        try {
            if (!provider.hasCamera(selector)) {
                useFront = !useFront
                selector = if (useFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
            }
        } catch (error: Exception) {
            Log.w(TAG, "Camera information unavailable.", error)
        }

        // All use cases share 4:3 so boxes from analysis frames line up with the preview.
        val fourThree = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
            .build()
        val analysisSize = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
            .setResolutionStrategy(ResolutionStrategy(Size(640, 480),
                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
            .build()
        val preview = Preview.Builder().setResolutionSelector(fourThree).build()
        preview.setSurfaceProvider(previewView.surfaceProvider)
        val capture = ImageCapture.Builder()
            .setResolutionSelector(fourThree)
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
        imageCapture = capture
        val analysis = ImageAnalysis.Builder()
            .setResolutionSelector(analysisSize)
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .build()
        val mirrored = useFront
        analysis.setAnalyzer(analysisExecutor) { image -> analyze(image, mirrored) }

        provider.unbindAll()
        try {
            provider.bindToLifecycle(this, selector, preview, capture, analysis)
        } catch (error: IllegalArgumentException) {
            cameraFailed()
        } catch (error: IllegalStateException) {
            cameraFailed()
        }
    }

    private fun cameraFailed() {
        Toast.makeText(this, R.string.camera_unavailable, Toast.LENGTH_LONG).show()
        finish()
    }

    /** Runs on analysisExecutor: live face boxes and shutter state. */
    private fun analyze(image: ImageProxy, mirrored: Boolean) {
        val frame = image.use { Images.upright(it.toBitmap(), it.imageInfo.rotationDegrees) }
        try {
            val faces = FaceDemoApp.from(this).face().detect(frame)
            val rects = faces.map { it.bounds() }
            val width = frame.width
            val height = frame.height
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                boxes.show(rects, width, height, mirrored)
                hint.setText(when (rects.size) {
                    0 -> R.string.capture_hint_no_face
                    1 -> R.string.capture_hint_ready
                    else -> R.string.capture_hint_many
                })
                setShutterEnabled(rects.size == 1 && !capturing)
            }
        } catch (error: Exception) {
            Log.w(TAG, "Face detection failed.", error)
        } finally {
            frame.recycle()
        }
    }

    private fun takePhoto() {
        val capture = imageCapture ?: return
        if (capturing) return
        capturing = true
        val front = useFront
        setShutterEnabled(false)
        hint.setText(R.string.capture_hint_saving)
        capture.takePicture(analysisExecutor, object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                val file = try {
                    val photo = Images.limit(
                        Images.upright(image.toBitmap(), image.imageInfo.rotationDegrees), Config.MAX_IMAGE_EDGE)
                    save(photo).also { photo.recycle() }
                } catch (error: Exception) {
                    if (error !is IOException && error !is RuntimeException) throw error
                    Log.w(TAG, "Could not save the photo.", error)
                    runOnUiThread { failed() }
                    return
                } finally {
                    image.close()
                }
                runOnUiThread {
                    setResult(RESULT_OK, Intent().setData(Uri.fromFile(file)).putExtra(EXTRA_MIRRORED, front))
                    finish()
                }
            }

            override fun onError(exception: ImageCaptureException) {
                Log.w(TAG, "Capture failed.", exception)
                runOnUiThread { failed() }
            }
        })
    }

    private fun failed() {
        capturing = false
        Toast.makeText(this, R.string.capture_failed, Toast.LENGTH_LONG).show()
    }

    @Throws(IOException::class)
    private fun save(photo: Bitmap): File {
        val dir = File(cacheDir, "captures")
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException("No capture directory.")
        // Keep only the latest capture.
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "capture-${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { photo.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        return file
    }

    private fun setShutterEnabled(enabled: Boolean) {
        shutter.isEnabled = enabled
        shutter.alpha = if (enabled) 1f else 0.4f
    }

    override fun onDestroy() {
        super.onDestroy()
        analysisExecutor.shutdown()
    }

    internal companion object {
        /**
         * Result extra: true for a front camera photo. The photo itself is unmirrored, as the SDK
         * expects; screens show its face crop mirrored, like the preview.
         */
        const val EXTRA_MIRRORED = "mirrored"
        private const val TAG = "Capture"
        private const val USE_FRONT = "useFront"
    }
}
