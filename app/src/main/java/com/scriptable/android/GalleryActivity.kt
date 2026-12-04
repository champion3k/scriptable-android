package com.scriptable.android

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.scriptable.android.data.ScriptStore

class GalleryActivity : AppCompatActivity() {

    private data class GalleryCard(
        val title: String,
        val caption: String,
        val value: String,
        val subtitle: String,
        val color: Int,
        val textColor: Int,
        val asset: String
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_gallery)
        findViewById<ImageButton>(R.id.back_button).setOnClickListener { finish() }

        val container = findViewById<LinearLayout>(R.id.gallery_container)
        addSection(container, "Interactive widgets", listOf(
            GalleryCard("Game night", "GAME NIGHT", "12 : 9", "Alex · Sam", 0xFF0B1B3A.toInt(), Color.WHITE, "game_night.js"),
            GalleryCard("Lemon chickpeas", "DINNER", "Lemon chickpeas", "Pantry / 20 min", 0xFFFF8C1A.toInt(), Color.BLACK, "lemon_chickpeas.js")
        ))
        addSection(container, "Daily rituals", listOf(
            GalleryCard("Daily Water Tracker", "DAILY WATER", "2.0 L", "of 3 L goal", 0xFF0A4FA3.toInt(), Color.WHITE, "water.js"),
            GalleryCard("Espresso", "ESPRESSO", "18 → 45 g", "Target 25–30 sec", 0xFF3A2A1A.toInt(), Color.WHITE, "espresso.js")
        ))
        addSection(container, "At a glance", listOf(
            GalleryCard("London & Tokyo", "AT A GLANCE", "16:28 · 01:28", "London · Tokyo", 0xFF1C1C1E.toInt(), Color.WHITE, "clocks.js"),
            GalleryCard("Week 46", "2026 · WEEK 46", "8", "weeks to go", 0xFF1C1C1E.toInt(), Color.WHITE, "week.js"),
            GalleryCard("Next birthday", "NEXT BIRTHDAY", "18", "days · Sam", 0xFF3A1E35.toInt(), Color.WHITE, "birthday.js")
        ))
        addSection(container, "Weather & outdoors", listOf(
            GalleryCard("UV Index", "UV INDEX", "5.2", "Copenhagen · sample", 0xFFFFB800.toInt(), Color.BLACK, "uv.js"),
            GalleryCard("Pollen", "POLLEN", "42", "Copenhagen · grass", 0xFF1F7A5A.toInt(), Color.WHITE, "pollen.js")
        ))
        addSection(container, "Plan and track", listOf(
            GalleryCard("Activity Log", "ACTIVITY LOG", "Last 28 days", "Read · Walk · Make", 0xFF1C1C1E.toInt(), Color.WHITE, "activity.js"),
            GalleryCard("Out the door", "OUT THE DOOR", "2 of 5", "Keys · Wallet · Bottle", 0xFF0B3A5A.toInt(), Color.WHITE, "outdoor.js")
        ))
    }

    private fun addSection(container: LinearLayout, title: String, cards: List<GalleryCard>) {
        val header = TextView(this).apply {
            text = title
            setTextColor(Color.WHITE)
            textSize = 24f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(dp(20f), dp(26f), dp(20f), dp(12f))
        }
        container.addView(header)

        val scroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(20f), 0, dp(8f), 0)
        }
        cards.forEach { card -> row.addView(buildCard(card)) }
        scroll.addView(row)
        container.addView(scroll)
    }

    private fun buildCard(card: GalleryCard): View {
        val view = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(dp(220f), dp(140f)).apply {
                marginEnd = dp(12f)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(card.color)
                cornerRadius = dp(20f).toFloat()
            }
            setPadding(dp(14f), dp(14f), dp(14f), dp(14f))
            isClickable = true
            setOnClickListener { createScript(card) }
        }

        val caption = TextView(this).apply {
            text = card.caption
            setTextColor(withAlpha(card.textColor, 0.72f))
            textSize = 10f
            isSingleLine = true
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        view.addView(caption)
        view.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(1, 0, 1f)
        })

        val value = TextView(this).apply {
            text = card.value
            setTextColor(card.textColor)
            textSize = 22f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        view.addView(value)

        val subtitle = TextView(this).apply {
            text = card.subtitle
            setTextColor(withAlpha(card.textColor, 0.7f))
            textSize = 11f
            isSingleLine = true
            ellipsize = android.text.TextUtils.TruncateAt.END
            setPadding(0, dp(4f), 0, 0)
        }
        view.addView(subtitle)
        return view
    }

    private fun createScript(card: GalleryCard) {
        val code = try {
            assets.open("gallery/" + card.asset).bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (_: Throwable) {
            Toast.makeText(this, R.string.no_scripts, Toast.LENGTH_SHORT).show()
            return
        }
        val script = ScriptStore.create(this, card.title, code)
        startActivity(
            Intent(this, EditorActivity::class.java)
                .putExtra(EditorActivity.EXTRA_SCRIPT_ID, script.id)
        )
    }

    private fun withAlpha(color: Int, alpha: Float): Int {
        val a = (Color.alpha(color) * alpha).toInt().coerceIn(0, 255)
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
    }

    private fun dp(value: Float): Int =
        (value * resources.displayMetrics.density).toInt()
}
