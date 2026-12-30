package com.example.itpinyinwidget.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.itpinyinwidget.MainActivity
import com.example.itpinyinwidget.R
import com.example.itpinyinwidget.data.VocabRepository
import com.example.itpinyinwidget.worker.RotateWidgetWorker

class PinyinWidgetReceiver : AppWidgetProvider() {

    override fun onEnabled(context: Context) {
        RotateWidgetWorker.schedule(context, VocabRepository(context).getIntervalMinutes())
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        updateWidgets(context, manager, ids)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action
        if (action != ACTION_KNOWN && action != ACTION_HIDE && action != ACTION_NEXT) return

        val repo = VocabRepository(context)
        val id = repo.getCurrentItem()?.id ?: return
        when (action) {
            ACTION_KNOWN -> repo.markKnownAndNext(id)
            ACTION_HIDE -> repo.hideAndNext(id)
            ACTION_NEXT -> repo.pickNextItem(id)
        }
        refreshAll(context)
    }

    companion object {
        const val ACTION_KNOWN = "com.example.itpinyinwidget.ACTION_KNOWN"
        const val ACTION_HIDE = "com.example.itpinyinwidget.ACTION_HIDE"
        const val ACTION_NEXT = "com.example.itpinyinwidget.ACTION_NEXT"

        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, PinyinWidgetReceiver::class.java)
            )
            updateWidgets(context, manager, ids)
        }

        fun updateWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
                        Notifier.show(context)
            if (ids.isEmpty()) return
            if (ids.isEmpty()) return
            val item = VocabRepository(context).getCurrentItem()
            val views = RemoteViews(context.packageName, R.layout.widget_pinyin)
            views.setTextViewText(R.id.tv_category, item?.category ?: "IT")
            views.setTextViewText(R.id.tv_pinyin, item?.pinyin ?: "Không còn từ nào")
            views.setTextViewText(R.id.tv_vi, item?.vi ?: "Mở app để khôi phục từ đã ẩn")

            val openApp = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.tv_category, openApp)
            views.setOnClickPendingIntent(R.id.tv_pinyin, openApp)
            views.setOnClickPendingIntent(R.id.tv_vi, openApp)
            views.setOnClickPendingIntent(R.id.btn_known, button(context, ACTION_KNOWN))
            views.setOnClickPendingIntent(R.id.btn_hide, button(context, ACTION_HIDE))
            views.setOnClickPendingIntent(R.id.btn_next, button(context, ACTION_NEXT))

            manager.updateAppWidget(ids, views)
        }

        private fun button(context: Context, action: String): PendingIntent {
            val intent = Intent(context, PinyinWidgetReceiver::class.java).setAction(action)
            return PendingIntent.getBroadcast(
                context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
