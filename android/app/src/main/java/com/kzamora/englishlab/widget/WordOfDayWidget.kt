package com.kzamora.englishlab.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.kzamora.englishlab.EnglishLabApp
import com.kzamora.englishlab.MainActivity
import com.kzamora.englishlab.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import uniffi.englishlab_core.ItemType

class WordOfDayWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_SPEAK_WORD) {
            val text = intent.getStringExtra(EXTRA_SPEAK_TEXT)
            if (!text.isNullOrBlank()) {
                (context.applicationContext as? EnglishLabApp)?.tts?.speak(text)
            }
            return
        }
        super.onReceive(context, intent)
    }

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
                val nowMs = System.currentTimeMillis()
                val refreshHour = WidgetPreferences.getRefreshHour(appContext)
                val refreshMinute = WidgetPreferences.getRefreshMinute(appContext)
                val dayNum = WidgetSchedule.effectiveDayNumber(nowMs, refreshHour, refreshMinute)
                val key = WidgetSchedule.effectiveDayKey(nowMs, refreshHour, refreshMinute)
                val seed = WidgetSchedule.seedForDay(dayNum)

                var isIrregular = true
                var titleText = "Run"
                var presentText = "Present: run"
                var pastText = "Past: ran"
                var participleText = "Participle: run"
                var definitionText = "To move swiftly on foot, faster than walking."
                var exampleText = "“She ran five miles this morning.”"
                var speakText = "run, ran, run"

                if (bridge != null) {
                    runCatching {
                        val daily = bridge.dailyWidget(key, seed)
                        if (daily != null) {
                            if (daily.itemType == ItemType.IRREGULAR) {
                                val verb = bridge.irregularVerb(daily.itemId)
                                if (verb != null) {
                                    isIrregular = true
                                    titleText = verb.baseForm.capitalizeWord()
                                    presentText = "Present: ${verb.baseForm}"
                                    pastText = "Past: ${verb.pastSimple}"
                                    participleText = "Participle: ${verb.pastParticiple}"
                                    definitionText = verb.meaningEs.capitalizeWord()
                                    exampleText = "“${verb.exampleBase}”"
                                    speakText = "${verb.baseForm}, ${verb.pastSimple}, ${verb.pastParticiple}"
                                }
                            } else {
                                val verb = bridge.phrasalVerb(daily.itemId)
                                if (verb != null) {
                                    isIrregular = false
                                    titleText = verb.fullForm.capitalizeWord()
                                    definitionText = verb.meaningEs.capitalizeWord()
                                    exampleText = "“${verb.exampleEn}”"
                                    speakText = verb.fullForm
                                }
                            }
                        }
                    }
                }

                val rootIntent = Intent(appContext, MainActivity::class.java)
                val rootPendingIntent = PendingIntent.getActivity(
                    appContext,
                    2000,
                    rootIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val speakIntent = Intent(appContext, WordOfDayWidget::class.java).apply {
                    action = ACTION_SPEAK_WORD
                    putExtra(EXTRA_SPEAK_TEXT, speakText)
                }
                val speakPendingIntent = PendingIntent.getBroadcast(
                    appContext,
                    2001,
                    speakIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                for (appWidgetId in appWidgetIds) {
                    val views = RemoteViews(appContext.packageName, R.layout.word_of_day_widget).apply {
                        setImageViewResource(
                            R.id.widget_header_icon,
                            if (isIrregular) R.drawable.ic_widget_calendar else R.drawable.ic_widget_book
                        )
                        setTextViewText(R.id.widget_title, titleText)
                        setViewVisibility(
                            R.id.widget_irregular_pills,
                            if (isIrregular) View.VISIBLE else View.GONE
                        )
                        setViewVisibility(
                            R.id.widget_phrasal_pill,
                            if (isIrregular) View.GONE else View.VISIBLE
                        )
                        setTextViewText(R.id.widget_pill_present, presentText)
                        setTextViewText(R.id.widget_pill_past, pastText)
                        setTextViewText(R.id.widget_pill_participle, participleText)
                        setTextViewText(R.id.widget_definition, definitionText)
                        setTextViewText(R.id.widget_example, exampleText)

                        setOnClickPendingIntent(R.id.widget_root, rootPendingIntent)
                        setOnClickPendingIntent(R.id.widget_audio_btn, speakPendingIntent)
                    }
                    appWidgetManager.updateAppWidget(appWidgetId, views)
                }
                scheduleNextUpdate(appContext)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_SPEAK_WORD = "com.kzamora.englishlab.widget.ACTION_SPEAK_WORD"
        const val EXTRA_SPEAK_TEXT = "extra_speak_text"

        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, WordOfDayWidget::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isNotEmpty()) {
                val intent = Intent(context, WordOfDayWidget::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                context.sendBroadcast(intent)
            }
            scheduleNextUpdate(context)
        }

        fun scheduleNextUpdate(context: Context) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, WordOfDayWidget::class.java)
            val ids = appWidgetManager.getAppWidgetIds(component)

            val intent = Intent(context, WordOfDayWidget::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                1001,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            if (ids.isEmpty()) {
                alarmManager.cancel(pendingIntent)
                return
            }

            val refreshHour = WidgetPreferences.getRefreshHour(context)
            val refreshMinute = WidgetPreferences.getRefreshMinute(context)
            val triggerAt = WidgetSchedule.nextTriggerTimeMillis(
                System.currentTimeMillis(),
                refreshHour,
                refreshMinute
            )
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC, triggerAt, pendingIntent)
        }

        private fun String.capitalizeWord(): String =
            replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }
}
