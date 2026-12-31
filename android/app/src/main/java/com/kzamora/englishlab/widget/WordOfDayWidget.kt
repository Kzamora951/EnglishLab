package com.kzamora.englishlab.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.kzamora.englishlab.EnglishLabApp
import com.kzamora.englishlab.MainActivity
import com.kzamora.englishlab.R
import uniffi.englishlab_core.ItemType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class WordOfDayWidget : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val app = context.applicationContext as? EnglishLabApp
        val bridge = app?.rustBridge

        val dateKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val seed = dateKey.hashCode().toLong().let { if (it < 0) -it else it }.toULong()

        var titleText = "give up"
        var subtitleText = "stop trying  |  = quit"

        if (bridge != null) {
            runCatching {
                val daily = bridge.dailyWidget(dateKey, seed)
                if (daily != null) {
                    if (daily.itemType == ItemType.IRREGULAR) {
                        val level = (1..5).firstOrNull { lvl ->
                            bridge.irregularVerbsByLevel(lvl).any { it.id == daily.itemId }
                        }
                        val verb = level?.let { lvl ->
                            bridge.irregularVerbsByLevel(lvl).firstOrNull { it.id == daily.itemId }
                        }
                        if (verb != null) {
                            titleText = "${verb.baseForm} / ${verb.pastSimple} / ${verb.pastParticiple}"
                            subtitleText = verb.meaningEs
                        }
                    } else {
                        val level = (1..4).firstOrNull { lvl ->
                            bridge.phrasalVerbsByLevel(lvl).any { it.id == daily.itemId }
                        }
                        val verb = level?.let { lvl ->
                            bridge.phrasalVerbsByLevel(lvl).firstOrNull { it.id == daily.itemId }
                        }
                        if (verb != null) {
                            titleText = verb.fullForm
                            subtitleText = "${verb.meaningEs}  |  = ${verb.simpleEquivalent}"
                        }
                    }
                }
            }
        }

        val launchIntent = Intent(context, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        for (appWidgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.word_of_day_widget).apply {
                setTextViewText(R.id.widget_title, titleText)
                setTextViewText(R.id.widget_subtitle, subtitleText)
                setOnClickPendingIntent(R.id.widget_root, pendingIntent)
            }
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
