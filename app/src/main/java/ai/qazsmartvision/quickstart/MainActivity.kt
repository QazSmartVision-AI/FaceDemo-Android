package ai.qazsmartvision.quickstart

import ai.qazsmartvision.facesdk.FaceException
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.ComponentActivity

/** Face SDK Quickstart home: license state, then 1:1 verification or 1:N identification. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        findViewById<View>(R.id.open_verify).setOnClickListener {
            startActivity(Intent(this, VerifyActivity::class.java))
        }
        findViewById<View>(R.id.open_identify).setOnClickListener {
            startActivity(Intent(this, IdentifyActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        // QsvFace.create (inside Sdk.get) activates the license and loads the models, so it
        // runs off the main thread. It throws FaceException if the license cannot be used.
        Thread {
            try {
                Sdk.get(this)
                runOnUiThread { showActivated() }
            } catch (error: FaceException) {
                runOnUiThread { showLicenseError(error) }
            }
        }.start()
    }

    private fun showActivated() {
        if (isDestroyed) return
        val status = findViewById<TextView>(R.id.license_status)
        status.setText(R.string.license_valid)
        status.setTextColor(Color.rgb(27, 127, 59))
        findViewById<TextView>(R.id.license_details).text =
            "QsvFace.create(context, license)\n→ license activated, models loaded"
    }

    private fun showLicenseError(error: FaceException) {
        if (isDestroyed) return
        val status = findViewById<TextView>(R.id.license_status)
        status.setText(R.string.license_not_valid)
        status.setTextColor(Color.rgb(186, 26, 26))
        findViewById<TextView>(R.id.license_details).text =
            "QsvFace.create(context, license)\nthrows FaceException ${error.code}\n${error.message}"
    }
}
