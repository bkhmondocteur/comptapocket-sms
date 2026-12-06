package com.comptapocket.sms.worker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.util.Log
import com.comptapocket.sms.data.local.AppDatabase
import com.comptapocket.sms.firebase.FirebaseSyncManager
import com.comptapocket.sms.simulation.SimulationDateManager
import com.comptapocket.sms.sms.SmsSender
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

class SmsAlarmReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "SmsAlarmReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getIntExtra("reminder_id", -1)
        if (reminderId == -1) {
            Log.e(TAG, "ID de rappel manquant")
            return
        }

        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences("comptapocket_prefs", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("is_licensed", false) || !prefs.getBoolean("auto_send_enabled", true)) {
            Log.d(TAG, "Alarme ignorée (licence ou envoi auto désactivé) pour #$reminderId")
            return
        }

        // 1. Réveil matériel immédiat du processeur (essentiel Android 14/15, MIUI, Samsung, XOS)
        val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = powerManager?.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "ComptaPocket:SmsAlarmReceiverWakeLock"
        )
        wakeLock?.acquire(120_000L)

        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = AppDatabase.getDatabase(appContext).clientReminderDao()
                val reminder = dao.getReminderById(reminderId)

                if (reminder == null) {
                    SyncService.cancelAlarm(appContext, reminderId)
                    return@launch
                }

                if (reminder.smsEnvoye) {
                    Log.d(TAG, "Rappel #$reminderId déjà marqué envoyé. Doublon évité.")
                    return@launch
                }

                val formatDay = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                val todayDateStr = formatDay.format(SimulationDateManager.getTodayCalendar().time)
                if (todayDateStr > reminder.dueDate) {
                    Log.d(TAG, "Échéance dépassée pour #$reminderId (${reminder.dueDate} < $todayDateStr). Ignoré.")
                    return@launch
                }

                // 2. Verrou atomique SQLite pour interdire formellement tout double envoi
                val claimed = dao.claimReminderForSending(reminderId)
                if (claimed > 0) {
                    Log.i(TAG, "Envoi exclusif du rappel #$reminderId (${reminder.clientName})")
                    val smsSender = SmsSender(appContext)
                    smsSender.sendReminders(listOf(reminder)) { id ->
                        val markTime = if (SimulationDateManager.isSimulationActive()) {
                            SimulationDateManager.getTodayCalendar().timeInMillis
                        } else {
                            System.currentTimeMillis()
                        }
                        dao.markSmsAsSent(id, markTime)
                        FirebaseSyncManager.markSmsSentInCloud(appContext, reminder.firebaseKey)
                        SyncService.scheduleNextPeriodicReminder(appContext, reminder)
                    }
                } else {
                    Log.d(TAG, "Rappel #$reminderId déjà pris en charge par un autre composant.")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Erreur lors de l'alarme SMS #$reminderId", e)
                try {
                    AppDatabase.getDatabase(appContext).clientReminderDao().resetSmsStatus(reminderId)
                } catch (_: Exception) {
                }
            } finally {
                if (wakeLock?.isHeld == true) {
                    try {
                        wakeLock.release()
                    } catch (_: Exception) {
                    }
                }
                try {
                    pendingResult.finish()
                } catch (_: Exception) {
                }
            }
        }
    }
}
