package ai.qazsmartvision.quickstart

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.ComponentActivity
import ai.qazsmartvision.facesdk.FaceException
import ai.qazsmartvision.facesdk.FaceTemplate
import java.io.IOException
import java.util.Locale
import java.util.concurrent.Executors

/**
 * 1:1 verification: are the people in two photos the same person?
 *
 * For each photo the app runs detect(), checkLiveness() and extractTemplate()
 * ([PhotoAnalysis]), then compares the two templates with [FaceTemplate.verify].
 */
class VerifyActivity : ComponentActivity() {
    /** Inference runs here, never on the UI thread. */
    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var slots: Array<Slot>
    private lateinit var picker: PhotoPicker
    private lateinit var sdkStatus: TextView
    private lateinit var verdict: TextView
    private lateinit var verdictDetail: TextView

    /** One of the two photos being compared. Fields are used on the UI thread. */
    private class Slot(val image: ImageView, val status: TextView) {
        /** Null until the photo has exactly one face. */
        var template: FaceTemplate? = null
        var live = false
        var generation = 0
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_verify)
        picker = PhotoPicker(this) { request, photo -> analyze(slots[request], photo) }
        picker.restore(savedInstanceState)
        sdkStatus = findViewById(R.id.sdk_status)
        verdict = findViewById(R.id.verdict)
        verdictDetail = findViewById(R.id.verdict_detail)
        slots = arrayOf(
            bindSlot(0, R.id.photo1_image, R.id.photo1_status, R.id.photo1_gallery, R.id.photo1_camera),
            bindSlot(1, R.id.photo2_image, R.id.photo2_status, R.id.photo2_gallery, R.id.photo2_camera),
        )
        showComparison()
    }

    private fun bindSlot(index: Int, image: Int, status: Int, gallery: Int, camera: Int): Slot {
        findViewById<View>(gallery).setOnClickListener { picker.fromGallery(index) }
        findViewById<View>(camera).setOnClickListener { picker.fromCamera(index) }
        return Slot(findViewById(image), findViewById(status))
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        picker.save(outState)
    }

    /** Decodes the photo and runs the SDK on the worker, then shows the result. */
    private fun analyze(slot: Slot, uri: Uri) {
        val generation = ++slot.generation
        slot.template = null
        slot.status.setText(R.string.analyzing)
        showComparison()
        worker.execute {
            var status: String
            var preview: Bitmap? = null
            var template: FaceTemplate? = null
            var live = false
            try {
                val photo = Images.decode(this, uri, MAX_IMAGE_EDGE)
                val analysis = try {
                    PhotoAnalysis.run(Sdk.get(this), photo).also {
                        preview = Images.withFaceBoxes(photo, it.faces)
                    }
                } finally {
                    photo.recycle()
                }
                template = analysis.template
                val text = StringBuilder(analysis.log)
                analysis.liveness?.let { liveness ->
                    live = liveness.score >= Sdk.LIVENESS_THRESHOLD
                    text.append('\n').append(getString(if (live) R.string.live else R.string.spoof,
                        liveness.score, Sdk.LIVENESS_THRESHOLD))
                }
                status = text.toString()
            } catch (error: FaceException) {
                status = getString(R.string.sdk_error, error.code.name, error.message)
            } catch (error: IOException) {
                status = getString(R.string.image_error)
            } catch (error: SecurityException) {
                status = getString(R.string.image_error)
            }
            val finalPreview = preview
            val finalTemplate = template
            val finalLive = live
            runOnUiThread {
                if (isDestroyed || generation != slot.generation) return@runOnUiThread
                sdkStatus.setText(R.string.sdk_loaded)
                if (finalPreview != null) slot.image.setImageBitmap(finalPreview)
                slot.status.text = status
                slot.template = finalTemplate
                slot.live = finalLive
                showComparison()
            }
        }
    }

    /** 1:1 verification: compares the two templates once both photos are analyzed. */
    private fun showComparison() {
        val first = slots[0].template
        val second = slots[1].template
        if (first == null || second == null) {
            verdict.setText(R.string.verdict_waiting)
            verdict.setTextColor(Color.GRAY)
            verdictDetail.setText(R.string.verdict_waiting_detail)
            return
        }

        val score = FaceTemplate.verify(first, second)
        val same = score >= Sdk.MATCH_THRESHOLD
        verdict.setText(if (same) R.string.verdict_same else R.string.verdict_different)
        verdict.setTextColor(if (same) Color.rgb(27, 127, 59) else Color.rgb(186, 26, 26))

        val detail = StringBuilder(String.format(Locale.US,
            "FaceTemplate.verify(template1, template2) → %.2f%n", score))
        detail.append(getString(R.string.verdict_rule, score, if (same) "≥" else "<", Sdk.MATCH_THRESHOLD))
        if (!slots[0].live || !slots[1].live) {
            detail.append('\n').append(getString(R.string.verdict_spoof_note))
        }
        verdictDetail.text = detail
    }

    override fun onDestroy() {
        super.onDestroy()
        worker.shutdown()
    }

    private companion object {
        const val MAX_IMAGE_EDGE = 1600
    }
}
