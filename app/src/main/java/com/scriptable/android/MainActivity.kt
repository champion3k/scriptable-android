package com.scriptable.android

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.PopupMenu
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.scriptable.android.data.ScriptItem
import com.scriptable.android.data.ScriptStore

class MainActivity : AppCompatActivity() {

    private lateinit var adapter: ScriptAdapter
    private lateinit var emptyState: TextView
    private lateinit var searchInput: EditText
    private var allScripts: List<ScriptItem> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ScriptStore.seed(this)
        setContentView(R.layout.activity_main)

        adapter = ScriptAdapter(
            onClick = { openScript(it) },
            onMenuClick = { item, anchor -> showMenu(item, anchor) }
        )

        val list = findViewById<RecyclerView>(R.id.script_list)
        list.layoutManager = GridLayoutManager(this, 2)
        list.adapter = adapter

        emptyState = findViewById(R.id.empty_state)
        searchInput = findViewById(R.id.search_input)
        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) = applyFilter()
        })

        findViewById<ImageButton>(R.id.back_button).setOnClickListener {
            startActivity(Intent(this, LibraryActivity::class.java))
        }
        findViewById<ImageButton>(R.id.settings_button).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        findViewById<ImageButton>(R.id.add_script).setOnClickListener { createScript() }
    }

    override fun onResume() {
        super.onResume()
        reload()
    }

    private fun reload() {
        allScripts = ScriptStore.all(this)
        applyFilter()
    }

    private fun applyFilter() {
        val query = searchInput.text?.toString()?.trim()?.lowercase().orEmpty()
        val visible = if (query.isEmpty()) {
            allScripts
        } else {
            allScripts.filter {
                it.name.lowercase().contains(query) || it.code.lowercase().contains(query)
            }
        }
        adapter.submit(visible)
        emptyState.text = if (query.isEmpty()) {
            getString(R.string.no_scripts)
        } else {
            getString(R.string.no_search_results)
        }
        emptyState.visibility = if (visible.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun openScript(script: ScriptItem) {
        val tapAction = getSharedPreferences(SettingsActivity.PREFS, MODE_PRIVATE)
            .getString(SettingsActivity.KEY_TAP_ACTION, SettingsActivity.TAP_PREVIEW)
        if (tapAction == SettingsActivity.TAP_PREVIEW) {
            startActivity(
                Intent(this, PreviewActivity::class.java)
                    .putExtra(PreviewActivity.EXTRA_SCRIPT_ID, script.id)
            )
        } else {
            startActivity(
                Intent(this, EditorActivity::class.java)
                    .putExtra(EditorActivity.EXTRA_SCRIPT_ID, script.id)
            )
        }
    }

    private fun createScript() {
        val script = ScriptStore.create(this, getString(R.string.new_script_name), ScriptStore.template(this))
        startActivity(
            Intent(this, EditorActivity::class.java)
                .putExtra(EditorActivity.EXTRA_SCRIPT_ID, script.id)
        )
    }

    private fun showMenu(script: ScriptItem, anchor: View) {
        val popup = PopupMenu(this, anchor)
        popup.menu.add(0, 0, 0, getString(R.string.edit_script))
        popup.menu.add(0, 1, 1, getString(R.string.preview))
        popup.menu.add(0, 2, 2, getString(R.string.rename))
        popup.menu.add(0, 3, 3, getString(R.string.duplicate))
        popup.menu.add(0, 4, 4, getString(R.string.delete))
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                0 -> {
                    startActivity(
                        Intent(this, EditorActivity::class.java)
                            .putExtra(EditorActivity.EXTRA_SCRIPT_ID, script.id)
                    )
                }
                1 -> {
                    startActivity(
                        Intent(this, PreviewActivity::class.java)
                            .putExtra(PreviewActivity.EXTRA_SCRIPT_ID, script.id)
                    )
                }
                2 -> renameScript(script)
                3 -> {
                    ScriptStore.duplicate(this, script.id)
                    reload()
                }
                4 -> deleteScript(script)
            }
            true
        }
        popup.show()
    }

    private fun renameScript(script: ScriptItem) {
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
                    ScriptStore.rename(this, script.id, name)
                    reload()
                }
            }
            .show()
    }

    private fun deleteScript(script: ScriptItem) {
        MaterialAlertDialogBuilder(this)
            .setMessage(getString(R.string.delete_confirm, script.name))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete_action) { _, _ ->
                ScriptStore.delete(this, script.id)
                reload()
            }
            .show()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
