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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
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
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val app = appContext as? EnglishLabApp

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val bridge = app?.awaitBridge()
                val dateKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                val seed = dateKey.hashCode().toLong().let { if (it < 0) -it else it }.toULong()

                var titleText = "give up"
                var subtitleText = "stop trying  |  = quit"

                if (bridge != null) {
                    runCatching {
                        val daily = bridge.dailyWidget(dateKey, seed)
                        if (daily != null) {
                            if (daily.itemType == ItemType.IRREGULAR) {
                                val verb = bridge.irregularVerb(daily.itemId)
                                if (verb != null) {
                                    titleText = "${verb.baseForm} / ${verb.pastSimple} / ${verb.pastParticiple}"
                                    subtitleText = verb.meaningEs
                                }
                            } else {
                                val verb = bridge.phrasalVerb(daily.itemId)
                                if (verb != null) {
                                    titleText = verb.fullForm
                                    subtitleText = "${verb.meaningEs}  |  = ${verb.simpleEquivalent}"
                                }
                            }
                        }
                    }
                }

                val launchIntent = Intent(appContext, MainActivity::class.java)
                val pendingIntent = PendingIntent.getActivity(
                    appContext,
                    0,
                    launchIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                for (appWidgetId in appWidgetIds) {
                    val views = RemoteViews(appContext.packageName, R.layout.word_of_day_widget).apply {
                        setTextViewText(R.id.widget_title, titleText)
                        setTextViewText(R.id.widget_subtitle, subtitleText)
                        setOnClickPendingIntent(R.id.widget_root, pendingIntent)
                    }
                    appWidgetManager.updateAppWidget(appWidgetId, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
