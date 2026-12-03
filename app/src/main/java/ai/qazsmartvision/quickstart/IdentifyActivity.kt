package ai.qazsmartvision.quickstart

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import ai.qazsmartvision.facesdk.FaceException
import ai.qazsmartvision.facesdk.FaceTemplate
import java.io.IOException
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.roundToInt

/**
 * 1:N identification: who, among the enrolled people, is in this photo?
 *
 * The SDK provides 1:1 verification; 1:N is built on it. Enrolling stores the face
 * template from [PhotoAnalysis]. Identifying compares the new template with every
 * enrolled one using [FaceTemplate.verify] and picks the highest score (see [identify]).
 * In a real app, save templates with [FaceTemplate.toByteArray] and load them with
 * [FaceTemplate.fromByteArray]; here they are kept in memory.
 */
class IdentifyActivity : ComponentActivity() {
    /** An enrolled person. Used on the UI thread. */
    private class Person(val name: String, val template: FaceTemplate)

    /** One 1:N result. */
    private class Match(val person: Person, val score: Float)

    private val worker = Executors.newSingleThreadExecutor()
    private val enrolled = mutableListOf<Person>()
    private lateinit var picker: PhotoPicker
    private lateinit var sdkStatus: TextView
    private lateinit var enrollStatus: TextView
    private lateinit var enrolledFaces: LinearLayout
    private lateinit var probeImage: ImageView
    private lateinit var identifyStatus: TextView
    private lateinit var verdict: TextView
    private lateinit var verdictDetail: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_identify)
        picker = PhotoPicker(this, ::analyze)
        picker.restore(savedInstanceState)
        sdkStatus = findViewById(R.id.sdk_status)
        enrollStatus = findViewById(R.id.enroll_status)
        enrolledFaces = findViewById(R.id.enrolled_faces)
        probeImage = findViewById(R.id.probe_image)
        identifyStatus = findViewById(R.id.identify_status)
        verdict = findViewById(R.id.verdict)
        verdictDetail = findViewById(R.id.verdict_detail)
        findViewById<View>(R.id.enroll_gallery).setOnClickListener { picker.fromGallery(ENROLL) }
        findViewById<View>(R.id.enroll_camera).setOnClickListener { picker.fromCamera(ENROLL) }
        findViewById<View>(R.id.identify_gallery).setOnClickListener { picker.fromGallery(IDENTIFY) }
        findViewById<View>(R.id.identify_camera).setOnClickListener { picker.fromCamera(IDENTIFY) }
        showEnrolledCount()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        picker.save(outState)
    }

    /** Runs the SDK on the photo, then enrolls it or identifies it. */
    private fun analyze(request: Int, uri: Uri) {
        val status = if (request == ENROLL) enrollStatus else identifyStatus
        status.setText(R.string.analyzing)
        worker.execute {
            var text: String
            var analysis: PhotoAnalysis? = null
            var preview: Bitmap? = null
            var face: Bitmap? = null
            try {
                val photo = Images.decode(this, uri, MAX_IMAGE_EDGE)
                try {
                    val result = PhotoAnalysis.run(Sdk.get(this), photo)
                    analysis = result
                    preview = Images.withFaceBoxes(photo, result.faces)
                    if (result.template != null) face = Images.cropFace(photo, result.faces[0], 160)
                } finally {
                    photo.recycle()
                }
                text = analysis.log
                analysis.liveness?.let { liveness ->
                    val live = liveness.score >= Sdk.LIVENESS_THRESHOLD
                    text += "\n" + getString(if (live) R.string.live else R.string.spoof,
                        liveness.score, Sdk.LIVENESS_THRESHOLD)
                }
            } catch (error: FaceException) {
                text = getString(R.string.sdk_error, error.code.name, error.message)
            } catch (error: IOException) {
                text = getString(R.string.image_error)
            } catch (error: SecurityException) {
                text = getString(R.string.image_error)
            }
            val template = analysis?.template
            val finalPreview = preview
            val finalFace = face
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                sdkStatus.setText(R.string.sdk_loaded)
                status.text = text
                if (request == ENROLL) {
                    if (template != null) enroll(template, finalFace)
                } else {
                    if (finalPreview != null) probeImage.setImageBitmap(finalPreview)
                    showIdentification(template)
                }
            }
        }
    }

    /** Enrolling = keeping the template (and a name) for later searches. */
    private fun enroll(template: FaceTemplate, face: Bitmap?) {
        val person = Person(getString(R.string.person_name, enrolled.size + 1), template)
        enrolled.add(person)
        addEnrolledFace(person, face)
        enrollStatus.append("\n" + getString(R.string.enrolled_as, person.name))
        showEnrolledCount()
    }

    /**
     * 1:N identification: FaceTemplate.verify(probe, each enrolled template), highest score
     * first. This is the whole search.
     */
    private fun identify(probe: FaceTemplate): List<Match> =
        enrolled.map { Match(it, FaceTemplate.verify(probe, it.template)) }
            .sortedByDescending { it.score }

    private fun showIdentification(probe: FaceTemplate?) {
        if (probe == null) {
            verdict.setText(R.string.identify_no_face)
            verdict.setTextColor(Color.GRAY)
            verdictDetail.text = ""
            return
        }
        if (enrolled.isEmpty()) {
            verdict.setText(R.string.identify_empty)
            verdict.setTextColor(Color.GRAY)
            verdictDetail.setText(R.string.identify_empty_detail)
            return
        }

        val matches = identify(probe)

        val best = matches[0]
        val known = best.score >= Sdk.MATCH_THRESHOLD
        verdict.text = if (known) best.person.name else getString(R.string.identify_unknown)
        verdict.setTextColor(if (known) Color.rgb(27, 127, 59) else Color.rgb(186, 26, 26))

        val detail = StringBuilder()
        for (match in matches.take(TOP_RESULTS)) {
            detail.append(String.format(Locale.US, "verify(probe, %s) → %.2f%n",
                match.person.name, match.score))
        }
        if (matches.size > TOP_RESULTS) {
            detail.append(getString(R.string.identify_more, matches.size - TOP_RESULTS)).append('\n')
        }
        detail.append(getString(R.string.identify_rule, best.score, if (known) "≥" else "<",
            Sdk.MATCH_THRESHOLD, matches.size))
        verdictDetail.text = detail
    }

    private fun addEnrolledFace(person: Person, face: Bitmap?) {
        val density = resources.displayMetrics.density
        val item = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, 0, (10 * density).roundToInt(), 0)
        }
        val size = (64 * density).roundToInt()
        item.addView(ImageView(this).apply { setImageBitmap(face) }, LinearLayout.LayoutParams(size, size))
        item.addView(TextView(this).apply {
            text = person.name
            textSize = 12f
            setTextColor(Color.rgb(68, 71, 78))
        })
        enrolledFaces.addView(item)
    }

    private fun showEnrolledCount() {
        findViewById<TextView>(R.id.enrolled_title).text =
            resources.getQuantityString(R.plurals.enrolled_count, enrolled.size, enrolled.size)
    }

    override fun onDestroy() {
        super.onDestroy()
        worker.shutdown()
    }

    private companion object {
        const val ENROLL = 0
        const val IDENTIFY = 1
        const val MAX_IMAGE_EDGE = 1600
        const val TOP_RESULTS = 3
    }
}
