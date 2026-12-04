package com.scriptable.android

import android.os.Bundle
import android.view.Gravity
import android.widget.EditText
import android.widget.GridLayout
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import org.json.JSONArray

class NewFolderActivity : AppCompatActivity() {

    companion object {
        private const val PREFS = "library"
        private const val KEY_FOLDERS = "folders"
    }

    private lateinit var nameInput: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_new_folder)
        nameInput = findViewById(R.id.name_input)

        findViewById<ImageButton>(R.id.close_button).setOnClickListener { finish() }
        findViewById<ImageButton>(R.id.check_button).setOnClickListener { saveFolder() }
        buildSymbols()
    }

    private fun buildSymbols() {
        val grid = findViewById<GridLayout>(R.id.symbols_grid)
        val symbols = listOf(
            "\u25C9", "\u25CE", "\u25CF", "\u25CB", "\u25CC",
            "\u25CD", "\u25D0", "\u25D1", "\u25A3", "\u25A4",
            "\u25A5", "\u25A6", "\u25A7", "\u25A8", "\u25A9",
            "\u25AA", "\u25AB", "\u25FC", "\u25FB", "\u25FE",
            "\u2B1B", "\u2B1C", "\u25C8", "\u25C7", "\u25C6"
        )
        for (symbol in symbols) {
            val cell = TextView(this).apply {
                text = symbol
                textSize = 20f
                gravity = Gravity.CENTER
                setTextColor(ContextCompat.getColor(this@NewFolderActivity, R.color.text_secondary))
                background = ContextCompat.getDrawable(this@NewFolderActivity, R.drawable.bg_panel)
            }
            val params = GridLayout.LayoutParams()
            params.width = dp(44f)
            params.height = dp(44f)
            params.setMargins(dp(4f), dp(4f), dp(4f), dp(4f))
            grid.addView(cell, params)
        }
    }

    private fun saveFolder() {
        val name = nameInput.text.toString().trim()
        if (name.isEmpty()) {
            Toast.makeText(this, R.string.folder_name, Toast.LENGTH_SHORT).show()
            return
        }
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        val raw = prefs.getString(KEY_FOLDERS, "[]") ?: "[]"
        val array = try {
            JSONArray(raw)
        } catch (_: Throwable) {
            JSONArray()
        }
        array.put(name)
        prefs.edit().putString(KEY_FOLDERS, array.toString()).apply()
        Toast.makeText(this, R.string.folder_created, Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun dp(value: Float): Int =
        (value * resources.displayMetrics.density).toInt()
}
