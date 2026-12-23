package ai.qazsmartvision.facedemo

import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import ai.qazsmartvision.facesdk.FaceException
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** Home: Enroll, Identify, the list of enrolled faces, the quickstart and the license status. */
class MainActivity : AppCompatActivity() {
    /** What the chosen photo is for. */
    private enum class Action { ENROLL, IDENTIFY }

    private var pending: Action? = null
    private var licenseError: FaceException? = null
    private lateinit var enrolledCount: TextView

    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) open(uri)
    }

    private val capture = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        if (result.resultCode == RESULT_OK && uri != null) {
            open(uri, result.data?.getBooleanExtra(CaptureActivity.EXTRA_MIRRORED, false) ?: false)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        savedInstanceState?.getString(PENDING_ACTION)?.let { pending = Action.valueOf(it) }
        enrolledCount = findViewById(R.id.enrolled_count)
        findViewById<View>(R.id.card_enroll).setOnClickListener { chooseSource(Action.ENROLL) }
        findViewById<View>(R.id.card_identify).setOnClickListener { chooseSource(Action.IDENTIFY) }
        findViewById<View>(R.id.card_enrolled).setOnClickListener {
            startActivity(Intent(this, EnrolledActivity::class.java))
        }
        findViewById<View>(R.id.card_quickstart).setOnClickListener {
            startActivity(Intent(this, QuickstartActivity::class.java))
        }
        findViewById<View>(R.id.card_license).setOnClickListener { showLicenseDetails() }

        // Load the models early so the first photo is processed without delay.
        val app = FaceDemoApp.from(this)
        app.worker.execute {
            try {
                app.face()
            } catch (ignored: Exception) {
                // Reported when a photo is processed.
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val app = FaceDemoApp.from(this)
        app.worker.execute {
            // The SDK (and its license) is created once; FaceException means the license failed.
            try {
                app.face()
                runOnUiThread { showLicense(null) }
            } catch (error: FaceException) {
                runOnUiThread { showLicense(error) }
            }
        }
        app.worker.execute {
            val count = app.store().size()
            runOnUiThread {
                enrolledCount.text = resources.getQuantityString(R.plurals.people_count, count, count)
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        pending?.let { outState.putString(PENDING_ACTION, it.name) }
    }

    /** error is null when QsvFace.create succeeded (the license is activated). */
    private fun showLicense(error: FaceException?) {
        if (isFinishing) return
        licenseError = error
        val active = error == null
        val subtitle = findViewById<TextView>(R.id.license_subtitle)
        val icon = findViewById<ImageView>(R.id.license_icon)
        val color = ContextCompat.getColor(this, if (active) R.color.live else R.color.spoof)
        subtitle.text = if (error == null) getString(R.string.license_active)
            else getString(R.string.license_problem, error.message)
        subtitle.setTextColor(color)
        icon.setImageResource(if (active) R.drawable.ic_shield else R.drawable.ic_error)
        icon.imageTintList = ColorStateList.valueOf(color)
        icon.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this,
            if (active) R.color.live_container else R.color.spoof_container))
    }

    private fun showLicenseDetails() {
        val error = licenseError
        val text = StringBuilder()
        if (error == null) {
            text.append("Status: Activated\n")
        } else {
            text.append("Status: Not activated (").append(error.code).append(")\n")
            text.append(error.message).append('\n')
        }
        text.append("This app: ").append(packageName)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.license_details_title)
            .setMessage(text.toString())
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private fun chooseSource(action: Action) {
        pending = action
        val identify = action == Action.IDENTIFY
        MaterialAlertDialogBuilder(this)
            .setTitle(if (identify) R.string.identify_title else R.string.enroll_title)
            .setItems(arrayOf<CharSequence>(
                getString(if (identify) R.string.source_live_camera else R.string.source_camera),
                getString(R.string.source_gallery))) { _, which ->
                when {
                    which != 0 -> pickImage.launch("image/*")
                    identify -> startActivity(Intent(this, LiveIdentifyActivity::class.java))
                    else -> capture.launch(Intent(this, CaptureActivity::class.java))
                }
            }
            .show()
    }

    /** Opens the photo for the pending action; mirrored is true for a front camera photo. */
    private fun open(uri: Uri, mirrored: Boolean = false) {
        val action = pending ?: return
        val target = if (action == Action.ENROLL) EnrollActivity::class.java else IdentifyActivity::class.java
        startActivity(Intent(this, target).setData(uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            .putExtra(CaptureActivity.EXTRA_MIRRORED, mirrored))
    }

    private companion object {
        const val PENDING_ACTION = "pendingAction"
    }
}
