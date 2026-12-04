package com.scriptable.android.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.widget.RemoteViews
import com.scriptable.android.R
import com.scriptable.android.WidgetClickActivity
import com.scriptable.android.data.ScriptStore
import com.scriptable.android.data.WidgetStore
import com.scriptable.android.engine.RunRequest
import com.scriptable.android.engine.RunResult
import com.scriptable.android.engine.ScriptEngine
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

object WidgetUpdate {
    const val ACTION_REFRESH = "com.scriptable.android.action.REFRESH_WIDGET"
    const val EXTRA_ID = "appWidgetId"
    private const val DEFAULT_REFRESH_MS = 30 * 60 * 1000L
    // RemoteViews transfers the bitmap through a Binder transaction. Keep the
    // bitmap small enough for the ~1 MB transaction limit on high-density phones.
    private const val MAX_BITMAP_PIXELS = 180_000

    fun render(context: Context, appWidgetId: Int, done: (() -> Unit)? = null) {
        val app = context.applicationContext
        Thread {
            try {
                renderNow(app, appWidgetId)
            } catch (t: Throwable) {
                showError(app, appWidgetId, "Ошибка: " + (t.message ?: t.toString()))
            } finally {
                done?.invoke()
            }
        }.start()
    }

    fun renderNow(context: Context, appWidgetId: Int) {
        val manager = AppWidgetManager.getInstance(context)
        val options = manager.getAppWidgetOptions(appWidgetId)
        val dimensions = dimensions(context, options)
        val density = context.resources.displayMetrics.density
        val renderDensity = renderScale(dimensions.first, dimensions.second, density)
        val widthPx = (dimensions.first * renderDensity).roundToInt().coerceIn(80, 2400)
        val heightPx = (dimensions.second * renderDensity).roundToInt().coerceIn(80, 2400)
        val family = familyFor(dimensions.first, dimensions.second)

        val config = WidgetStore.get(context, appWidgetId)
        if (config == null) {
            WidgetStore.setLastUrl(context, appWidgetId, null)
            showPlaceholder(context, appWidgetId, widthPx, heightPx, "Настройте виджет\nВыберите скрипт в настройках виджета", renderDensity)
            return
        }
        val script = ScriptStore.get(context, config.scriptId)
        if (script == null) {
            WidgetStore.setLastUrl(context, appWidgetId, null)
            showPlaceholder(context, appWidgetId, widthPx, heightPx, "Скрипт не найден\nВозможно, он был удалён", renderDensity)
            return
        }

        var result: RunResult? = null
        val latch = CountDownLatch(1)
        ScriptEngine.run(
            context,
            RunRequest(
                scriptName = script.name,
                code = script.code,
                parameter = config.parameter,
                family = family,
                runsInApp = false,
                familyLocked = true,
                filesDir = context.filesDir.path
            )
        ) { value ->
            result = value
            latch.countDown()
        }

        val finished = try {
            latch.await(25, TimeUnit.SECONDS)
        } catch (e: InterruptedException) {
            false
        }
        val runResult = result
        if (!finished || runResult == null) {
            showError(context, appWidgetId, "Скрипт не ответил вовремя")
            return
        }
        if (!runResult.ok || runResult.widget == null) {
            WidgetStore.setLastUrl(context, appWidgetId, null)
            showError(context, appWidgetId, runResult.error ?: "Скрипт завершился с ошибкой")
            return
        }

        val bitmap = try {
            WidgetRenderer(renderDensity).render(runResult.widget, widthPx, heightPx)
        } catch (t: Throwable) {
            showError(context, appWidgetId, "Ошибка отрисовки: " + (t.message ?: t.toString()))
            return
        }

        val views = RemoteViews(context.packageName, R.layout.widget_image)
        views.setImageViewBitmap(R.id.widget_image, bitmap)
        views.setOnClickPendingIntent(R.id.widget_image, clickIntent(context, appWidgetId))
        manager.updateAppWidget(appWidgetId, views)

        WidgetStore.setLastUrl(
            context,
            appWidgetId,
            if (runResult.widget.isNull("url")) null
            else runResult.widget.optString("url", "").takeIf { it.isNotBlank() && it != "null" }
        )
        scheduleRefresh(context, appWidgetId, runResult.refreshAfterDate)
    }

    fun showError(context: Context, appWidgetId: Int, message: String) {
        val manager = AppWidgetManager.getInstance(context)
        val options = manager.getAppWidgetOptions(appWidgetId)
        val dimensions = dimensions(context, options)
        val density = context.resources.displayMetrics.density
        val renderDensity = renderScale(dimensions.first, dimensions.second, density)
        val widthPx = (dimensions.first * renderDensity).roundToInt().coerceIn(80, 2400)
        val heightPx = (dimensions.second * renderDensity).roundToInt().coerceIn(80, 2400)
        showPlaceholder(context, appWidgetId, widthPx, heightPx, message, renderDensity)
    }

