package com.scriptable.android

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.scriptable.android.data.ScriptStore
import com.scriptable.android.data.WidgetStore
import com.scriptable.android.widget.WidgetUpdate

class WidgetClickActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appWidgetId = intent.getIntExtra(
            WidgetUpdate.EXTRA_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }

        val url = WidgetStore.lastUrl(this, appWidgetId)
        if (!url.isNullOrBlank() && url != "null") {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            } catch (_: Throwable) {
                startActivity(Intent(this, MainActivity::class.java))
            }
            finish()
            return
        }

        val config = WidgetStore.get(this, appWidgetId)
        if (config != null && ScriptStore.get(this, config.scriptId) != null) {
            startActivity(
                Intent(this, PreviewActivity::class.java)
                    .putExtra(PreviewActivity.EXTRA_SCRIPT_ID, config.scriptId)
                    .putExtra(PreviewActivity.EXTRA_PARAMETER, config.parameter)
            )
        } else {
            startActivity(
                Intent(this, WidgetConfigActivity::class.java)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            )
        }
        finish()
    }
}
