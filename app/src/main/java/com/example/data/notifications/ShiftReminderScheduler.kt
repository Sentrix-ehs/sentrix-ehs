package com.example.data.notifications

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkManager
import androidx.work.WorkerParameters

private const val UNIQUE_WORK_NAME = "sentinel_ehs_3hr_shift_reminders"
private const val REMINDER_NOTIFICATION_ID = 4103

/**
 * Legacy no-op worker retained purely so existing devices upgrading from earlier versions
 * do not throw ClassNotFoundException if WorkManager attempts to wake an old job before cancellation.
 */
class ShiftReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        ShiftReminderManager.cancelAllReminders(applicationContext)
        return Result.success()
    }
}

object ShiftReminderManager {
    /**
     * Cancels all previously scheduled periodic shift reminders and dismisses any stale reminder banner.
     */
    fun cancelAllReminders(context: Context) {
        runCatching {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
        }
        runCatching {
            NotificationManagerCompat.from(context).cancel(REMINDER_NOTIFICATION_ID)
        }
    }
}
