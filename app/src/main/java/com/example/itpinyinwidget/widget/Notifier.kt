package com.example.itpinyinwidget.widget

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.itpinyinwidget.MainActivity
import com.example.itpinyinwidget.data.VocabRepository

private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

object Notifier {

    fun show(context: Context) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        val item = VocabRepository(context).getCurrentItem()
        if (item == null) {
            manager.cancel(1)
            return
        }
        val state = context.getSharedPreferences("notify_state", Context.MODE_PRIVATE)
        if (state.getString("dismissed_id", null) == item.id) return
        state.edit().remove("dismissed_id").apply()

        manager.createNotificationChannel(
            NotificationChannelCompat.Builder("vocab", NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName("Từ đang học")
                .setSound(null, null)
                .setVibrationEnabled(false)
                .build()
        )

        fun action(name: String) = PendingIntent.getBroadcast(
            context, 0,
            Intent(context, PinyinWidgetReceiver::class.java).setAction(name), FLAGS
        )
        val openApp = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), FLAGS
        )
        val dismissed = PendingIntent.getBroadcast(
            context, 0,
            Intent(context, DismissReceiver::class.java).putExtra("id", item.id), FLAGS
        )

        val notification = NotificationCompat.Builder(context, "vocab")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(item.pinyin)
            .setContentText(item.vi)
            .setSubText(item.category)
            .setContentIntent(openApp)
            .setDeleteIntent(dismissed)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(0, "Đã thuộc", action(PinyinWidgetReceiver.ACTION_KNOWN))
            .addAction(0, "Ẩn", action(PinyinWidgetReceiver.ACTION_HIDE))
            .addAction(0, "Đổi", action(PinyinWidgetReceiver.ACTION_NEXT))
            .build()
        manager.notify(1, notification)
    }
}

class DismissReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra("id") ?: return
        val repo = VocabRepository(context)
        repo.saveAll(repo.loadAll().map {
            if (it.id == id) it.copy(knownCount = it.knownCount + 1) else it
        })
        context.getSharedPreferences("notify_state", Context.MODE_PRIVATE)
            .edit().putString("dismissed_id", id).apply()
    }
}
