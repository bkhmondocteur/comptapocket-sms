package com.comptapocket.sms.worker

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.comptapocket.sms.MainActivity
import com.comptapocket.sms.data.local.AppDatabase
import com.comptapocket.sms.data.local.ClientCategory
import com.comptapocket.sms.data.local.ClientReminderEntity
import com.comptapocket.sms.data.local.ReminderType
import com.comptapocket.sms.firebase.FirebaseSyncManager
import com.comptapocket.sms.network.RetrofitClient
import com.comptapocket.sms.simulation.SimulationDateManager
import com.comptapocket.sms.sms.SmsSender
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

class SyncService : Service() {

    private val job = Job()
    private val scope = CoroutineScope(Dispatchers.IO + job)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            val notification = createNotification()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Erreur démarrage Foreground Service: ${e.message}", e)
        }

        rescheduleAllPendingReminders()
        startLocalReminderLoop()
        startNetworkSyncLoop()

        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        Log.w(TAG, "Application fermée du multitâche. Planification de relance automatique...")
        try {
            val workRequest = OneTimeWorkRequestBuilder<ReminderWorker>()
                .setInitialDelay(2, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(applicationContext).enqueue(workRequest)

            val restartIntent = Intent(applicationContext, BootReceiver::class.java).apply {
                action = Intent.ACTION_BOOT_COMPLETED
            }
            val pendingIntent = PendingIntent.getBroadcast(
                applicationContext,
                999,
                restartIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    System.currentTimeMillis() + 2000L,
                    pendingIntent
                )
            } else {
                alarmManager.set(
                    AlarmManager.RTC_WAKEUP,
                    System.currentTimeMillis() + 2000L,
                    pendingIntent
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Erreur onTaskRemoved: ${e.message}")
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        job.cancel()
    }

    private fun rescheduleAllPendingReminders() {
        scope.launch {
            try {
                val dao = AppDatabase.getDatabase(applicationContext).clientReminderDao()
                val unsent = dao.getUnsentReminders()
                for (item in unsent) {
                    scheduleExactAlarm(applicationContext, item.id, item.sendDate, item.sendTime)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Erreur reprogrammation des alarmes", e)
            }
        }
    }

    /**
     * Boucle locale ultra-réactive (10s) 100% découplée du réseau et de Firebase (0 quota consommé).
     */
    private fun startLocalReminderLoop() {
        scope.launch {
            while (true) {
                try {
                    checkAndAutoSendDueReminders()
                } catch (e: Exception) {
                    Log.e(TAG, "Erreur boucle locale SMS: ${e.message}")
                }
                delay(10_000L)
            }
        }
    }

    /**
     * Boucle réseau secondaire indépendante (30s) pour une éventuelle passerelle Wi-Fi locale.
     */
    private fun startNetworkSyncLoop() {
        scope.launch {
            while (true) {
                delay(30_000L)
                try {
                    val api = RetrofitClient.getApi(applicationContext)
                    if (api != null) {
                        val dao = AppDatabase.getDatabase(applicationContext).clientReminderDao()
                        val response = api.getReminders()
                        if (response.isSuccessful && response.body() != null) {
                            val remindersMap = response.body()!!
                            for ((key, remote) in remindersMap) {
                                val existing = dao.getReminderByFirebaseKey(key)
                                if (existing == null) {
                                    val newEntity = remote.copy(id = 0, firebaseKey = key, synced = true)
                                    val newId = dao.insertReminder(newEntity).toInt()
                                    if (!remote.smsEnvoye) {
                                        scheduleExactAlarm(applicationContext, newId, remote.sendDate, remote.sendTime)
                                    }
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Erreur sync réseau local: ${e.message}")
                }
            }
        }
    }

    private suspend fun checkAndAutoSendDueReminders() {
        val prefs = getSharedPreferences("comptapocket_prefs", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("is_licensed", false) || !prefs.getBoolean("auto_send_enabled", true)) {
            return
        }

        try {
            val dao = AppDatabase.getDatabase(applicationContext).clientReminderDao()
            val unsent = dao.getUnsentReminders()
            if (unsent.isEmpty()) return

            val format = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
            val formatDay = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val nowCal = SimulationDateManager.getTodayCalendar()
            val todayDateStr = formatDay.format(nowCal.time)
            val now = if (SimulationDateManager.isSimulationActive()) {
                nowCal.timeInMillis
            } else {
                System.currentTimeMillis()
            }

            val dueToSend = unsent.filter { item ->
                try {
                    if (todayDateStr > item.dueDate) {
                        return@filter false
                    }
                    val parsed = format.parse("${item.sendDate} ${item.sendTime}")
                    parsed != null && parsed.time <= now
                } catch (_: Exception) {
                    false
                }
            }

            if (dueToSend.isNotEmpty()) {
                val smsSender = SmsSender(applicationContext)
                for (item in dueToSend) {
                    // Verrou atomique SQLite : garantit 1 seul expéditeur exclusif
                    val claimed = dao.claimReminderForSending(item.id)
                    if (claimed > 0) {
                        Log.i(TAG, "SyncService: Rappel #${item.id} verrouillé pour envoi exclusif")
                        smsSender.sendReminders(listOf(item)) { id ->
                            val markTime = if (SimulationDateManager.isSimulationActive()) {
                                SimulationDateManager.getTodayCalendar().timeInMillis
                            } else {
                                System.currentTimeMillis()
                            }
                            dao.markSmsAsSent(id, markTime)
                            FirebaseSyncManager.markSmsSentInCloud(applicationContext, item.firebaseKey)
                            scheduleNextPeriodicReminder(applicationContext, item)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Erreur vérification envois automatiques", e)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "ComptaPocket Service de Rappels SMS",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Maintient l'envoi automatique des échéances fiscales et sociales"
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prefs = getSharedPreferences("comptapocket_prefs", Context.MODE_PRIVATE)
        val cabinetName = (prefs.getString("cabinet_name", "") ?: "").trim().ifBlank { "Cabinet actif" }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("ComptaPocket SMS")
            .setContentText("$cabinetName · Rappels automatiques actifs ✓")
            .setSmallIcon(android.R.drawable.ic_popup_sync)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    companion object {
        private const val TAG = "SyncService"
        private const val NOTIFICATION_ID = 1001
        private const val CHANNEL_ID = "COMPTA_SYNC_CHANNEL"

        fun scheduleExactAlarm(context: Context, id: Int, sendDate: String, sendTime: String) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, SmsAlarmReceiver::class.java).apply {
                putExtra("reminder_id", id)
            }
            val reqCode = id * 100
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            alarmManager.cancel(pendingIntent)

            try {
                val format = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                val parsed = format.parse("$sendDate $sendTime") ?: return
                val targetMillis = parsed.time
                val currentMillis = System.currentTimeMillis()

                if (targetMillis > currentMillis) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        try {
                            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, targetMillis, pendingIntent)
                        } catch (_: SecurityException) {
                            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, targetMillis, pendingIntent)
                        }
                    } else {
                        alarmManager.setExact(AlarmManager.RTC_WAKEUP, targetMillis, pendingIntent)
                    }
                    Log.d(TAG, "Alarme exacte programmée pour id=$id le $sendDate à $sendTime")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Erreur programmation alarme id=$id", e)
            }
        }

        fun cancelAlarm(context: Context, id: Int) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, SmsAlarmReceiver::class.java).apply {
                putExtra("reminder_id", id)
            }
            val reqCode = id * 100
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(pendingIntent)
        }

        suspend fun scheduleNextPeriodicReminder(context: Context, currentReminder: ClientReminderEntity) {
            try {
                val database = AppDatabase.getDatabase(context)
                val dao = database.clientReminderDao()

                val existing = dao.getPendingReminderForClientAndType(
                    currentReminder.clientName,
                    currentReminder.telephone,
                    currentReminder.category,
                    currentReminder.reminderType
                )
                if (existing != null) {
                    return
                }

                val prefs = context.getSharedPreferences("comptapocket_prefs", Context.MODE_PRIVATE)
                val format = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                val cal = Calendar.getInstance()

                try {
                    cal.time = format.parse(currentReminder.dueDate) ?: Calendar.getInstance().time
                } catch (_: Exception) {
                    cal.time = Calendar.getInstance().time
                }

                val daysBefore = prefs.getInt("default_days_before", 3)
                val defaultTime = prefs.getString("default_send_time", "09:00") ?: "09:00"

                val nextDueDateStr: String = when (currentReminder.reminderType) {
                    ReminderType.DECLARATION_MENSUELLE -> {
                        cal.add(Calendar.MONTH, 1)
                        val dueDay = if (currentReminder.category == ClientCategory.ENTREPRISE) {
                            prefs.getInt("due_day_entreprise", 28)
                        } else {
                            prefs.getInt("due_day_physique", 15)
                        }
                        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                        cal.set(Calendar.DAY_OF_MONTH, minOf(dueDay, maxDay))
                        format.format(cal.time)
                    }
                    ReminderType.CNSS -> {
                        cal.add(Calendar.MONTH, 3)
                        val cnssDay = prefs.getInt("cnss_due_day", 15)
                        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                        cal.set(Calendar.DAY_OF_MONTH, minOf(cnssDay, maxDay))
                        format.format(cal.time)
                    }
                    ReminderType.ACOMPTES_PROVISIONNELS -> {
                        val day = if (currentReminder.category == ClientCategory.ENTREPRISE) {
                            prefs.getInt("acomptes_day_entreprise", 28)
                        } else {
                            prefs.getInt("acomptes_day_physique", 25)
                        }
                        val curMonth = cal.get(Calendar.MONTH)
                        when {
                            curMonth <= Calendar.JUNE -> cal.set(Calendar.MONTH, Calendar.SEPTEMBER)
                            curMonth <= Calendar.SEPTEMBER -> cal.set(Calendar.MONTH, Calendar.DECEMBER)
                            else -> {
                                cal.add(Calendar.YEAR, 1)
                                cal.set(Calendar.MONTH, Calendar.JUNE)
                            }
                        }
                        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                        cal.set(Calendar.DAY_OF_MONTH, minOf(day, maxDay))
                        format.format(cal.time)
                    }
                    else -> {
                        cal.add(Calendar.MONTH, 1)
                        format.format(cal.time)
                    }
                }

                val sendCal = Calendar.getInstance()
                sendCal.time = format.parse(nextDueDateStr) ?: cal.time
                sendCal.add(Calendar.DAY_OF_YEAR, -daysBefore)
                val nextSendDateStr = format.format(sendCal.time)

                val nextSmsText = generateTemplateSms(
                    prefs = prefs,
                    clientName = currentReminder.clientName,
                    category = currentReminder.category,
                    reminderType = currentReminder.reminderType,
                    dueDate = nextDueDateStr
                )

                val nextEntity = ClientReminderEntity(
                    clientName = currentReminder.clientName,
                    category = currentReminder.category,
                    telephone = currentReminder.telephone,
                    email = currentReminder.email,
                    taxId = currentReminder.taxId,
                    reminderType = currentReminder.reminderType,
                    dueDate = nextDueDateStr,
                    sendDate = nextSendDateStr,
                    sendTime = defaultTime,
                    texteSms = nextSmsText,
                    smsEnvoye = false,
                    language = currentReminder.language
                )

                val newId = dao.insertReminder(nextEntity).toInt()
                scheduleExactAlarm(context, newId, nextSendDateStr, defaultTime)

                val cloudKey = FirebaseSyncManager.syncReminderToCloud(context, nextEntity.copy(id = newId))
                if (!cloudKey.isNullOrBlank()) {
                    dao.updateReminder(nextEntity.copy(id = newId, firebaseKey = cloudKey, synced = true))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Erreur programmation rappel périodique suivant", e)
            }
        }

        fun generateTemplateSms(
            prefs: SharedPreferences,
            clientName: String,
            category: String,
            reminderType: String,
            dueDate: String
        ): String {
            val cabinetName = prefs.getString("cabinet_name", "Bureau de Comptabilité") ?: "Bureau de Comptabilité"
            val cabinetPhone = prefs.getString("cabinet_phone", "") ?: ""

            val typeKey = when (reminderType) {
                ReminderType.CNSS -> "template_cnss"
                ReminderType.ACOMPTES_PROVISIONNELS -> "template_acomptes"
                else -> "template_mensuelle"
            }

            val defaultTemplate = when (reminderType) {
                ReminderType.CNSS -> "Bonjour [Nom], rappel de votre bureau comptable [Cabinet] : la date limite de paiement des cotisations CNSS est fixée au [Date_Echeance]. Merci de régler dans les délais pour éviter toute pénalité."
                ReminderType.ACOMPTES_PROVISIONNELS -> "Bonjour [Nom], votre bureau comptable [Cabinet] vous informe que l'échéance de l'acompte provisionnel est le [Date_Echeance]. Merci de nous contacter pour validation et dépôt."
                else -> "Bonjour [Nom], votre bureau comptable [Cabinet] vous rappelle que la date limite de votre déclaration mensuelle est fixée au [Date_Echeance]. Merci de nous faire parvenir vos documents."
            }

            val template = prefs.getString(typeKey, "")?.takeIf { it.isNotBlank() } ?: defaultTemplate
            val catLabel = ClientCategory.getLabel(category)
            val typeLabel = ReminderType.getLabel(reminderType)

            var result = template
                .replace("[Nom]", clientName, ignoreCase = true)
                .replace("{Nom du Client}", clientName, ignoreCase = true)
                .replace("[Cabinet]", cabinetName, ignoreCase = true)
                .replace("{Nom du Cabinet}", cabinetName, ignoreCase = true)
                .replace("[Date_Echeance]", dueDate, ignoreCase = true)
                .replace("[Date]", dueDate, ignoreCase = true)
                .replace("{Date}", dueDate, ignoreCase = true)
                .replace("[Categorie]", catLabel, ignoreCase = true)
                .replace("[Type]", typeLabel, ignoreCase = true)

            if (cabinetPhone.isNotBlank() && !result.contains(cabinetPhone)) {
                result += " Contact: $cabinetPhone"
            }

            return result
        }
    }
}
