package hu.stepring

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.widget.RemoteViews
import kotlin.math.ceil

class StepWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val prefs = context.getSharedPreferences("stepring", 0)
        ids.forEach { updateOne(context, manager, it, prefs.getInt("steps", 0), prefs.getInt("goal", 8500)) }
    }
    companion object {
        fun updateAll(context: Context, steps: Int, goal: Int) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, StepWidgetProvider::class.java))
            ids.forEach { updateOne(context, manager, it, steps, goal) }
        }
        private fun updateOne(context: Context, manager: AppWidgetManager, id: Int, steps: Int, goal: Int) {
            val views = RemoteViews(context.packageName, R.layout.step_widget)
            views.setTextViewText(R.id.widget_steps, "%,d".format(steps))
            views.setTextViewText(R.id.widget_percent, "${(steps * 100f / goal.coerceAtLeast(1)).toInt()}%")
            views.setImageViewBitmap(R.id.widget_ring, ringBitmap(steps, goal))
            val pending = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.widget_root, pending)
            manager.updateAppWidget(id, views)
        }
        private fun ringBitmap(steps: Int, goal: Int): Bitmap {
            val side = 480
            val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.rgb(58, 63, 72)
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
            }
            val active = Paint(track).apply { color = android.graphics.Color.rgb(94, 196, 160) }
            val progress = steps.toFloat() / goal.coerceAtLeast(1)
            val count = ceil(progress.toDouble()).toInt().coerceIn(1, 4)
            for (i in 0 until count) {
                val inset = 42f + i * 35f
                val rect = RectF(inset, inset, side - inset, side - inset)
                track.strokeWidth = 15f
                active.strokeWidth = 15f
                canvas.drawArc(rect, 0f, 360f, false, track)
                val part = (progress - i).coerceIn(0f, 1f)
                if (part > 0f) canvas.drawArc(rect, -90f, 360f * part, false, active)
            }
            return bitmap
        }
    }
}
