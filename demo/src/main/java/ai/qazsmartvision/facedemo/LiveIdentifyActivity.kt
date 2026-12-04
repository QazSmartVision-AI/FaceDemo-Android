package ai.qazsmartvision.facedemo

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.util.Size
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.ColorRes
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.max

/**
 * Real-time 1:N identification. For every camera frame with exactly one face it checks
 * liveness, extracts a template and searches the enrolled faces. Scores are smoothed over a few
 * frames so the result does not flicker.
 *
 * Two modes: "Real-time" keeps analyzing and updating the result; "Stop on match" stops once a
 * live face is identified as an enrolled person and opens [LiveMatchActivity] with the captured
 * and enrolled faces. "Scan again" there resumes analysis; "Done" closes this screen too.
 */
class LiveIdentifyActivity : AppCompatActivity() {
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
    private lateinit var panel: View
    private lateinit var panelPhoto: ImageView
    private lateinit var panelTitle: TextView
    private lateinit var panelDetail: TextView
    private lateinit var panelLiveness: TextView
    private lateinit var panelSharpness: TextView
    private lateinit var panelAttributes: View
    private lateinit var hint: TextView
    private lateinit var stats: TextView
    private lateinit var modeRealtime: TextView
    private lateinit var modeStop: TextView
    private var cameraProvider: ProcessCameraProvider? = null
    private var useFront = true

