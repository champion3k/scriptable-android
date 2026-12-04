package com.scriptable.android

import android.content.Intent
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
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.scriptable.android.data.ScriptStore
import org.json.JSONArray

class LibraryActivity : AppCompatActivity() {

    private lateinit var countView: TextView
    private lateinit var foldersContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ScriptStore.seed(this)
        setContentView(R.layout.activity_library)
        countView = findViewById(R.id.all_scripts_count)
        foldersContainer = findViewById(R.id.folders_container)

        findViewById<android.view.View>(R.id.all_scripts_row).setOnClickListener {
            if (isTaskRoot) {
                startActivity(Intent(this, MainActivity::class.java))
            } else {
                finish()
            }
        }
        findViewById<android.view.View>(R.id.gallery_row).setOnClickListener {
            startActivity(Intent(this, GalleryActivity::class.java))
        }
        findViewById<ImageButton>(R.id.folder_button).setOnClickListener {
            startActivity(Intent(this, NewFolderActivity::class.java))
        }
        findViewById<TextView>(R.id.edit_button).setOnClickListener {
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.library_edit)
                .setMessage(R.string.library_edit_hint)
                .setPositiveButton(R.string.ok, null)
                .show()
        }
    }

    override fun onResume() {
        super.onResume()
        countView.text = ScriptStore.all(this).size.toString()
        renderFolders()
    }

    private fun renderFolders() {
        foldersContainer.removeAllViews()
        val prefs = getSharedPreferences("library", MODE_PRIVATE)
        val raw = prefs.getString("folders", "[]") ?: "[]"
        val names = try {
            val array = JSONArray(raw)
            (0 until array.length()).map { array.optString(it) }.filter { it.isNotBlank() }
        } catch (_: Throwable) {
            emptyList()
        }
        if (names.isEmpty()) return

        val group = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(ContextCompat.getColor(this@LibraryActivity, R.color.surface))
                cornerRadius = dp(22f).toFloat()
            }
            clipToOutline = true
        }
        names.forEachIndexed { index, name ->
            if (index > 0) {
                val divider = View(this)
                divider.setBackgroundColor(ContextCompat.getColor(this, R.color.divider))
                val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1)
                params.marginStart = dp(56f)
                params.marginEnd = dp(14f)
                divider.layoutParams = params
                group.addView(divider)
            }
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(58f))
                setPadding(dp(16f), 0, dp(14f), 0)
                isClickable = true
                setOnClickListener {
                    Toast.makeText(this@LibraryActivity, R.string.folder_empty, Toast.LENGTH_SHORT).show()
                }
            }
            val icon = ImageView(this).apply {
                setImageResource(R.drawable.ic_folder)
            }
            row.addView(icon, LinearLayout.LayoutParams(dp(26f), dp(26f)))
            val title = TextView(this).apply {
                text = name
                setTextColor(ContextCompat.getColor(this@LibraryActivity, R.color.text_primary))
                textSize = 17f
                isSingleLine = true
                ellipsize = android.text.TextUtils.TruncateAt.END
            }
            val titleParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            titleParams.marginStart = dp(14f)
            row.addView(title, titleParams)
            val chevron = ImageView(this).apply {
                setImageResource(R.drawable.ic_chevron)
                setColorFilter(ContextCompat.getColor(this@LibraryActivity, R.color.text_secondary))
            }
            row.addView(chevron, LinearLayout.LayoutParams(dp(18f), dp(18f)))
            group.addView(row)
        }
        foldersContainer.addView(group)
    }

    private fun dp(value: Float): Int = (value * resources.displayMetrics.density).toInt()

}
