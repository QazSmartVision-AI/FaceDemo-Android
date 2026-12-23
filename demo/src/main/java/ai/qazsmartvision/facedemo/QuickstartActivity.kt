package ai.qazsmartvision.facedemo

import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

/**
 * In-app quickstart: how to add the Face SDK, a first detection, liveness and comparison, the options and the usual
 * problems. The same steps as the other Face SDK demos, with the Android calls.
 */
class QuickstartActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(ContextCompat.getColor(this@QuickstartActivity, R.color.background))
        }
        root.addView(titleBar(getString(R.string.quickstart_title), ContextCompat.getColor(this, R.color.brand_primary),
            onBack = { finish() }), ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)

        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(24))
        }
        body.addView(text(getString(R.string.quickstart_intro), 15f, secondary = true))

        body.addView(step(1, "Add the SDK",
            text("Copy ${getString(R.string.quickstart_aar)} into libs/ and add it to the app: implementation files(\"libs/${getString(R.string.quickstart_aar)}\"). The models and the native library are inside the AAR."),
            text("Set your license in the app (Edition.kt in the demo). The SDK checks it when the engine is created, for this app's package name."),
        ))
        body.addView(step(2, "Create the engine",
            text("Create one QsvFace, reuse it, and call it off the main thread."),
            code("""
                import ai.qazsmartvision.facesdk.QsvFace

                val qsv = QsvFace.create(context, licenseText)   // checks the license, loads the models
            """),
        ))
        body.addView(step(3, "Detect and check a face",
            text("detect returns the faces, largest first. An empty list means no face was found."),
            code("""
                val faces = withContext(Dispatchers.Default) { qsv.detect(bitmap) }
                val face = faces.firstOrNull() ?: return

                val liveness = qsv.checkLiveness(bitmap, face)   // a live face scores high
                val sharpness = face.sharpness                    // 0..100, higher is sharper
            """),
        ))
        body.addView(step(4, "Extract a template and compare",
            text("A template is the face's features. Compare two templates for a 1:1 verification."),
            code("""
                val template = qsv.extractTemplate(bitmap, face)
                val score = FaceTemplate.verify(enrolled, template)   // same person when score >= 0.80
            """),
        ))
        body.addView(step(5, "Camera frames (YUV)",
            text("A camera preview gives YUV_420_888 frames. Wrap the planes in a YuvFrame and call analyzeYuv420: it detects, checks liveness and extracts a template for each face. Pass the frame's rotation and whether it is mirrored (front camera). Face SDK Pro returns ProFrameFace, which also has attributes."),
            code("""
                import ai.qazsmartvision.facesdk.YuvFrame

                val frame = YuvFrame(width, height, y, yRowStride, u, uRowStride, uPixelStride, v, vRowStride, vPixelStride)
                val results = withContext(Dispatchers.Default) { qsv.analyzeYuv420(frame, rotation, mirror) }
                results.firstOrNull()?.let { result ->
                    val face = result.face
                    val live = result.liveness.score >= 0.5f   // the liveness threshold
                    val template = result.template
                }
            """),
        ))
        body.addView(step(6, "Store a template",
            text("Save a template as bytes and read it back later. Templates never leave the device."),
            code("""
                val saved: ByteArray = template.toByteArray()
                val restored = FaceTemplate.fromByteArray(saved)
            """),
        ))
        body.addView(step(7, "Face attributes (Face SDK Pro)",
            text("The Pro edition adds head pose, age, gender, mask, glasses, eye state and expression."),
            code("""
                val attributes = qsv.analyzeAttributes(bitmap, face)
                println("yaw ${'$'}{attributes.yaw}, pitch ${'$'}{attributes.pitch}")
            """),
        ))
        body.addView(step(8, "Thresholds",
            bullets(
                "Liveness (0.5): a live face scores at least this. Lower it only with care.",
                "Match (0.80): two templates of the same person score at least this.",
                "Sharpness (0..100): higher is sharper. Blurred photos match less reliably.",
            ),
        ))
        body.addView(step(9, "Troubleshooting",
            bullets(
                "License error (FaceException): the license is missing, is for another package name, or has expired. The message says which.",
                "Missing models or native library: check that the AAR is in libs/ and that the app's ABIs are included.",
                "No face found: use a photo where the face is larger and well lit.",
                "Low liveness: the face may be a photo or a screen, or the light is poor.",
                "The emulator's camera is a virtual scene; use a device for real faces.",
            ),
        ))

        root.addView(ScrollView(this).apply { addView(body) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)
    }

    private fun text(s: String, size: Float = 15f, secondary: Boolean = false): TextView = TextView(this).apply {
        text = s.trimIndent()
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        setTextColor(ContextCompat.getColor(this@QuickstartActivity,
            if (secondary) R.color.on_surface_variant else R.color.on_surface))
        setPadding(0, dp(4), 0, dp(4))
    }

    private fun code(s: String): HorizontalScrollView {
        val view = TextView(this).apply {
            text = s.trimIndent()
            typeface = Typeface.MONOSPACE
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(ContextCompat.getColor(this@QuickstartActivity, R.color.on_surface))
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(android.graphics.Color.WHITE)
            }
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        return HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(view)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dp(8) }
        }
    }

    private fun bullets(vararg items: String): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        items.forEach { item ->
            addView(TextView(this@QuickstartActivity).apply {
                text = "•  $item"
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setTextColor(ContextCompat.getColor(this@QuickstartActivity, R.color.on_surface))
                setPadding(0, dp(3), 0, dp(3))
            })
        }
    }

    /** A numbered card with a title and its parts. */
    private fun step(number: Int, title: String, vararg parts: View): LinearLayout {
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(TextView(this@QuickstartActivity).apply {
                text = number.toString()
                setTextColor(android.graphics.Color.WHITE)
                gravity = Gravity.CENTER
                setTypeface(typeface, Typeface.BOLD)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(ContextCompat.getColor(this@QuickstartActivity, R.color.brand_primary))
                }
                layoutParams = LinearLayout.LayoutParams(dp(28), dp(28))
            })
            addView(TextView(this@QuickstartActivity).apply {
                text = title
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@QuickstartActivity, R.color.on_surface))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(10) }
            })
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(ContextCompat.getColor(this@QuickstartActivity, R.color.surface_variant))
            }
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(16) }
            addView(header)
            parts.forEach { addView(it) }
        }
    }
}
