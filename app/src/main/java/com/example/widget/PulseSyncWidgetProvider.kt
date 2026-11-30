package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.MainActivity
import com.example.R
import com.example.data.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PulseSyncWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val latest = AppDatabase.getInstance(context).bloodPressureDao().getLatestReading()
                for (widgetId in appWidgetIds) {
                    val views = buildRemoteViews(context, latest)
                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, PulseSyncWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return

            CoroutineScope(Dispatchers.IO).launch {
                val latest = AppDatabase.getInstance(context).bloodPressureDao().getLatestReading()
                val views = buildRemoteViews(context, latest)
                for (id in ids) {
                    manager.updateAppWidget(id, views)
                }
            }
        }

        fun pinAppShortcut(context: Context): Boolean {
            if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
                return false
            }
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_MAIN
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val shortcut = ShortcutInfoCompat.Builder(context, "pulsesync_bp_home")
                .setShortLabel(context.getString(R.string.app_name))
                .setLongLabel("Open PulseSync BP Scanner")
                .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_launcher))
                .setIntent(launchIntent)
                .build()

            return ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
        }

        fun pinWidget(context: Context): Boolean {
            val manager = AppWidgetManager.getInstance(context)
            if (!manager.isRequestPinAppWidgetSupported) {
                return false
            }
            val provider = ComponentName(context, PulseSyncWidgetProvider::class.java)
            return manager.requestPinAppWidget(provider, null, null)
        }

        private fun buildRemoteViews(
            context: Context,
            latest: com.example.data.BloodPressureReadingEntity?
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_pulsesync_bp)

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
            views.setOnClickPendingIntent(R.id.widget_scan_cta, pendingIntent)

            if (latest != null) {
                views.setTextViewText(
                    R.id.widget_bp_value,
                    "${latest.systolicMmHg}/${latest.diastolicMmHg} mmHg"
                )
                val pulsePart = latest.pulseBpm?.let { " • $it BPM" } ?: ""
                val syncPart = if (latest.syncedToHealthConnect) " • HC Synced" else ""
                views.setTextViewText(
                    R.id.widget_status,
                    "${latest.category.label}$pulsePart$syncPart"
                )
            } else {
                views.setTextViewText(R.id.widget_bp_value, "-- / -- mmHg")
                views.setTextViewText(R.id.widget_status, "Tap to scan or log BP")
            }

            return views
        }
    }
}
