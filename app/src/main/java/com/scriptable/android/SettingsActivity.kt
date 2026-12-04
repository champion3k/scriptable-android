package com.scriptable.android

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.core.content.ContextCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class SettingsActivity : AppCompatActivity() {

    companion object {
        const val PREFS = "scriptable_settings"
        const val KEY_TAP_ACTION = "tap_action"
        const val KEY_EDITOR_SIZE = "editor_font_size"
        const val KEY_EDITOR_FONT = "editor_font"
        const val KEY_LINE_NUMBERS = "editor_line_numbers"
        const val KEY_SOFT_TABS = "editor_soft_tabs"
        const val KEY_TAB_WIDTH = "editor_tab_width"
        const val KEY_WRAP = "editor_wrap"
        const val KEY_INVISIBLE = "editor_invisible"
        const val KEY_THEME_MODE = "theme_mode"
        const val TAP_EDITOR = "editor"
        const val TAP_PREVIEW = "preview"
    }

    private lateinit var container: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        container = findViewById(R.id.settings_container)
        findViewById<ImageButton>(R.id.close_button).setOnClickListener { finish() }
        buildSettings()
    }

    private fun buildSettings() {
        container.removeAllViews()

        addGroup(
            listOf(
                row(
                    title = getString(R.string.row_documentation),
                    iconRes = R.drawable.ic_book,
                    iconColor = 0xFF0A84FF.toInt()
                ) { openUrl(getString(R.string.docs_url)) }
            ),
            topMargin = 14
        )

        addGroup(
            listOf(
                row(
                    title = getString(R.string.row_tip_jar),
                    iconRes = R.drawable.ic_heart,
                    iconColor = 0xFFFF3B30.toInt()
                ) { showMessage(R.string.tip_jar_title, R.string.tip_jar_text) }
            ),
            topMargin = 10
        )

        addSection(R.string.section_appearance)
        addGroup(
            listOf(
                row(
                    title = getString(R.string.row_theme),
                    iconRes = R.drawable.ic_brush,
                    iconColor = 0xFFAF52DE.toInt(),
                    value = themeLabel()
                ) { chooseTheme() },
                row(
                    title = getString(R.string.row_language),
                    iconRes = R.drawable.ic_globe,
                    iconColor = 0xFF32ADE6.toInt(),
                    value = languageLabel()
                ) { chooseLanguage() },
                row(
                    title = getString(R.string.row_tap_action),
                    iconRes = R.drawable.ic_grid,
                    iconColor = 0xFF0A84FF.toInt(),
                    value = if (tapAction() == TAP_PREVIEW) getString(R.string.value_tap_run)
                    else getString(R.string.tap_editor)
                ) { chooseTapAction() },
                row(
                    title = getString(R.string.row_editor),
                    iconText = "A|",
                    iconColor = 0xFF5E5CE6.toInt()
                ) { startActivity(Intent(this, EditorSettingsActivity::class.java)) }
            )
        )

        addSection(R.string.section_scripting)
        addGroup(
            listOf(
                row(
                    title = getString(R.string.row_quick_actions),
                    iconRes = R.drawable.ic_bolt,
                    iconColor = 0xFFFF9F0A.toInt()
                ) { startActivity(Intent(this, QuickActionsActivity::class.java)) },
                row(
                    title = getString(R.string.row_file_bookmarks),
                    iconRes = R.drawable.ic_bookmark,
                    iconColor = 0xFF30D158.toInt()
                ) { startActivity(Intent(this, FileBookmarksActivity::class.java)) }
            )
        )

        addSection(R.string.section_help)
        addGroup(
            listOf(
                row(
                    title = getString(R.string.row_contact),
                    iconRes = R.drawable.ic_mail,
                    iconColor = 0xFF32ADE6.toInt(),
                    value = getString(R.string.settings_contact_email),
                    chevron = false
                ) { sendEmail() },
                row(
                    title = getString(R.string.row_online_docs),
                    iconRes = R.drawable.ic_globe,
                    iconColor = 0xFF0A84FF.toInt()
                ) { openUrl(getString(R.string.docs_url)) },
                row(
                    title = getString(R.string.row_forum),
                    iconRes = R.drawable.ic_chat,
                    iconColor = 0xFFBF5AF2.toInt()
                ) { openUrl(getString(R.string.forum_url)) }
            )
        )

        addSection(R.string.section_about)
        addGroup(
            listOf(
                row(
                    title = getString(R.string.row_whats_new),
                    iconRes = R.drawable.ic_sparkles,
                    iconColor = 0xFFFFD60A.toInt()
                ) { showMessage(R.string.whats_new_title, R.string.whats_new_text) },
                row(
                    title = getString(R.string.row_about),
                    iconRes = R.drawable.ic_info,
                    iconColor = 0xFF5E5CE6.toInt()
                ) { startActivity(Intent(this, AboutActivity::class.java)) },
                row(
                    title = getString(R.string.row_privacy),
                    iconRes = R.drawable.ic_lock,
                    iconColor = 0xFF32ADE6.toInt()
                ) { showMessage(R.string.privacy_title, R.string.privacy_text) },
                row(
                    title = getString(R.string.row_licenses),
                    iconRes = R.drawable.ic_doc,
                    iconColor = 0xFFFF9F0A.toInt()
                ) { startActivity(Intent(this, LicensesActivity::class.java)) }
            )
        )
    }

    private data class SettingsRow(
        val title: String,
        val iconRes: Int? = null,
        val iconText: String? = null,
        val iconColor: Int,
        val value: String? = null,
        val chevron: Boolean = true,
        val action: () -> Unit
    )

    private fun row(
        title: String,
        iconRes: Int? = null,
        iconText: String? = null,
        iconColor: Int,
        value: String? = null,
        chevron: Boolean = true,
        action: () -> Unit
    ) = SettingsRow(title, iconRes, iconText, iconColor, value, chevron, action)

    private fun addSection(titleRes: Int) {
        val title = TextView(this).apply {
            text = getString(titleRes)
            setTextColor(ContextCompat.getColor(this@SettingsActivity, R.color.text_secondary))
            textSize = 17f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, dp(28f), 0, dp(10f))
        }
        container.addView(title)
    }

    private fun addGroup(rows: List<SettingsRow>, topMargin: Int = 0) {
        val group = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(ContextCompat.getColor(this@SettingsActivity, R.color.settings_group), 22f)
            clipToOutline = true
        }
        rows.forEachIndexed { index, settingsRow ->
            if (index > 0) group.addView(divider())
            group.addView(buildRow(settingsRow))
        }
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        params.topMargin = dp(topMargin.toFloat())
        params.bottomMargin = dp(18f)
        container.addView(group, params)
    }

    private fun buildRow(item: SettingsRow): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(58f)
            )
            setPadding(dp(12f), 0, dp(12f), 0)
            isClickable = true
            isFocusable = true
            foreground = RippleDrawable(
                ColorStateList.valueOf(0x1AFFFFFF),
                null,
                null
            )
            setOnClickListener { item.action() }
        }

        val iconParams = LinearLayout.LayoutParams(dp(36f), dp(36f))
        if (item.iconText != null) {
            val icon = TextView(this).apply {
                text = item.iconText
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                textSize = 13f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                background = rounded(item.iconColor, 10f)
            }
            row.addView(icon, iconParams)
        } else {
            val icon = ImageView(this).apply {
                setImageResource(item.iconRes ?: R.drawable.ic_code)
                setColorFilter(Color.WHITE)
                background = rounded(item.iconColor, 10f)
                setPadding(dp(8f), dp(8f), dp(8f), dp(8f))
            }
            row.addView(icon, iconParams)
        }

        val title = TextView(this).apply {
            text = item.title
            setTextColor(ContextCompat.getColor(this@SettingsActivity, R.color.text_primary))
            textSize = 17f
            isSingleLine = true
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        val titleParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        titleParams.marginStart = dp(14f)
        row.addView(title, titleParams)

        item.value?.let { value ->
            val valueView = TextView(this).apply {
                text = value
                setTextColor(ContextCompat.getColor(this@SettingsActivity, R.color.text_secondary))
                textSize = 15f
                isSingleLine = true
                ellipsize = android.text.TextUtils.TruncateAt.END
            }
            val valueParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            valueParams.marginStart = dp(8f)
            row.addView(valueView, valueParams)
        }

        if (item.chevron) {
            val chevron = ImageView(this).apply {
                setImageResource(R.drawable.ic_chevron)
                setColorFilter(ContextCompat.getColor(this@SettingsActivity, R.color.text_secondary))
            }
            val chevronParams = LinearLayout.LayoutParams(dp(18f), dp(18f))
            chevronParams.marginStart = dp(8f)
            row.addView(chevron, chevronParams)
        }
        return row
    }

    private fun divider(): View {
        val view = View(this)
        view.setBackgroundColor(ContextCompat.getColor(this@SettingsActivity, R.color.divider))
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            1
        )
        params.marginStart = dp(62f)
        params.marginEnd = dp(12f)
        view.layoutParams = params
        return view
    }

    private fun chooseTapAction() {
        val options = arrayOf(
            getString(R.string.tap_editor),
            getString(R.string.tap_preview)
        )
        val current = if (tapAction() == TAP_PREVIEW) 1 else 0
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.row_tap_action)
            .setSingleChoiceItems(options, current) { dialog, which ->
                prefs().edit()
                    .putString(KEY_TAP_ACTION, if (which == 1) TAP_PREVIEW else TAP_EDITOR)
                    .apply()
                dialog.dismiss()
                App.applyTheme(which)
            }
            .show()
    }

    private fun chooseLanguage() {
        val options = arrayOf(
            getString(R.string.language_auto),
            getString(R.string.language_english),
            getString(R.string.language_russian)
        )
        val current = when {
            AppCompatDelegate.getApplicationLocales().toLanguageTags().startsWith("ru") -> 2
            AppCompatDelegate.getApplicationLocales().toLanguageTags().startsWith("en") -> 1
            else -> 0
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.language_title)
            .setSingleChoiceItems(options, current) { dialog, which ->
                val locales = when (which) {
                    1 -> LocaleListCompat.forLanguageTags("en")
                    2 -> LocaleListCompat.forLanguageTags("ru")
                    else -> LocaleListCompat.getEmptyLocaleList()
                }
                AppCompatDelegate.setApplicationLocales(locales)
                dialog.dismiss()
            }
            .show()
    }

    private fun languageLabel(): String {
        val tags = AppCompatDelegate.getApplicationLocales().toLanguageTags()
        return when {
            tags.startsWith("ru") -> getString(R.string.language_russian)
            tags.startsWith("en") -> getString(R.string.language_english)
            else -> getString(R.string.language_auto)
        }
    }

    private fun chooseTheme() {
        val options = arrayOf(
            getString(R.string.theme_auto),
            getString(R.string.theme_light),
            getString(R.string.theme_dark)
        )
        val current = prefs().getInt(KEY_THEME_MODE, 0)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.theme_title)
            .setSingleChoiceItems(options, current) { dialog, which ->
                prefs().edit().putInt(KEY_THEME_MODE, which).apply()
                dialog.dismiss()
                App.applyTheme(which)
            }
            .show()
    }

    private fun themeLabel(): String = when (prefs().getInt(KEY_THEME_MODE, 0)) {
        1 -> getString(R.string.theme_light)
        2 -> getString(R.string.theme_dark)
        else -> getString(R.string.theme_auto)
    }

    private fun chooseEditorSize() {
        val sizes = arrayOf("12", "13", "14", "15")
        val current = sizes.indexOf(editorSize().toString()).coerceAtLeast(0)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.editor_font_size)
            .setSingleChoiceItems(sizes, current) { dialog, which ->
                prefs().edit().putInt(KEY_EDITOR_SIZE, sizes[which].toInt()).apply()
                dialog.dismiss()
            }
            .show()
    }

    private fun showMessage(titleRes: Int, messageRes: Int) {
        MaterialAlertDialogBuilder(this)
            .setTitle(titleRes)
            .setMessage(messageRes)
            .setPositiveButton(R.string.ok, null)
            .show()
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Throwable) {
        }
    }

    private fun sendEmail() {
        try {
            startActivity(
                Intent(
                    Intent.ACTION_SENDTO,
                    Uri.parse("mailto:" + getString(R.string.settings_contact_email))
                )
            )
        } catch (_: Throwable) {
        }
    }

    private fun tapAction(): String =
        prefs().getString(KEY_TAP_ACTION, TAP_PREVIEW) ?: TAP_PREVIEW

    private fun editorSize(): Int = prefs().getInt(KEY_EDITOR_SIZE, 13)

    private fun prefs() = getSharedPreferences(PREFS, MODE_PRIVATE)

    private fun rounded(color: Int, radiusDp: Float): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(color)
            cornerRadius = dp(radiusDp).toFloat()
        }

    private fun dp(value: Float): Int =
        (value * resources.displayMetrics.density).toInt()
}
