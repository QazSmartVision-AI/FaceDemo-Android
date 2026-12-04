package ai.qazsmartvision.facedemo

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.appbar.MaterialToolbar

/**
 * The live camera's "Stop on match" result: the face captured from the camera beside the
 * enrolled person's photo, with the match score, liveness, sharpness and (Pro) attributes.
 * "Scan again" (or Back) returns to the camera; "Done" closes the camera too.
 */
class LiveMatchActivity : AppCompatActivity() {
    /** One match, handed over in memory from [LiveIdentifyActivity] (a bitmap is too big for an Intent). */
    internal class Match(
        val faceCrop: Bitmap,
        val person: Person,
        val score: Float,
        val livenessScore: Float,
        val sharpness: Float,
        val attributes: AttributeInfo?,
        /** Front camera: faceCrop and the attributes are shown mirrored, like the preview. */
        val mirrored: Boolean,
    )

    private var match: Match? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // After process death the match is gone; go back to the camera.
        val match = pending ?: run { finish(); return }
        this.match = match
        setContentView(R.layout.activity_live_match)
        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { scanAgain() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = scanAgain()
        })
        findViewById<View>(R.id.scan_again).setOnClickListener { scanAgain() }
        findViewById<View>(R.id.done).setOnClickListener {
            setResult(RESULT_DONE)
            finish()
        }

        findViewById<ImageView>(R.id.captured).setImageBitmap(match.faceCrop)
        val enrolled = findViewById<ImageView>(R.id.enrolled)
        val thumbnail = BitmapFactory.decodeFile(match.person.thumbnail.path)
        if (thumbnail != null) enrolled.setImageBitmap(thumbnail)
        else enrolled.setImageResource(R.drawable.ic_person_placeholder)
        findViewById<TextView>(R.id.result_title).text = match.person.name
        findViewById<TextView>(R.id.result_subtitle).text =
            getString(R.string.identify_match, match.score, Config.MATCH_THRESHOLD)
        Ui.showLiveness(findViewById(R.id.liveness), match.livenessScore)
        findViewById<TextView>(R.id.sharpness).text = getString(R.string.sharpness, match.sharpness)
        Ui.showAttributes(findViewById(R.id.attributes), match.attributes, match.mirrored)
    }

    private fun scanAgain() {
        setResult(RESULT_OK)
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) {
            if (pending === match) pending = null
            match?.faceCrop?.recycle()
        }
    }

    internal companion object {
        /** Result code: close the live camera as well. */
        const val RESULT_DONE = RESULT_FIRST_USER

        private var pending: Match? = null

        fun intent(context: Context, match: Match): Intent {
            pending?.faceCrop?.recycle()
            pending = match
            return Intent(context, LiveMatchActivity::class.java)
        }
    }
}
