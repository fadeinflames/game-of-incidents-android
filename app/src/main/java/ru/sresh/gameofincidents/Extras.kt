package ru.sresh.gameofincidents

import android.app.*
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.*
import android.os.Build
import android.widget.RemoteViews
import org.json.JSONObject

/** Local, opt-in alerts. They are emitted only while the app reconciles server state. */
object AttemptExtras {
    private const val CHANNEL = "attempt-events"
    fun notify(context: Context, id: String, title: String, body: String, event: String) {
        val p = context.getSharedPreferences("journal", 0)
        if (!p.getBoolean("attemptAlerts", false)) return
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) return
        val manager = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(NotificationChannel(CHANNEL, tr("Тренировка", "Training"), NotificationManager.IMPORTANCE_DEFAULT))
        val key = "notice:" + p.getString("lastAccount", "") + ":$id:$event"
        if (p.getBoolean(key, false)) return
        val n = Notification.Builder(context, CHANNEL).setSmallIcon(R.drawable.goi).setContentTitle(title).setContentText(body)
            .setAutoCancel(true).build()
        manager.notify((id + event).hashCode(), n)
        p.edit().putBoolean(key, true).apply()
    }
    fun updateWidget(context: Context, attempt: JSONObject?) {
        val prefs = context.getSharedPreferences("journal", 0)
        val state = attempt?.str("status")?.takeIf { it !in finished }
        val value = state?.let { obj("status" to it, "until" to attempt.str("expiresAt")).toString() }
        if (prefs.getString("widget", null) == value) return
        prefs.edit().putString("widget", value).apply()
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, ActiveAttemptWidget::class.java))
        ActiveAttemptWidget().onUpdate(context, manager, ids)
    }
}

class ActiveAttemptWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val p = context.getSharedPreferences("journal", 0)
        ids.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.active_attempt_widget)
            val stored = p.getString("widget", null)
            val attempt = stored?.let { runCatching { JSONObject(it) }.getOrNull() }
            val active = attempt != null && (millis(attempt.str("until")) ?: Long.MAX_VALUE) > System.currentTimeMillis()
            views.setTextViewText(R.id.widget_title, if (active) tr("Текущая попытка", "Current attempt") else "Game of Incidents")
            views.setTextViewText(R.id.widget_status, if (active) attempt!!.str("status") + tr(" · Открыть", " · Open") else tr("Открыть каталог", "Open catalog"))
            val open = PendingIntent.getActivity(context, id, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.widget_title, open); views.setOnClickPendingIntent(R.id.widget_status, open)
            manager.updateAppWidget(id, views)
        }
    }
}
