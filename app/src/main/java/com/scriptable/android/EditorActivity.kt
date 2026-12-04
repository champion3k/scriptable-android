package com.scriptable.android

import android.content.Intent
import android.os.Bundle
import android.widget.EditText
import android.widget.ImageButton
import android.widget.PopupMenu
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.scriptable.android.data.ScriptItem
import com.scriptable.android.data.ScriptStore

class EditorActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_SCRIPT_ID = "scriptId"
    }

    private lateinit var script: ScriptItem
    private lateinit var codeEditor: CodeEditText
    private lateinit var titleView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getStringExtra(EXTRA_SCRIPT_ID)
        val loaded = if (id != null) ScriptStore.get(this, id) else null
        if (loaded == null) {
            finish()
            return
        }
        script = loaded
        setContentView(R.layout.activity_editor)

        codeEditor = findViewById(R.id.code_editor)
        titleView = findViewById(R.id.editor_title)
        titleView.text = script.name
        codeEditor.setText(script.code)
        applyEditorSettings()

        findViewById<ImageButton>(R.id.back_button).setOnClickListener { saveAndFinish() }
        findViewById<ImageButton>(R.id.script_menu).setOnClickListener { showScriptMenu(it) }
        titleView.setOnClickListener { rename() }
        findViewById<ImageButton>(R.id.settings_tool).setOnClickListener {
            save()
            startActivity(Intent(this, EditorSettingsActivity::class.java))
        }
        findViewById<ImageButton>(R.id.run_tool).setOnClickListener { runPreview() }
        findViewById<ImageButton>(R.id.share_tool).setOnClickListener { shareScript() }
        findViewById<ImageButton>(R.id.search_tool).setOnClickListener { findInCode() }
        findViewById<ImageButton>(R.id.logs_tool).setOnClickListener { showLogsHint() }
        findViewById<android.view.View>(R.id.log_search_row).setOnClickListener { showLogsHint() }
        findViewById<TextView>(R.id.log_search).setOnClickListener { showLogsHint() }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                saveAndFinish()
            }
        })
    }

    override fun onResume() {
        super.onResume()
        if (this::script.isInitialized) applyEditorSettings()
    }

    override fun onPause() {
        save()
        super.onPause()
    }

    private fun applyEditorSettings() {
        val prefs = getSharedPreferences(SettingsActivity.PREFS, MODE_PRIVATE)
        codeEditor.textSize = prefs.getInt(SettingsActivity.KEY_EDITOR_SIZE, 14).toFloat()
        codeEditor.typeface = when (prefs.getString(SettingsActivity.KEY_EDITOR_FONT, "monospace")) {
            "sans" -> android.graphics.Typeface.SANS_SERIF
            "serif" -> android.graphics.Typeface.SERIF
            else -> android.graphics.Typeface.MONOSPACE
        }
        codeEditor.showLineNumbers = prefs.getBoolean(SettingsActivity.KEY_LINE_NUMBERS, true)
        codeEditor.softTabs = prefs.getBoolean(SettingsActivity.KEY_SOFT_TABS, true)
        codeEditor.tabWidth = prefs.getInt(SettingsActivity.KEY_TAB_WIDTH, 2)
        codeEditor.showInvisibleChars = prefs.getBoolean(SettingsActivity.KEY_INVISIBLE, false)
        val wrap = prefs.getBoolean(SettingsActivity.KEY_WRAP, true)
        codeEditor.setHorizontallyScrolling(!wrap)
        codeEditor.isSingleLine = false
    }

    private fun save() {
        if (!this::script.isInitialized) return
        val code = codeEditor.text.toString()
        if (code != script.code) {
            script.code = code
            ScriptStore.update(this, script)
        }
    }

    private fun saveAndFinish() {
        save()
        finish()
    }

    private fun runPreview() {
        save()
        startActivity(
            Intent(this, PreviewActivity::class.java)
                .putExtra(PreviewActivity.EXTRA_SCRIPT_ID, script.id)
        )
    }

    private fun showScriptMenu(anchor: android.view.View) {
        val popup = PopupMenu(this, anchor)
        popup.menu.add(0, 1, 0, getString(R.string.rename))
        popup.menu.add(0, 2, 1, getString(R.string.share_script))
        popup.menu.add(0, 3, 2, getString(R.string.duplicate))
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                1 -> rename()
                2 -> shareScript()
                3 -> duplicateScript()
            }
            true
        }
        popup.show()
    }

    private fun shareScript() {
        save()
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, script.name)
            putExtra(Intent.EXTRA_TEXT, script.code)
        }
        try {
            startActivity(Intent.createChooser(intent, getString(R.string.share_script)))
        } catch (_: Throwable) {
        }
    }

    private fun duplicateScript() {
        save()
        val copy = ScriptStore.duplicate(this, script.id) ?: return
        startActivity(
            Intent(this, EditorActivity::class.java)
                .putExtra(EXTRA_SCRIPT_ID, copy.id)
        )
        finish()
    }

    private fun findInCode() {
        val input = EditText(this)
        input.setHint(R.string.find_in_code)
        input.setPadding(dp(20), dp(8), dp(20), dp(8))
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.find_in_code)
            .setView(input)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.ok) { _, _ ->
                val query = input.text.toString()
                if (query.isEmpty()) return@setPositiveButton
                val source = codeEditor.text?.toString().orEmpty()
                var index = source.indexOf(query, codeEditor.selectionEnd.coerceAtLeast(0))
                if (index < 0) index = source.indexOf(query)
                if (index >= 0) {
                    codeEditor.requestFocus()
                    codeEditor.setSelection(index, index + query.length)
                } else {
                    Toast.makeText(this, R.string.not_found, Toast.LENGTH_SHORT).show()
                }
            }
            .show()
    }

    private fun showLogsHint() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.logs)
            .setMessage(R.string.logs_hint)
            .setPositiveButton(R.string.ok, null)
            .show()
    }

    private fun rename() {
        val input = EditText(this)
        input.setText(script.name)
        input.setSelection(input.text.length)
        input.setPadding(dp(20), dp(8), dp(20), dp(8))
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.rename_title)
            .setView(input)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.ok) { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) {
                    script.name = name
                    ScriptStore.rename(this, script.id, name)
                    titleView.text = name
                }
            }
            .show()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