    /** "Stop on match" mode; read by the analyzer. */
    @Volatile private var stopOnMatch = true
    /** True while a match is shown; frames are skipped. Set on analysisExecutor, cleared there too. */
    @Volatile private var holding = false
    /**
     * When the camera last opened (elapsedRealtime), or 0 once its frames are bright enough.
     * Right after opening, auto exposure starts dark; those frames are skipped (see [analyze]).
     */
    @Volatile private var warmingUpSince = 0L
    /** Bumped by [resume] on the UI thread, so a match found before it is not shown after it. */
    @Volatile private var session = 0
    private val matchScreen = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == LiveMatchActivity.RESULT_DONE) finish() else resume()
    }

    // Used only on analysisExecutor.
    private val votes = ArrayDeque<String>()
    private val thumbnails = HashMap<String, Bitmap>()
    private var smoothedLiveness = -1f
    private var lastFrameAt = 0L
    private var fps = 0f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_live_identify)
        if (savedInstanceState != null) useFront = savedInstanceState.getBoolean(USE_FRONT, true)
        previewView = findViewById(R.id.preview)
        boxes = findViewById(R.id.boxes)
        panel = findViewById(R.id.panel)
        panelPhoto = findViewById(R.id.panel_photo)
        panelTitle = findViewById(R.id.panel_title)
        panelDetail = findViewById(R.id.panel_detail)
        panelLiveness = findViewById(R.id.panel_liveness)
        panelSharpness = findViewById(R.id.panel_sharpness)
        panelAttributes = findViewById(R.id.attributes)
        hint = findViewById(R.id.hint)
        stats = findViewById(R.id.stats)
        modeRealtime = findViewById(R.id.mode_realtime)
        modeStop = findViewById(R.id.mode_stop)
        findViewById<View>(R.id.close).setOnClickListener { finish() }
        findViewById<View>(R.id.switch_camera).setOnClickListener {
            useFront = !useFront
            resume()
            bindCamera()
        }
        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        setMode(prefs.getBoolean(STOP_ON_MATCH, true))
        modeRealtime.setOnClickListener { setMode(false) }
        modeStop.setOnClickListener { setMode(true) }
        panel.visibility = View.GONE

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

    /** Switches mode, remembers it and, when leaving "Stop on match", drops a held result. */
    private fun setMode(stop: Boolean) {
        stopOnMatch = stop
        getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(STOP_ON_MATCH, stop).apply()
        for ((option, selected) in listOf(modeRealtime to !stop, modeStop to stop)) {
            option.isSelected = selected
            option.backgroundTintList = ColorStateList.valueOf(if (selected) 0xFFFFFFFF.toInt() else 0)
            option.setTextColor(if (selected) color(R.color.brand_primary) else 0xFFFFFFFF.toInt())
        }
        if (!stop) resume()
    }

    /** Clears the shown result and starts analyzing again (earlier votes and liveness are kept). */
    private fun resume() {
        session++
        boxes.clear()
        panel.visibility = View.GONE
        analysisExecutor.execute { holding = false }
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
        // Preview and analysis share 16:9 so boxes line up with the preview. Analysis at 1280x720
        // gives faces enough pixels for a meaningful sharpness score.
        val previewSize = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
            .build()
        val analysisSize = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
            .setResolutionStrategy(ResolutionStrategy(Size(1280, 720),
                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
            .build()
        val preview = Preview.Builder().setResolutionSelector(previewSize).build()
        preview.setSurfaceProvider(previewView.surfaceProvider)
        val analysis = ImageAnalysis.Builder()
            .setResolutionSelector(analysisSize)
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .build()
        val mirrored = useFront
        analysis.setAnalyzer(analysisExecutor) { image -> analyze(image, mirrored) }
        provider.unbindAll()
        try {
            val camera = provider.bindToLifecycle(this, selector, preview, analysis)
            // The camera also reopens when this screen comes back (for example after a match).
            camera.cameraInfo.cameraState.removeObservers(this)
            camera.cameraInfo.cameraState.observe(this) { state ->
                if (state.type == CameraState.Type.OPEN) warmingUpSince = SystemClock.elapsedRealtime()
            }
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

    /** Runs on analysisExecutor for every frame. */
    private fun analyze(image: ImageProxy, mirrored: Boolean) {
        if (holding) {
            image.close()
            return
        }
        val start = SystemClock.elapsedRealtime()
        val frameSession = session
        val frame = image.use { Images.upright(it.toBitmap(), it.imageInfo.rotationDegrees) }
        try {
            // Just after the camera opens, skip frames until auto exposure has brightened them
            // (at most WARM_UP_MS, so a dark room is still analyzed).
            val warmingUp = warmingUpSince
            if (warmingUp != 0L) {
                if (Images.meanBrightness(frame) < DARK_FRAME_LEVEL && start - warmingUp < WARM_UP_MS) {
                    post(start) {
                        boxes.clear()
                        panel.visibility = View.GONE
                        hint.visibility = View.VISIBLE
                        hint.setText(R.string.live_hint_warming_up)
                    }
                    return
                }
                warmingUpSince = 0L
            }
            val app = FaceDemoApp.from(this)
            val qsv = app.face()
            val store = app.store()
            val faces = qsv.detect(frame)
            val width = frame.width
            val height = frame.height

            if (faces.size != 1) {
                val plain = faces.map { FaceBoxView.Box(it.bounds(), color(R.color.brand_accent), null) }
                val hintText = if (faces.isEmpty()) R.string.live_hint_no_face else R.string.live_hint_many
                post(start) {
                    boxes.showBoxes(plain, width, height, mirrored)
                    panel.visibility = View.GONE
                    hint.visibility = View.VISIBLE
                    hint.setText(hintText)
                }
                return
            }

            val face = faces[0]
            val liveness = qsv.checkLiveness(frame, face)
            smoothedLiveness = if (smoothedLiveness < 0) liveness.score
                else (1 - LIVENESS_SMOOTHING) * smoothedLiveness + LIVENESS_SMOOTHING * liveness.score
            val live = smoothedLiveness >= Config.LIVENESS_THRESHOLD

            val template = qsv.extractTemplate(frame, face)
            val attributes = Edition.analyzeAttributes(qsv, frame, face)
            val best = store.search(template, 1).firstOrNull()
            vote(if (best != null && best.score >= Config.MATCH_THRESHOLD) best.id else UNKNOWN)
            val decided = decidedIdentity()

            var person: Person? = null
            var thumbnail: Bitmap? = null
            var bestScore = best?.score ?: 0f
            if (decided != null && decided != UNKNOWN) {
                store.get(decided)?.let {
                    person = it
                    thumbnail = thumbnail(it)
                    // Score shown is the latest frame's score for the decided person.
                    if (best != null && best.id == decided) bestScore = best.score
                }
            }
            val result = Result(
                enrolled = store.size(),
                decided = decided != null,
                live = live,
                livenessScore = smoothedLiveness,
                sharpness = face.sharpness,
                bestScore = bestScore,
                person = person,
                thumbnail = thumbnail,
                attributes = attributes,
            )

            val (label, boxColor) = when {
                !live -> getString(R.string.live_label_spoof) to color(R.color.spoof)
                result.person != null -> result.person.name to color(R.color.live)
                result.decided -> getString(R.string.identify_unknown) to color(R.color.unknown)
                else -> getString(R.string.live_label_checking) to color(R.color.brand_bright)
            }
            val labelled = listOf(FaceBoxView.Box(face.bounds(), boxColor, label))
            // In "Stop on match" mode, a live enrolled match ends analysis and opens the result.
            // This frame must match the decided person by itself, so the result shows a frame that
            // was recognized (not one carried by earlier votes, such as a dark frame).
            val frameMatches = best != null && best.id == decided && best.score >= Config.MATCH_THRESHOLD
            val match = if (stopOnMatch && live && person != null && frameMatches) {
                holding = true
                LiveMatchActivity.Match(Images.cropFace(frame, face.bounds(), 320, mirrored), person!!,
                    bestScore, smoothedLiveness, face.sharpness, attributes, mirrored)
            } else null
            post(start) {
                if (match != null) {
                    if (frameSession == session && !isFinishing) {
                        matchScreen.launch(LiveMatchActivity.intent(this, match))
                    } else {
                        match.faceCrop.recycle()
                    }
                }
                boxes.showBoxes(labelled, width, height, mirrored)
                hint.visibility = View.GONE
                showPanel(result, mirrored)
            }
        } catch (error: Exception) {
            Log.w(TAG, "Frame analysis failed.", error)
        } finally {
            frame.recycle()
        }
    }

    /** What the bottom panel shows for one frame. */
    private class Result(
        val enrolled: Int,
        val decided: Boolean,
        val live: Boolean,
        val livenessScore: Float,
        /** Face sharpness (OFIQ, 0..100) from detection, for this frame. */
        val sharpness: Float,
        val bestScore: Float,
        val person: Person?,
        val thumbnail: Bitmap?,
        val attributes: AttributeInfo?,
    )

    private fun showPanel(result: Result, mirrored: Boolean) {
        panel.visibility = View.VISIBLE
        panelLiveness.text = getString(if (result.live) R.string.liveness_live else R.string.liveness_spoof,
            result.livenessScore)
        panelLiveness.setTextColor(color(if (result.live) R.color.camera_live else R.color.camera_spoof))
        panelSharpness.text = getString(R.string.sharpness, result.sharpness)
        Ui.showAttributes(panelAttributes, result.attributes, mirrored)
        val person = result.person
        when {
            !result.live -> {
                panelTitle.setText(R.string.identify_spoof)
                panelTitle.setTextColor(color(R.color.camera_spoof))
                panelDetail.setText(R.string.identify_spoof_detail)
                panelPhoto.setImageResource(R.drawable.ic_error)
            }
            result.enrolled == 0 -> {
                panelTitle.setText(R.string.identify_empty)
                panelTitle.setTextColor(color(R.color.camera_on_panel))
                panelDetail.setText(R.string.identify_empty_detail)
                panelPhoto.setImageResource(R.drawable.ic_person_placeholder)
            }
            person != null -> {
                panelTitle.text = person.name
                panelTitle.setTextColor(color(R.color.camera_live))
                panelDetail.text = getString(R.string.identify_match, result.bestScore, Config.MATCH_THRESHOLD)
                if (result.thumbnail != null) {
                    panelPhoto.setImageBitmap(result.thumbnail)
                } else {
                    panelPhoto.setImageResource(R.drawable.ic_person_placeholder)
                }
            }
            result.decided -> {
                panelTitle.setText(R.string.identify_unknown)
                panelTitle.setTextColor(color(R.color.camera_on_panel))
                panelDetail.text = getString(R.string.live_unknown_detail, result.bestScore, Config.MATCH_THRESHOLD)
                panelPhoto.setImageResource(R.drawable.ic_person_placeholder)
            }
            else -> {
                panelTitle.setText(R.string.live_label_checking)
                panelTitle.setTextColor(color(R.color.camera_on_panel))
                panelDetail.setText(R.string.live_checking_detail)
                panelPhoto.setImageResource(R.drawable.ic_person_placeholder)
            }
        }
    }

    /** Posts a UI update and refreshes the frame-rate readout. */
    private fun post(frameStart: Long, update: () -> Unit) {
        val now = SystemClock.elapsedRealtime()
        val frameMillis = now - frameStart
        if (lastFrameAt > 0) {
            val instant = 1000f / max(1L, now - lastFrameAt)
            fps = if (fps == 0f) instant else 0.8f * fps + 0.2f * instant
        }
        lastFrameAt = now
        val statsText = String.format(Locale.US, "%.1f fps · %d ms", fps, frameMillis)
        runOnUiThread {
            if (isFinishing) return@runOnUiThread
            update()
            stats.text = statsText
        }
    }

    private fun vote(id: String) {
        votes.addLast(id)
        while (votes.size > VOTE_WINDOW) votes.removeFirst()
    }

    /** The identity with at least VOTES_NEEDED of the recent votes, or null while undecided. */
    private fun decidedIdentity(): String? {
        val counts = HashMap<String, Int>()
        for (id in votes) {
            val count = (counts[id] ?: 0) + 1
            if (count >= VOTES_NEEDED) return id
            counts[id] = count
        }
        return null
    }

    private fun thumbnail(person: Person): Bitmap? =
        thumbnails[person.id] ?: BitmapFactory.decodeFile(person.thumbnail.path)?.also {
            thumbnails[person.id] = it
        }

    private fun color(@ColorRes id: Int): Int = ContextCompat.getColor(this, id)

    override fun onDestroy() {
        super.onDestroy()
        analysisExecutor.shutdown()
    }

    private companion object {
        const val TAG = "LiveIdentify"
        const val USE_FRONT = "useFront"
        const val PREFS = "live_identify"
        const val STOP_ON_MATCH = "stopOnMatch"
        /** Frames that vote on the identity. */
        const val VOTE_WINDOW = 5
        /** Votes needed before a name (or "unknown") is shown. */
        const val VOTES_NEEDED = 3
        /** Weight of the newest liveness score in the running average. */
        const val LIVENESS_SMOOTHING = 0.4f
        /** Frames darker than this (mean brightness, 0..255) are skipped while the camera warms up. */
        const val DARK_FRAME_LEVEL = 40
        /** The longest the camera warm-up waits for a bright enough frame. */
        const val WARM_UP_MS = 2000L
        const val UNKNOWN = ""
    }
}
