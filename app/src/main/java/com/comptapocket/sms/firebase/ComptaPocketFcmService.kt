package com.comptapocket.sms.firebase

import android.content.Context
import android.os.PowerManager
import android.util.Log
import com.comptapocket.sms.data.local.AppDatabase
import com.comptapocket.sms.data.local.ClientCategory
import com.comptapocket.sms.data.local.ClientReminderEntity
import com.comptapocket.sms.data.local.ReminderType
import com.comptapocket.sms.simulation.SimulationDateManager
import com.comptapocket.sms.sms.SmsSender
import com.comptapocket.sms.worker.SyncService
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Locale

class ComptaPocketFcmService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.i(TAG, "Nouveau Token FCM généré: $token")

        val prefs = applicationContext.getSharedPreferences("comptapocket_prefs", Context.MODE_PRIVATE)
        prefs.edit().putString("fcm_token", token).apply()

        FirebaseSyncManager.saveDeviceToken(applicationContext, token)
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        Log.i(TAG, "Push FCM reçu ! De: ${remoteMessage.from}, ID: ${remoteMessage.messageId}")

        val data = remoteMessage.data
        if (data.isEmpty()) return

        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = powerManager?.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "ComptaPocket:FcmWakeLock"
        )
        wakeLock?.acquire(45_000L)

        try {
            val prefs = applicationContext.getSharedPreferences("comptapocket_prefs", Context.MODE_PRIVATE)
            if (!prefs.getBoolean("is_licensed", false)) {
                Log.w(TAG, "Push FCM ignoré : licence non active.")
                return
            }
            if (!prefs.getBoolean("auto_send_enabled", true)) {
                Log.w(TAG, "Push FCM ignoré : envoi automatique désactivé.")
                return
            }

            // Isolation hermétique multi-cabinets
            val targetCabinetId = data["cabinetId"] ?: ""
            val myCabinetId = FirebaseSyncManager.getCabinetId(applicationContext)
            val normTargetCabId = if (targetCabinetId.isNotBlank()) FirebaseSyncManager.cleanCabinetId(targetCabinetId) else ""
            if (normTargetCabId.isNotBlank() && myCabinetId.isNotBlank() && normTargetCabId != myCabinetId) {
                Log.w(TAG, "Push ignoré : destiné au cabinet '$targetCabinetId' (appareil actuel : '$myCabinetId')")
                return
            }

            val phone = data["telephone"] ?: data["phone"] ?: ""
            if (phone.isBlank()) return

            val clientName = data["clientName"] ?: data["nomClient"] ?: "Client"
            val category = data["category"] ?: ClientCategory.PERSONNE_PHYSIQUE
            val reminderType = data["reminderType"] ?: ReminderType.DECLARATION_MENSUELLE
            val message = data["message"] ?: data["texteSms"] ?: ""
            val dueDate = data["dueDate"] ?: ""
            val sendDate = data["sendDate"] ?: ""
            val sendTime = data["sendTime"] ?: "09:00"
            val language = data["language"] ?: "fr"
            val cloudKey = data["firebaseKey"] ?: remoteMessage.messageId ?: ""
            val reminderId = (data["reminderId"] ?: data["id"])?.toIntOrNull() ?: 0

            // Exécution synchrone bornée pour maintenir le WakeLock actif jusqu'à l'envoi SIM effectif
            runBlocking(Dispatchers.IO) {
                withTimeoutOrNull(35_000L) {
                    try {
                        val formatDay = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                        val todayDateStr = formatDay.format(SimulationDateManager.getTodayCalendar().time)

                        // Protection stricte : ne jamais envoyer un rappel dont l'échéance légale est déjà dépassée
                        if (dueDate.isNotBlank() && todayDateStr > dueDate) {
                            Log.w(TAG, "Push FCM rejeté : échéance dépassée ($dueDate < $todayDateStr)")
                            if (cloudKey.isNotBlank()) {
                                FirebaseSyncManager.markSmsSentInCloud(applicationContext, cloudKey)
                            }
                            return@withTimeoutOrNull
                        }

                        val db = AppDatabase.getDatabase(applicationContext)
                        val dao = db.clientReminderDao()

                        // Recherche anti-doublon multicritère (clé Cloud -> Identité+Catégorie+Type+Échéance -> ID local vérifié)
                        var existing: ClientReminderEntity? = null
                        if (cloudKey.isNotBlank()) {
                            existing = dao.getReminderByFirebaseKey(cloudKey)
                        }
                        if (existing == null && dueDate.isNotBlank()) {
                            existing = dao.getReminderByIdentityTypeAndDueDate(
                                clientName = clientName,
                                telephone = phone,
                                category = category,
                                type = reminderType,
                                dueDate = dueDate
                            )
                        }
                        if (existing == null && reminderId > 0) {
                            val candidate = dao.getReminderById(reminderId)
                            if (candidate != null &&
                                candidate.category == category &&
                                (dueDate.isBlank() || candidate.dueDate == dueDate)
                            ) {
                                existing = candidate
                            }
                        }

                        if (existing != null) {
                            if (existing.smsEnvoye) {
                                if (cloudKey.isNotBlank()) {
                                    FirebaseSyncManager.markSmsSentInCloud(applicationContext, cloudKey)
                                }
                                return@withTimeoutOrNull
                            }
                            if (todayDateStr > existing.dueDate) {
                                return@withTimeoutOrNull
                            }

                            val claimed = dao.claimReminderForSending(existing.id)
                            if (claimed == 0) {
                                Log.i(TAG, "Rappel #${existing.id} déjà verrouillé par un autre processus.")
                                return@withTimeoutOrNull
                            }
                        }

                        val reminderToSend = existing ?: run {
                            val newEntity = ClientReminderEntity(
                                id = 0,
                                clientName = clientName,
                                category = category,
                                telephone = phone,
                                reminderType = reminderType,
                                dueDate = dueDate,
                                sendDate = sendDate,
                                sendTime = sendTime,
                                texteSms = message,
                                smsEnvoye = true,
                                language = language,
                                firebaseKey = cloudKey,
                                synced = true
                            )
                            val insertedId = dao.insertReminder(newEntity).toInt()
                            newEntity.copy(id = insertedId)
                        }

                        val smsSender = SmsSender(applicationContext)
                        smsSender.sendReminders(listOf(reminderToSend.copy(smsEnvoye = false))) { sentId ->
                            dao.markSmsAsSent(sentId)
                            if (cloudKey.isNotBlank()) {
                                FirebaseSyncManager.markSmsSentInCloud(applicationContext, cloudKey)
                            }
                            SyncService.scheduleNextPeriodicReminder(applicationContext, reminderToSend)
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Erreur lors du traitement FCM SMS: ${e.message}", e)
                    }
                }
            }
        } finally {
            if (wakeLock?.isHeld == true) {
                try {
                    wakeLock.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    companion object {
        private const val TAG = "ComptaPocketFcmService"
    }
}
