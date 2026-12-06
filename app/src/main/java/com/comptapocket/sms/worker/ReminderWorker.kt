package com.comptapocket.sms.worker

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.comptapocket.sms.data.local.AppDatabase
import com.comptapocket.sms.firebase.FirebaseSyncManager
import com.comptapocket.sms.simulation.SimulationDateManager
import com.comptapocket.sms.sms.SmsSender
import java.text.SimpleDateFormat
import java.util.Locale

class ReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        private const val TAG = "ReminderWorker"
    }

    override suspend fun doWork(): Result {
        return try {
            val prefs = applicationContext.getSharedPreferences("comptapocket_prefs", Context.MODE_PRIVATE)
            if (!prefs.getBoolean("is_licensed", false) || !prefs.getBoolean("auto_send_enabled", true)) {
                return Result.success()
            }

            val dao = AppDatabase.getDatabase(applicationContext).clientReminderDao()
            val unsent = dao.getUnsentReminders()
            if (unsent.isEmpty()) return Result.success()

            val format = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
            val formatDay = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val nowCal = SimulationDateManager.getTodayCalendar()
            val todayDateStr = formatDay.format(nowCal.time)
            val nowMs = if (SimulationDateManager.isSimulationActive()) {
                nowCal.timeInMillis
            } else {
                System.currentTimeMillis()
            }

            val dueList = unsent.filter { item ->
                if (todayDateStr > item.dueDate) return@filter false
                val parsed = try {
                    format.parse("${item.sendDate} ${item.sendTime}")
                } catch (_: Exception) {
                    null
                }
                parsed != null && parsed.time <= nowMs
            }

            if (dueList.isNotEmpty()) {
                val smsSender = SmsSender(applicationContext)
                for (item in dueList) {
                    val claimed = dao.claimReminderForSending(item.id)
                    if (claimed > 0) {
                        smsSender.sendReminders(listOf(item)) { sentId ->
                            val markTime = if (SimulationDateManager.isSimulationActive()) {
                                SimulationDateManager.getTodayCalendar().timeInMillis
                            } else {
                                System.currentTimeMillis()
                            }
                            dao.markSmsAsSent(sentId, markTime)
                            FirebaseSyncManager.markSmsSentInCloud(applicationContext, item.firebaseKey)
                            SyncService.scheduleNextPeriodicReminder(applicationContext, item)
                        }
                    }
                }
            }

            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Erreur ReminderWorker: ${e.message}", e)
            Result.retry()
        }
    }
}
