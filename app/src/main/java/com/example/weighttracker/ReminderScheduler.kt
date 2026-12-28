package com.example.weighttracker

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.Calendar
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    private const val WORK_PREFIX = "weight_reminder_day_"

    fun enable(context: Context) {
        val db = DbHelper(context)
        val days = db.getReminderDays()
        val hour = db.getReminderHour()
        val minute = db.getReminderMinute()

        disable(context)

        val workManager = WorkManager.getInstance(context)

        days.forEach { dayOfWeek ->
            val now = Calendar.getInstance()
            val next = Calendar.getInstance().apply {
                set(Calendar.DAY_OF_WEEK, dayOfWeek)
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (before(now)) add(Calendar.DAY_OF_YEAR, 7)
            }

            val delay = next.timeInMillis - now.timeInMillis

            val request = PeriodicWorkRequestBuilder<ReminderWorker>(7, TimeUnit.DAYS)
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .build()

            workManager.enqueueUniquePeriodicWork(
                WORK_PREFIX + dayOfWeek,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }

    fun disable(context: Context) {
        val workManager = WorkManager.getInstance(context)
        for (day in 1..7) {
            workManager.cancelUniqueWork(WORK_PREFIX + day)
        }
    }
}