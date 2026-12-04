package com.scriptable.android.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.scriptable.android.data.WidgetStore

class ScheduleWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        updateWidgets(context, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        WidgetUpdate.render(context, appWidgetId)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            WidgetStore.remove(context, id)
            WidgetUpdate.cancelRefresh(context, id)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == WidgetUpdate.ACTION_REFRESH) {
            val id = intent.getIntExtra(WidgetUpdate.EXTRA_ID, -1)
            if (id != -1) {
                val pending = goAsync()
                val app = context.applicationContext
                Thread {
                    try {
                        WidgetUpdate.renderNow(app, id)
                    } finally {
                        pending.finish()
                    }
                }.start()
                return
            }
        }
        super.onReceive(context, intent)
    }

    private fun updateWidgets(context: Context, ids: IntArray) {
        if (ids.isEmpty()) return
        val pending = goAsync()
        val app = context.applicationContext
        Thread {
            try {
                for (id in ids) {
                    try {
                        WidgetUpdate.renderNow(app, id)
                    } catch (_: Throwable) {
                    }
                }
            } finally {
                pending.finish()
            }
        }.start()
    }
}
