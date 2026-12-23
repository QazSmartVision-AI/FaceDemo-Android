package ai.qazsmartvision.facedemo

import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.ArrayAdapter
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputLayout

/** Analyzes a photo and enrolls its face under a name. */
class EnrollActivity : AppCompatActivity() {
    private lateinit var progress: View
    private lateinit var content: View
    private lateinit var errorView: View
    private lateinit var errorText: TextView
    private lateinit var face: ImageView
    private lateinit var liveness: TextView
    private lateinit var matchHint: TextView
    private lateinit var nameLayout: TextInputLayout
    private lateinit var name: MaterialAutoCompleteTextView
    private lateinit var save: MaterialButton
    private lateinit var batchView: View
    private lateinit var batchTitle: TextView
    private lateinit var batchRows: LinearLayout

    private var analysis: FaceAnalysis? = null
    private var saving = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_enroll)
        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { finish() }
        progress = findViewById(R.id.progress)
        content = findViewById(R.id.content)
        errorView = findViewById(R.id.error)
        errorText = findViewById(R.id.error_text)
        face = findViewById(R.id.face)
        liveness = findViewById(R.id.liveness)
        matchHint = findViewById(R.id.match_hint)
        nameLayout = findViewById(R.id.name_layout)
        name = findViewById(R.id.name)
        save = findViewById(R.id.save)
        findViewById<View>(R.id.error_button).setOnClickListener { finish() }
        save.setOnClickListener { enroll() }
        batchView = createBatchView()
        name.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                nameLayout.error = null
                updateSave()
            }
        })
        val uri = intent.data
        if (uri == null) finish() else analyze(uri)
    }

    private fun analyze(uri: Uri) {
        showOnly(progress)
        val app = FaceDemoApp.from(this)
        val mirrored = intent.getBooleanExtra(CaptureActivity.EXTRA_MIRRORED, false)
        app.worker.execute {
            try {
                val image = Images.decode(this, uri, Config.MAX_IMAGE_EDGE)
                val faces = app.face().detect(image)
                if (faces.size > 1) {
                    val outcomes = try {
                        BatchEnroll.run(app.face(), app.store(), image, faces, mirrored)
                    } finally {
                        image.recycle()
                    }
                    runOnUiThread { showBatch(outcomes) }
                    return@execute
                }
                val result = try {
                    FaceAnalysis.run(app.face(), image, mirrored)
                } finally {
                    image.recycle()
                }
                val store = app.store()
                val best = result.template?.let { store.search(it, 1).firstOrNull() }
                    ?.takeIf { it.score >= Config.MATCH_THRESHOLD }
                val similar = best?.let { store.get(it.id) }
                val similarScore = best?.score ?: 0f
                val names = store.people().map { it.name }
                runOnUiThread { show(result, similar, similarScore, names) }
            } catch (error: Exception) {
                runOnUiThread { showError(getString(R.string.error_processing, error.message)) }
            }
        }
    }

    /** The results of a photo with several faces: every face enrolled, with a Done button. */
    private fun createBatchView(): View {
        val scroll = ScrollView(this)
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(24))
        }
        batchTitle = TextView(this).apply {
            textSize = 18f
            setTypeface(typeface, Typeface.BOLD)
        }
        column.addView(batchTitle)
        batchRows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        column.addView(batchRows, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) })
        column.addView(MaterialButton(this).apply {
            text = getString(R.string.batch_done)
            setOnClickListener { finish() }
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })
        scroll.addView(column)
        scroll.visibility = View.GONE
        // Same place and size as the enroll content, so it replaces it on screen.
        val parent = content.parent as ViewGroup
        parent.addView(scroll, parent.indexOfChild(content) + 1)
        scroll.layoutParams = content.layoutParams
        return scroll
    }

    private fun showBatch(outcomes: List<EnrollOutcome>) {
        if (isFinishing) return
        batchTitle.text = getString(R.string.batch_title, outcomes.size)
        batchRows.removeAllViews()
        for (outcome in outcomes) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            row.addView(ImageView(this).apply {
                setImageBitmap(outcome.crop)
                scaleType = ImageView.ScaleType.CENTER_CROP
            }, LinearLayout.LayoutParams(dp(64), dp(64)))
            val text = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), 0, 0, 0)
            }
            text.addView(TextView(this).apply {
                this.text = outcome.name
                textSize = 16f
                setTypeface(typeface, Typeface.BOLD)
            })
            text.addView(TextView(this).apply {
                this.text = if (outcome.added) getString(R.string.batch_added, outcome.score, outcome.photoCount)
                else getString(R.string.batch_new)
            })
            row.addView(text, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            batchRows.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) })
        }
        showOnly(batchView)
    }

    private fun show(result: FaceAnalysis, similar: Person?, similarScore: Float, names: List<String>) {
        if (isFinishing) return
        when (result.status) {
            FaceAnalysis.Status.NO_FACE -> {
                showError(getString(R.string.error_no_face))
                return
            }
            FaceAnalysis.Status.MULTIPLE_FACES -> {
                showError(resources.getQuantityString(R.plurals.error_many_faces,
                    result.faceCount, result.faceCount))
                return
            }
            FaceAnalysis.Status.OK -> Unit
        }
        analysis = result
        showOnly(content)
        face.setImageBitmap(result.faceCrop)
        result.liveness?.let { Ui.showLiveness(liveness, it) }
        result.sharpness?.let { findViewById<TextView>(R.id.sharpness).text = getString(R.string.sharpness, it) }
        Ui.showAttributes(findViewById(R.id.attributes), result.attributes,
            intent.getBooleanExtra(CaptureActivity.EXTRA_MIRRORED, false))
        name.setAdapter(ArrayAdapter(this, android.R.layout.simple_list_item_1, names))
        if (similar != null) {
            // Probably someone already enrolled: suggest adding this photo to them.
            matchHint.visibility = View.VISIBLE
            matchHint.text = getString(R.string.enroll_similar, similar.name, similarScore)
            name.setText(similar.name, false)
        } else {
            matchHint.visibility = View.GONE
            name.setText(Names.random(names), false)
        }
        updateSave()
    }

    private fun enroll() {
        val current = analysis ?: return
        if (saving) return
        val template = current.template ?: return
        val faceCrop = current.faceCrop ?: return
        val value = name.text?.toString()?.trim().orEmpty()
        if (value.isEmpty()) {
            nameLayout.error = getString(R.string.enroll_name_required)
            return
        }
        saving = true
        updateSave()
        val app = FaceDemoApp.from(this)
        app.worker.execute {
            try {
                val store = app.store()
                val existing = store.findByName(value) != null
                val person = store.enroll(value, template, faceCrop)
                runOnUiThread {
                    Toast.makeText(this,
                        if (existing) getString(R.string.enroll_added_photo, person.name, person.photoCount)
                        else getString(R.string.enroll_done, person.name),
                        Toast.LENGTH_LONG).show()
                    finish()
                }
            } catch (error: Exception) {
                runOnUiThread {
                    saving = false
                    updateSave()
                    Toast.makeText(this, getString(R.string.error_processing, error.message),
                        Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun updateSave() {
        val hasName = !name.text?.toString()?.trim().isNullOrEmpty()
        save.isEnabled = analysis != null && hasName && !saving
    }

    private fun showError(message: String) {
        errorText.text = message
        showOnly(errorView)
    }

    private fun showOnly(visible: View) {
        for (view in listOf(progress, content, errorView, batchView)) {
            view.visibility = if (view === visible) View.VISIBLE else View.GONE
        }
    }
}
