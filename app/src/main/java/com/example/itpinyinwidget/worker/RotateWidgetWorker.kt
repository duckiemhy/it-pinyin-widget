package com.example.itpinyinwidget.worker

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.itpinyinwidget.data.VocabRepository
import com.example.itpinyinwidget.widget.PinyinWidgetReceiver
import java.util.concurrent.TimeUnit

class RotateWidgetWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val repo = VocabRepository(applicationContext)
        val currentId = repo.getCurrentItem()?.id
        repo.pickNextItem(currentId)

        val manager = AppWidgetManager.getInstance(applicationContext)
        val component = ComponentName(applicationContext, PinyinWidgetReceiver::class.java)
        val ids = manager.getAppWidgetIds(component)
        if (ids.isNotEmpty()) {
            PinyinWidgetReceiver.updateWidgets(applicationContext, manager, ids)
        }
        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "it_pinyin_auto_rotate"

        fun schedule(context: Context, intervalMinutes: Int) {
            val safeMinutes = intervalMinutes.coerceAtLeast(15).toLong()
            val request = PeriodicWorkRequestBuilder<RotateWidgetWorker>(
                safeMinutes, TimeUnit.MINUTES
            ).build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
