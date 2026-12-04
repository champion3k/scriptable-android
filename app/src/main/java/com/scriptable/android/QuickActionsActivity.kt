package com.scriptable.android

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.scriptable.android.data.ScriptItem
import com.scriptable.android.data.ScriptStore

class QuickActionsActivity : AppCompatActivity() {

    companion object {
        const val PREFS = "quick_actions"
        const val KEY_IDS = "ids"
        private const val MAX_ACTIONS = 4
    }

    private lateinit var container: LinearLayout
    private var scripts: List<ScriptItem> = emptyList()
    private val selected = linkedSetOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_quick_actions)
        container = findViewById(R.id.quick_actions_container)
        findViewById<ImageButton>(R.id.back_button).setOnClickListener { finish() }

        scripts = ScriptStore.all(this)
        selected.addAll(
            getSharedPreferences(PREFS, MODE_PRIVATE)
                .getString(KEY_IDS, "")
                .orEmpty()
                .split(",")
                .filter { it.isNotBlank() }
        )
        selected.retainAll(scripts.map { it.id }.toSet())
        buildRows()
        updateShortcuts()
    }

    private fun buildRows() {
        container.removeAllViews()
        if (scripts.isEmpty()) {
            val empty = TextView(this).apply {
                text = getString(R.string.no_scripts)
                setTextColor(ContextCompat.getColor(this@QuickActionsActivity, R.color.text_secondary))
                textSize = 15f
                gravity = Gravity.CENTER
                setPadding(0, dp(30f), 0, dp(30f))
            }
            container.addView(empty)
            return
        }

        val group = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(ContextCompat.getColor(this@QuickActionsActivity, R.color.settings_group), 22f)
            clipToOutline = true
        }
        scripts.forEachIndexed { index, script ->
            if (index > 0) group.addView(divider())
            group.addView(buildRow(script))
        }
        container.addView(group)
    }

    private fun buildRow(script: ScriptItem): View {
        val isSelected = selected.contains(script.id)
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(58f)
            )
            setPadding(dp(12f), 0, dp(12f), 0)
            isClickable = true
            setOnClickListener { toggle(script) }
        }

        val badge = ImageView(this).apply {
            setImageResource(if (isSelected) R.drawable.ic_check else R.drawable.ic_add)
            setColorFilter(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFF30D158.toInt())
            }
            setPadding(dp(7f), dp(7f), dp(7f), dp(7f))
        }
        row.addView(badge, LinearLayout.LayoutParams(dp(28f), dp(28f)))

        val icon = ImageView(this).apply {
            setImageResource(ScriptVisuals.iconFor(script.name))
            setColorFilter(Color.WHITE)
            background = rounded(ScriptVisuals.colorFor(script.name), 10f)
            setPadding(dp(7f), dp(7f), dp(7f), dp(7f))
        }
        val iconParams = LinearLayout.LayoutParams(dp(36f), dp(36f))
        iconParams.marginStart = dp(12f)
        row.addView(icon, iconParams)

        val title = TextView(this).apply {
            text = script.name
            setTextColor(ContextCompat.getColor(this@QuickActionsActivity, R.color.text_primary))
            textSize = 17f
            isSingleLine = true
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        val titleParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        titleParams.marginStart = dp(14f)
        row.addView(title, titleParams)
        return row
    }

    private fun toggle(script: ScriptItem) {
        if (selected.contains(script.id)) {
            selected.remove(script.id)
        } else {
            if (selected.size >= MAX_ACTIONS) {
                Toast.makeText(this, R.string.quick_actions_limit, Toast.LENGTH_SHORT).show()
                return
            }
            selected.add(script.id)
        }
        getSharedPreferences(PREFS, MODE_PRIVATE)
            .edit()
            .putString(KEY_IDS, selected.joinToString(","))
            .apply()
        buildRows()
        updateShortcuts()
    }

    private fun updateShortcuts() {
        val max = ShortcutManagerCompat.getMaxShortcutCountPerActivity(this).coerceIn(0, MAX_ACTIONS)
        val byId = scripts.associateBy { it.id }
        val shortcuts = selected.mapNotNull { byId[it] }
            .take(max)
            .map { script ->
                val intent = Intent(this, PreviewActivity::class.java)
                    .setAction(Intent.ACTION_VIEW)
                    .putExtra(PreviewActivity.EXTRA_SCRIPT_ID, script.id)
                ShortcutInfoCompat.Builder(this, script.id)
                    .setShortLabel(script.name.take(10))
                    .setLongLabel(script.name)
                    .setIcon(IconCompat.createWithResource(this, R.drawable.shortcut_icon))
                    .setIntent(intent)
                    .build()
            }
        try {
            ShortcutManagerCompat.setDynamicShortcuts(this, shortcuts)
        } catch (_: Throwable) {
        }
    }

    private fun divider(): View {
        val view = View(this)
        view.setBackgroundColor(ContextCompat.getColor(this@QuickActionsActivity, R.color.divider))
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            1
        )
        params.marginStart = dp(52f)
        params.marginEnd = dp(12f)
        view.layoutParams = params
        return view
    }

    private fun rounded(color: Int, radiusDp: Float): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(color)
            cornerRadius = dp(radiusDp).toFloat()
        }

    private fun dp(value: Float): Int =
        (value * resources.displayMetrics.density).toInt()
}
