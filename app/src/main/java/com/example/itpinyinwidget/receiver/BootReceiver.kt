package com.example.itpinyinwidget.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.itpinyinwidget.data.VocabRepository
import com.example.itpinyinwidget.worker.RotateWidgetWorker

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) {
            val repo = VocabRepository(context)
            RotateWidgetWorker.schedule(context, repo.getIntervalMinutes())
        }
    }
}
