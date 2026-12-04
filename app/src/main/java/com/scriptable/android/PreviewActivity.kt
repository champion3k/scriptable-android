package com.scriptable.android

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.scriptable.android.data.ScriptStore
import com.scriptable.android.engine.RunRequest
import com.scriptable.android.engine.RunResult
import com.scriptable.android.engine.ScriptEngine
import com.scriptable.android.widget.WidgetRenderer
import kotlin.math.min

class PreviewActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_SCRIPT_ID = "scriptId"
        const val EXTRA_PARAMETER = "parameter"
        private const val EXTRA_FAMILY = "family"
    }

    private var scriptId: String = ""
    private var family: String = "medium"
    private var running = false

    private lateinit var parameterInput: EditText
    private lateinit var container: FrameLayout
    private lateinit var image: ImageView
    private lateinit var progress: ProgressBar
    private lateinit var status: TextView
    private lateinit var logs: TextView
    private lateinit var runButton: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        scriptId = intent.getStringExtra(EXTRA_SCRIPT_ID) ?: ""
        val script = ScriptStore.get(this, scriptId)
        if (script == null) {
            finish()
            return
        }
        family = intent.getStringExtra(EXTRA_FAMILY) ?: "medium"
        setContentView(R.layout.activity_preview)

        findViewById<TextView>(R.id.preview_title).text = script.name
        parameterInput = findViewById(R.id.parameter_input)
        parameterInput.setText(intent.getStringExtra(EXTRA_PARAMETER) ?: "")
        container = findViewById(R.id.widget_container)
        image = findViewById(R.id.widget_image)
        progress = findViewById(R.id.progress)
        status = findViewById(R.id.preview_status)
        logs = findViewById(R.id.logs_text)
        runButton = findViewById(R.id.run_button)

        findViewById<ImageButton>(R.id.back_button).setOnClickListener { finish() }
        findViewById<ImageButton>(R.id.refresh_button).setOnClickListener { runPreview() }
        runButton.setOnClickListener { runPreview() }

        val group = findViewById<MaterialButtonToggleGroup>(R.id.family_group)
        group.check(buttonForFamily(family))
        group.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            family = when (checkedId) {
                R.id.family_small -> "small"
                R.id.family_large -> "large"
                else -> "medium"
            }
            runPreview()
        }

        runPreview()
    }

    private fun runPreview() {
        if (running) return
        val script = ScriptStore.get(this, scriptId) ?: return
        running = true
        progress.visibility = View.VISIBLE
        status.visibility = View.GONE
        runButton.isEnabled = false
        logs.text = getString(R.string.logs_empty)

        ScriptEngine.run(
            this,
            RunRequest(
                scriptName = script.name,
                code = script.code,
                parameter = parameterInput.text.toString(),
                family = family,
                runsInApp = true,
                familyLocked = true,
                filesDir = filesDir.path
            )
        ) { result -> onResult(result) }
    }

    private fun onResult(result: RunResult) {
        running = false
        if (isFinishing || isDestroyed) return
        progress.visibility = View.GONE
        runButton.isEnabled = true

        val logText = buildString {
            if (!result.ok) {
                append(getString(R.string.error_prefix)).append(result.error ?: getString(R.string.unknown_error)).append("\n\n")
            }
            if (result.logs.isNotEmpty()) {
                append(result.logs.joinToString("\n"))
            } else if (result.ok) {
                append(getString(R.string.logs_ok))
            }
            if (isEmpty()) append(getString(R.string.logs_empty))
        }
        logs.text = logText

        if (!result.ok || result.widget == null) {
            image.setImageDrawable(null)
            status.text = result.error ?: getString(R.string.no_widget)
            status.visibility = View.VISIBLE
            return
        }

        val density = resources.displayMetrics.density
        val (widthDp, heightDp) = dimensionsFor(family)
        val renderWidth = (widthDp * density).toInt().coerceAtLeast(1)
        val renderHeight = (heightDp * density).toInt().coerceAtLeast(1)

        val bitmap = try {
            WidgetRenderer(density).render(result.widget, renderWidth, renderHeight)
        } catch (t: Throwable) {
            status.text = getString(R.string.render_error_prefix) + (t.message ?: t.toString())
            status.visibility = View.VISIBLE
            return
        }

        val availableWidth = resources.configuration.screenWidthDp - 32
        val scale = min(1f, availableWidth.toFloat() / widthDp)
        val displayWidth = (widthDp * scale * density).toInt()
        val displayHeight = (heightDp * scale * density).toInt()

        val params = LinearLayout.LayoutParams(displayWidth, displayHeight)
        params.gravity = Gravity.CENTER_HORIZONTAL
        params.topMargin = dp(20)
        container.layoutParams = params
        container.visibility = View.VISIBLE
        image.setImageBitmap(bitmap)
        status.visibility = View.GONE
    }

    private fun dimensionsFor(family: String): Pair<Int, Int> = when (family) {
        "small" -> 155 to 155
        "large" -> 329 to 345
        else -> 329 to 155
    }

    private fun buttonForFamily(family: String): Int = when (family) {
        "small" -> R.id.family_small
        "large" -> R.id.family_large
        else -> R.id.family_medium
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
