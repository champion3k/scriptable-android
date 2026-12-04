package com.scriptable.android

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import org.json.JSONArray

class FileBookmarksActivity : AppCompatActivity() {

    companion object {
        private const val PREFS = "file_bookmarks"
        private const val KEY_URIS = "uris"
    }

    private lateinit var emptyState: View
    private lateinit var container: LinearLayout

    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: Throwable) {
            }
            val uris = loadUris().toMutableList()
            if (!uris.contains(uri.toString())) uris.add(uri.toString())
            saveUris(uris)
            render()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_file_bookmarks)
        emptyState = findViewById(R.id.empty_state)
        container = findViewById(R.id.bookmarks_container)

        findViewById<ImageButton>(R.id.back_button).setOnClickListener { finish() }
        findViewById<ImageButton>(R.id.add_button).setOnClickListener { picker.launch(null) }
        findViewById<View>(R.id.add_link).setOnClickListener { picker.launch(null) }
        render()
    }

    private fun render() {
        val uris = loadUris()
        container.removeAllViews()
        emptyState.visibility = if (uris.isEmpty()) View.VISIBLE else View.GONE
        container.visibility = if (uris.isEmpty()) View.GONE else View.VISIBLE
        if (uris.isEmpty()) return

        val group = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(ContextCompat.getColor(this@FileBookmarksActivity, R.color.settings_group))
                cornerRadius = dp(22f).toFloat()
            }
            clipToOutline = true
        }
        uris.forEachIndexed { index, uri ->
            if (index > 0) group.addView(divider())
            group.addView(row(uri))
        }
        container.addView(group)
    }

    private fun row(uriText: String): View {
        val uri = Uri.parse(uriText)
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(58f)
            )
            setPadding(dp(12f), 0, dp(8f), 0)
        }

        val icon = ImageView(this).apply {
            setImageResource(R.drawable.ic_doc)
            setColorFilter(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(0xFF0A84FF.toInt())
                cornerRadius = dp(10f).toFloat()
            }
            setPadding(dp(8f), dp(8f), dp(8f), dp(8f))
        }
        row.addView(icon, LinearLayout.LayoutParams(dp(36f), dp(36f)))

        val name = TextView(this).apply {
            text = displayName(uri)
            setTextColor(ContextCompat.getColor(this@FileBookmarksActivity, R.color.text_primary))
            textSize = 17f
            isSingleLine = true
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        val nameParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        nameParams.marginStart = dp(14f)
        row.addView(name, nameParams)

        val remove = ImageButton(this).apply {
            setImageResource(R.drawable.ic_close)
            setColorFilter(ContextCompat.getColor(this@FileBookmarksActivity, R.color.text_secondary))
            background = null
            setPadding(dp(10f), dp(10f), dp(10f), dp(10f))
            contentDescription = getString(R.string.delete_action)
            setOnClickListener {
                val uris = loadUris().toMutableList()
                uris.remove(uriText)
                saveUris(uris)
                render()
            }
        }
        row.addView(remove, LinearLayout.LayoutParams(dp(40f), dp(40f)))
        return row
    }

    private fun displayName(uri: Uri): String {
        val raw = uri.lastPathSegment ?: uri.toString()
        val part = raw.substringAfterLast(':').substringAfterLast('/')
        return Uri.decode(part.ifBlank { raw })
    }

    private fun divider(): View {
        val view = View(this)
        view.setBackgroundColor(ContextCompat.getColor(this, R.color.divider))
        val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1)
        params.marginStart = dp(60f)
        params.marginEnd = dp(12f)
        view.layoutParams = params
        return view
    }

    private fun loadUris(): List<String> {
        val raw = getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_URIS, "[]") ?: "[]"
        return try {
            val array = JSONArray(raw)
            val result = ArrayList<String>()
            for (i in 0 until array.length()) result.add(array.optString(i))
            result
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun saveUris(uris: List<String>) {
        val array = JSONArray()
        uris.forEach { array.put(it) }
        getSharedPreferences(PREFS, MODE_PRIVATE)
            .edit()
            .putString(KEY_URIS, array.toString())
            .apply()
    }

    private fun dp(value: Float): Int =
        (value * resources.displayMetrics.density).toInt()
}
