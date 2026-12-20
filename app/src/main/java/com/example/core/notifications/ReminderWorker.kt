package com.example.core.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.RentLedgerApplication
import com.example.core.common.DateUtil
import com.example.core.common.LocalizationHelper
import com.example.core.datastore.AppLanguage
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val container = (applicationContext as? RentLedgerApplication)?.container
                ?: return Result.success()
            val settings = container.settingsDataStore.settingsFlow.first()
            val isBn = settings.language == AppLanguage.BENGALI
            val todayIso = DateUtil.todayIso()
            container.systemRepository.refreshAutomatedReminders(
                todayIso = todayIso,
                isBengali = isBn,
                bengaliNumerals = settings.bengaliNumerals
            )
            val reminders = container.systemRepository.observeReminders().first()
                .filter { !it.isCompleted && !it.isDismissed }

            if (reminders.isNotEmpty()) {
                postSummaryNotification(
                    count = reminders.size,
                    topTitle = reminders.first().title,
                    isBengali = isBn,
                    bengaliNumerals = settings.bengaliNumerals
                )
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private fun postSummaryNotification(
        count: Int,
        topTitle: String,
        isBengali: Boolean,
        bengaliNumerals: Boolean
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val channelId = "rentledger_reminders"
        val channelName = if (isBengali) "ভাড়া ও বকেয়া রিমাইন্ডার" else "Rent & Due Reminders"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                channelId,
                channelName,
                NotificationManager.IMPORTANCE_DEFAULT
            )
            manager.createNotificationChannel(channel)
        }

        val countLabel = LocalizationHelper.toDisplayDigits(count.toString(), bengaliNumerals)
        val title = if (isBengali) {
            "রেন্টলেজার: ${countLabel}টি বকেয়া রিমাইন্ডার"
        } else {
            "RentLedger: $countLabel pending reminder(s)"
        }

        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_ROUTE, ROUTE_REMINDERS)
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            1001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(R.drawable.ic_stat_reminder)
            .setContentTitle(title)
            .setContentText(topTitle)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(applicationContext).notify(1001, notification)
    }

    companion object {
        const val EXTRA_OPEN_ROUTE = "open_route"
        const val ROUTE_REMINDERS = "reminders"
    }
}

class ReminderScheduler(private val context: Context) {
    fun scheduleDailyReminders() {
        runCatching {
            val request = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "rentledger_daily_reminders",
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