    private fun showPlaceholder(
        context: Context,
        appWidgetId: Int,
        widthPx: Int,
        heightPx: Int,
        message: String,
        density: Float = context.resources.displayMetrics.density
    ) {
        val manager = AppWidgetManager.getInstance(context)
        val bitmap = textBitmap(message, widthPx, heightPx, density, Color.parseColor("#FFFF9F0A"))
        val views = RemoteViews(context.packageName, R.layout.widget_image)
        views.setImageViewBitmap(R.id.widget_image, bitmap)
        views.setOnClickPendingIntent(R.id.widget_image, clickIntent(context, appWidgetId))
        manager.updateAppWidget(appWidgetId, views)
    }

    private fun textBitmap(
        message: String,
        widthPx: Int,
        heightPx: Int,
        density: Float,
        textColor: Int
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(max(1, widthPx), max(1, heightPx), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.parseColor("#FF1C1C1E"))
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)
        paint.color = textColor
        paint.textSize = 12f * density
        val padding = (14f * density).roundToInt()
        val layout = StaticLayout.Builder
            .obtain(message, 0, message.length, paint, max(1, widthPx - padding * 2))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.15f)
            .setMaxLines(8)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
        canvas.save()
        canvas.translate(padding.toFloat(), padding.toFloat())
        layout.draw(canvas)
        canvas.restore()
        return bitmap
    }

    private fun clickIntent(context: Context, appWidgetId: Int): PendingIntent {
        val intent = Intent(context, WidgetClickActivity::class.java)
            .putExtra(EXTRA_ID, appWidgetId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            context,
            appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun dimensions(context: Context, options: Bundle?): Pair<Int, Int> {
        val display = context.resources.configuration
        val screenW = if (display.screenWidthDp > 0) display.screenWidthDp else 400
        val screenH = if (display.screenHeightDp > 0) display.screenHeightDp else 800
        fun value(key: String): Int = options?.getInt(key, 0) ?: 0
        var width = value(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val maxWidth = value(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)
        var height = value(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
        val minHeight = value(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
        if (width <= 0) width = if (maxWidth > 0) maxWidth else 250
        if (height <= 0) height = if (minHeight > 0) minHeight else 120
        // The launcher reports the lower bound of the width and the upper bound
        // of the height for the current cell span. The widget is rendered for
        // that box and scaled by the launcher if the user resizes it.
        width = width.coerceIn(100, screenW)
        height = height.coerceIn(100, screenH)
        return width to height
    }

    fun familyFor(widthDp: Int, heightDp: Int): String = when {
        widthDp < 220 -> "small"
        heightDp < 220 -> "medium"
        else -> "large"
    }

    private fun renderScale(widthDp: Int, heightDp: Int, density: Float): Float {
        val area = widthDp.toDouble().coerceAtLeast(1.0) * heightDp.toDouble().coerceAtLeast(1.0)
        if (area <= 1.0) return density
        val maxScale = sqrt(MAX_BITMAP_PIXELS / area).toFloat()
        return min(density, maxScale).coerceAtLeast(1f)
    }

    private fun scheduleRefresh(context: Context, appWidgetId: Int, refreshAt: Long?) {
        val now = System.currentTimeMillis()
        var trigger = refreshAt ?: (now + DEFAULT_REFRESH_MS)
        if (trigger < now + 30_000L) trigger = now + DEFAULT_REFRESH_MS
        trigger = min(trigger, now + 24 * 60 * 60 * 1000L)

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = alarmIntent(context, appWidgetId)
        try {
            val canExact = Build.VERSION.SDK_INT < 31 || alarmManager.canScheduleExactAlarms()
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pendingIntent)
            }
        } catch (t: Throwable) {
            try {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pendingIntent)
            } catch (_: Throwable) {
            }
        }
    }

    fun cancelRefresh(context: Context, appWidgetId: Int) {
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            alarmManager.cancel(alarmIntent(context, appWidgetId))
        } catch (_: Throwable) {
        }
    }

    private fun alarmIntent(context: Context, appWidgetId: Int): PendingIntent {
        val intent = Intent(context, ScheduleWidgetProvider::class.java)
            .setAction(ACTION_REFRESH)
            .setData(Uri.parse("scriptable://widget/$appWidgetId"))
            .putExtra(EXTRA_ID, appWidgetId)
        return PendingIntent.getBroadcast(
            context,
            appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
