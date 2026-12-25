package com.example.weighttracker

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.widget.RemoteViews
import java.util.Locale

class WeightWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        updateAllWidgets(context)
    }

    companion object {
        fun updateAllWidgets(context: Context) {
            val db = DbHelper(context.applicationContext)
            val records = db.getAllWeights()
            val last = records.lastOrNull()
            val prev = if (records.size >= 2) records[records.size - 2] else null
            val diff = if (last != null && prev != null) last.actualKg - prev.actualKg else null

            val smiley = when {
                diff == null -> "😐"
                diff < -0.05 -> "🙂"
                diff > 0.05 -> "🙁"
                else -> "😐"
            }
            val weightText = last?.let { String.format(Locale.US, "%.1f кг", it.actualKg) } ?: "— кг"

            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, WeightWidgetProvider::class.java)
            )
            for (id in ids) {
                val views = RemoteViews(context.packageName, R.layout.widget_weight)
                views.setTextViewText(R.id.widget_smiley, smiley)
                views.setTextViewText(R.id.widget_weight, weightText)
                manager.updateAppWidget(id, views)
            }
        }
    }
}