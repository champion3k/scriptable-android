package com.scriptable.android

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class EditorSettingsActivity : AppCompatActivity() {

    private lateinit var container: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_editor_settings)
        container = findViewById(R.id.editor_settings_container)
        findViewById<ImageButton>(R.id.back_button).setOnClickListener { finish() }
        buildAll()
    }

    private fun buildAll() {
        container.removeAllViews()

        addGroup(
            listOf(
                fontRow(),
                stepperRow(
                    title = getString(R.string.editor_font_size),
                    value = fontSize().toString() + "pt",
                    initial = fontSize(),
                    min = 10,
                    max = 24,
                    onChange = { setInt(SettingsActivity.KEY_EDITOR_SIZE, it) }
                )
            )
        )

        addToggleGroup(R.string.editor_show_line_numbers, SettingsActivity.KEY_LINE_NUMBERS, true)
        addGroup(
            listOf(
                toggleRow(
                    getString(R.string.editor_soft_tabs),
                    getBoolean(SettingsActivity.KEY_SOFT_TABS, true)
                ) { setBoolean(SettingsActivity.KEY_SOFT_TABS, it) },
                stepperRow(
                    title = getString(R.string.editor_tab_width),
                    value = tabWidth().toString(),
                    initial = tabWidth(),
                    min = 1,
                    max = 8,
                    onChange = { setInt(SettingsActivity.KEY_TAB_WIDTH, it) }
                )
            )
        )
        addToggleGroup(R.string.editor_wrap_lines, SettingsActivity.KEY_WRAP, true)
        addToggleGroup(R.string.editor_invisible, SettingsActivity.KEY_INVISIBLE, false)

        container.addView(previewCard())
    }

    private fun addToggleGroup(titleRes: Int, key: String, default: Boolean) {
        addGroup(
            listOf(
                toggleRow(getString(titleRes), getBoolean(key, default)) {
                    setBoolean(key, it)
                }
            )
        )
    }

    private fun addGroup(rows: List<View>) {
        val group = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = gradient(ContextCompat.getColor(this@EditorSettingsActivity, R.color.settings_group), 22f)
            clipToOutline = true
        }
        rows.forEachIndexed { index, row ->
            if (index > 0) group.addView(divider())
            group.addView(row)
        }
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        params.bottomMargin = dp(18f)
        container.addView(group, params)
    }

    private fun fontRow(): View {
        val row = baseRow()
        row.addView(label(getString(R.string.editor_font)), labelParams())

        val value = TextView(this).apply {
            text = fontLabel()
            setTextColor(ContextCompat.getColor(this@EditorSettingsActivity, R.color.text_secondary))
            textSize = 15f
            isSingleLine = true
        }
        val valueParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        valueParams.marginStart = dp(8f)
        row.addView(value, valueParams)

        val chevron = ImageView(this).apply {
            setImageResource(R.drawable.ic_chevron)
            setColorFilter(ContextCompat.getColor(this@EditorSettingsActivity, R.color.text_secondary))
        }
        val chevronParams = LinearLayout.LayoutParams(dp(18f), dp(18f))
        chevronParams.marginStart = dp(8f)
        row.addView(chevron, chevronParams)
        row.setOnClickListener { chooseFont() }
        return row
    }

    private fun chooseFont() {
        val values = arrayOf("monospace", "sans", "serif")
        val labels = arrayOf(
            getString(R.string.editor_font_mono),
            getString(R.string.editor_font_sans),
            getString(R.string.editor_font_serif)
        )
        val current = values.indexOf(getStringPref(SettingsActivity.KEY_EDITOR_FONT, "monospace"))
            .coerceAtLeast(0)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.editor_font)
            .setSingleChoiceItems(labels, current) { dialog, which ->
                prefs().edit().putString(SettingsActivity.KEY_EDITOR_FONT, values[which]).apply()
                dialog.dismiss()
                buildAll()
            }
            .show()
    }

    private fun stepperRow(
        title: String,
        value: String,
        initial: Int,
        min: Int,
        max: Int,
        onChange: (Int) -> Unit
    ): View {
        val row = baseRow()
        row.addView(label(title), labelParams())

        val valueView = TextView(this).apply {
            text = value
            setTextColor(ContextCompat.getColor(this@EditorSettingsActivity, R.color.text_secondary))
            textSize = 15f
        }
        val valueParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        valueParams.marginStart = dp(8f)
        row.addView(valueView, valueParams)

        var current = initial
        val stepper = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = gradient(ContextCompat.getColor(this@EditorSettingsActivity, R.color.surface_high), 16f)
        }
        val minus = TextView(this).apply {
            text = "\u2212"
            setTextColor(Color.WHITE)
            textSize = 18f
            gravity = Gravity.CENTER
            isClickable = true
            setOnClickListener {
                if (current > min) {
                    current--
                    valueView.text = if (title.contains("Size")) "${current}pt" else current.toString()
                    onChange(current)
                }
            }
        }
        val plus = TextView(this).apply {
            text = "+"
            setTextColor(Color.WHITE)
            textSize = 18f
            gravity = Gravity.CENTER
            isClickable = true
            setOnClickListener {
                if (current < max) {
                    current++
                    valueView.text = if (title.contains("Size")) "${current}pt" else current.toString()
                    onChange(current)
                }
            }
        }
        val separator = View(this).apply {
            setBackgroundColor(0xFF5A5A64.toInt())
        }
        stepper.addView(minus, LinearLayout.LayoutParams(dp(34f), dp(32f)))
        stepper.addView(separator, LinearLayout.LayoutParams(1, dp(16f)))
        stepper.addView(plus, LinearLayout.LayoutParams(dp(34f), dp(32f)))

        val stepperParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        stepperParams.marginStart = dp(10f)
        row.addView(stepper, stepperParams)
        return row
    }

    private fun toggleRow(title: String, initial: Boolean, onChange: (Boolean) -> Unit): View {
        val row = baseRow()
        row.addView(label(title), labelParams())
        val switch = SwitchCompat(this).apply {
            isChecked = initial
            thumbTintList = ColorStateList.valueOf(Color.WHITE)
            trackTintList = ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf(0xFF30D158.toInt(), ContextCompat.getColor(this@EditorSettingsActivity, R.color.surface_high))
            )
            setOnCheckedChangeListener { _, checked -> onChange(checked) }
        }
        row.addView(switch)
        row.setOnClickListener { switch.toggle() }
        return row
    }

    private fun previewCard(): View {
        val text = SpannableStringBuilder()
        fun part(content: String, color: Int) {
            val start = text.length
            text.append(content)
            text.setSpan(
                ForegroundColorSpan(color),
                start,
                text.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
        val num = 0xFF7A7A80.toInt()
        val keyword = 0xFFFF375F.toInt()
        val string = 0xFFFF6B6B.toInt()
        val value = 0xFFE6C07B.toInt()
        val plain = 0xFFF2F2F7.toInt()

        part("1  ", num); part("let", keyword); part(" myVar = ", plain)
        part("\"Hello world!\"", string)
        part("\n2  ", num); part("if", keyword); part(" (myVar.match(", plain)
        part("/hello/i", string); part(") ==\n     ", plain)
        part("true", keyword); part(") {\n3    ", plain)
        part("let", keyword); part(" favNum = ", plain); part("42", value)

        val preview = TextView(this).apply {
            setText(text)
            textSize = 13f
            typeface = Typeface.MONOSPACE
            setLineSpacing(dp(3f).toFloat(), 1f)
            setPadding(dp(14f), dp(14f), dp(14f), dp(14f))
            background = gradient(0xFF1C1C1E.toInt(), 14f)
        }
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        params.topMargin = dp(6f)
        preview.layoutParams = params
        return preview
    }

    private fun baseRow(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(58f)
        )
        setPadding(dp(16f), 0, dp(12f), 0)
    }

    private fun label(text: String): TextView = TextView(this).apply {
        this.text = text
        setTextColor(ContextCompat.getColor(this@EditorSettingsActivity, R.color.text_primary))
        textSize = 17f
        isSingleLine = true
        ellipsize = android.text.TextUtils.TruncateAt.END
    }

    private fun labelParams(): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

    private fun divider(): View {
        val view = View(this)
        view.setBackgroundColor(ContextCompat.getColor(this@EditorSettingsActivity, R.color.divider))
        val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1)
        params.marginStart = dp(16f)
        params.marginEnd = dp(12f)
        view.layoutParams = params
        return view
    }

    private fun prefs() = getSharedPreferences(SettingsActivity.PREFS, MODE_PRIVATE)

    private fun fontSize(): Int = prefs().getInt(SettingsActivity.KEY_EDITOR_SIZE, 14)

    private fun tabWidth(): Int = prefs().getInt(SettingsActivity.KEY_TAB_WIDTH, 2)

    private fun getBoolean(key: String, default: Boolean): Boolean =
        prefs().getBoolean(key, default)

    private fun setBoolean(key: String, value: Boolean) {
        prefs().edit().putBoolean(key, value).apply()
    }

    private fun setInt(key: String, value: Int) {
        prefs().edit().putInt(key, value).apply()
    }

    private fun getStringPref(key: String, default: String): String =
        prefs().getString(key, default) ?: default

    private fun fontLabel(): String = when (getStringPref(SettingsActivity.KEY_EDITOR_FONT, "monospace")) {
        "sans" -> getString(R.string.editor_font_sans)
        "serif" -> getString(R.string.editor_font_serif)
        else -> getString(R.string.editor_font_mono)
    }

    private fun gradient(color: Int, radiusDp: Float): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(color)
            cornerRadius = dp(radiusDp).toFloat()
        }

    private fun dp(value: Float): Int =
        (value * resources.displayMetrics.density).toInt()
}
