package com.scriptable.android

import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class LicensesActivity : AppCompatActivity() {

    private lateinit var container: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_licenses)
        container = findViewById(R.id.licenses_container)
        findViewById<ImageButton>(R.id.back_button).setOnClickListener { finish() }

        addSection(R.string.licenses_frameworks)
        addGroup(
            listOf(
                "AndroidX",
                "Material Components",
                "Kotlin"
            )
        )
        addSection(R.string.licenses_fonts)
        addGroup(listOf("Roboto"))
        addSection(R.string.licenses_sounds)
        addGroup(listOf("Android system"))
    }

    private fun addSection(titleRes: Int) {
        val header = TextView(this).apply {
            text = getString(titleRes)
            setTextColor(ContextCompat.getColor(this@LicensesActivity, R.color.text_secondary))
            textSize = 17f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, dp(26f), 0, dp(10f))
        }
        container.addView(header)
    }

    private fun addGroup(names: List<String>) {
        val group = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(ContextCompat.getColor(this@LicensesActivity, R.color.settings_group))
                cornerRadius = dp(22f).toFloat()
            }
            clipToOutline = true
        }
        names.forEachIndexed { index, name ->
            if (index > 0) group.addView(divider())
            group.addView(row(name))
        }
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        params.bottomMargin = dp(12f)
        container.addView(group, params)
    }

    private fun row(name: String): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(56f)
            )
            setPadding(dp(16f), 0, dp(16f), 0)
            isClickable = true
            setOnClickListener { showLicense() }
        }
        val title = TextView(this).apply {
            text = name
            setTextColor(ContextCompat.getColor(this@LicensesActivity, R.color.text_primary))
            textSize = 17f
        }
        row.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val license = TextView(this).apply {
            text = getString(R.string.license)
            setTextColor(0xFF0A84FF.toInt())
            textSize = 15f
        }
        row.addView(license)
        return row
    }

    private fun divider(): View {
        val view = View(this)
        view.setBackgroundColor(ContextCompat.getColor(this, R.color.divider))
        view.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            1
        )
        return view
    }

    private fun showLicense() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.license)
            .setMessage(R.string.license_apache)
            .setPositiveButton(R.string.ok, null)
            .show()
    }

    private fun dp(value: Float): Int =
        (value * resources.displayMetrics.density).toInt()
}
