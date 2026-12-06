package com.comptapocket.sms.firebase

import android.content.Context
import android.os.Build
import android.util.Log
import com.comptapocket.sms.data.local.ClientReminderEntity
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Locale

object FirebaseSyncManager {

    private const val TAG = "FirebaseSyncManager"
    const val COLLECTION_DEVICES = "comptapocket_devices"
    const val COLLECTION_REMINDERS = "comptapocket_reminders"
    private const val DEVICE_SYNC_THROTTLE_MS = 24 * 3600_000L

    /**
     * Normalise le nom du cabinet en identifiant unique stable (ex: "Cabinet Foulen" -> "cabinet_foulen")
     * afin d'isoler hermétiquement chaque cabinet comptable.
     */
    fun cleanCabinetId(cabinetName: String): String {
        val normalized = Normalizer.normalize(cabinetName.trim(), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9_]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
        return if (normalized.isNotBlank()) normalized else "cabinet_default"
    }

    fun getCabinetId(context: Context): String {
        val prefs = context.getSharedPreferences("comptapocket_prefs", Context.MODE_PRIVATE)
        val name = prefs.getString("cabinet_name", "") ?: ""
        val computed = if (name.isNotBlank()) cleanCabinetId(name) else ""
        val saved = prefs.getString("cabinet_id", "") ?: ""
        if (computed.isNotBlank() && computed != saved) {
            prefs.edit().putString("cabinet_id", computed).apply()
            return computed
        }
        if (saved.isNotBlank()) return saved
        return computed.ifBlank { "cabinet_default" }
    }

    fun buildDeterministicDocKey(context: Context, reminderId: Int, existingKey: String? = null): String {
        if (!existingKey.isNullOrBlank() && !existingKey.matches(Regex("^reminder_\\d+_\\d+$"))) {
            return existingKey
        }
        val cabinetId = getCabinetId(context)
        return "rem_${cabinetId}_${reminderId}"
    }

    /**
     * Enregistre le Token FCM sous comptapocket_devices/{cabinetId}.
     * Bridage strict 24h : 0 écriture Firestore lors des ouvertures répétées de l'application.
     */
    fun saveDeviceToken(
        context: Context,
        token: String,
        isLicensed: Boolean = false,
        licenseKey: String = "",
        isNewActivation: Boolean = false
    ) {
        try {
            val prefs = context.getSharedPreferences("comptapocket_prefs", Context.MODE_PRIVATE)
            val rawCabinetName = (prefs.getString("cabinet_name", "") ?: "").trim()
            val actualLicensed = isLicensed || prefs.getBoolean("is_licensed", false)

            // Ne jamais polluer Firestore avant l'activation effective d'une licence
            if (!isNewActivation && (!actualLicensed || rawCabinetName.isBlank())) {
                return
            }

            val cabinetId = getCabinetId(context)
            val actualKey = if (licenseKey.isNotBlank()) licenseKey else (prefs.getString("license_key", "") ?: "")
            val nowMs = System.currentTimeMillis()

            val lastToken = prefs.getString("last_synced_fcm_token", "") ?: ""
            val lastCabId = prefs.getString("last_synced_cabinet_id", "") ?: ""
            val lastSyncAt = prefs.getLong("last_synced_device_at", 0L)
            val effectiveToken = token.ifBlank { lastToken }

            // Économie maximale du quota gratuit : pas de réécriture si inchangé depuis < 24h
            if (!isNewActivation &&
                cabinetId == lastCabId &&
                effectiveToken == lastToken &&
                (nowMs - lastSyncAt) < DEVICE_SYNC_THROTTLE_MS
            ) {
                return
            }

            val deviceData = hashMapOf<String, Any>(
                "cabinetId" to cabinetId,
                "cabinetName" to rawCabinetName,
                "deviceModel" to "${Build.MANUFACTURER} ${Build.MODEL}",
                "androidVersion" to Build.VERSION.RELEASE,
                "lastUpdated" to nowMs
            )
            if (effectiveToken.isNotBlank()) {
                deviceData["fcmToken"] = effectiveToken
            }
            if (actualKey.isNotBlank()) {
                deviceData["licenseKey"] = actualKey
            }
            if (isNewActivation) {
                deviceData["isLicensed"] = true
                deviceData["licenseActive"] = true
                deviceData["revokedAt"] = 0L
                deviceData["licenseActivatedAt"] = nowMs
            }

            FirebaseFirestore.getInstance()
                .collection(COLLECTION_DEVICES)
                .document(cabinetId)
                .set(deviceData, SetOptions.merge())
                .addOnSuccessListener {
                    prefs.edit()
                        .putString("last_synced_fcm_token", effectiveToken)
                        .putString("last_synced_cabinet_id", cabinetId)
                        .putLong("last_synced_device_at", nowMs)
                        .apply()
                    Log.i(TAG, "Profil FCM du cabinet $rawCabinetName ($cabinetId) synchronisé.")
                }
                .addOnFailureListener { e ->
                    Log.w(TAG, "Échec synchronisation profil FCM: ${e.message}")
                }
        } catch (e: Exception) {
            Log.e(TAG, "Erreur saveDeviceToken: ${e.message}")
        }
    }

    /**
     * Écoute la révocation éventuelle de licence sur comptapocket_devices/{cabinetId}.
     */
    fun listenToLicenseStatus(context: Context, onRevoked: () -> Unit): ListenerRegistration? {
        return try {
            val prefs = context.getSharedPreferences("comptapocket_prefs", Context.MODE_PRIVATE)
            if (!prefs.getBoolean("is_licensed", false)) return null
            val cabinetId = getCabinetId(context)
            if (cabinetId.isBlank() || cabinetId == "cabinet_default") return null

            FirebaseFirestore.getInstance()
                .collection(COLLECTION_DEVICES)
                .document(cabinetId)
                .addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null || !snapshot.exists()) return@addSnapshotListener
                    val isLicensedField = snapshot.getBoolean("isLicensed")
                    val licenseActiveField = snapshot.getBoolean("licenseActive")
                    if (isLicensedField == false || licenseActiveField == false) {
                        Log.w(TAG, "Licence révoquée détectée sur Firestore pour $cabinetId")
                        prefs.edit().putBoolean("is_licensed", false).apply()
                        onRevoked()
                    }
                }
        } catch (e: Exception) {
            Log.w(TAG, "Erreur listenToLicenseStatus: ${e.message}")
            null
        }
    }

    /**
     * Synchronise un rappel uniquement s'il a changé et si le relais Cloud est activé.
     * Utilise une clé déterministe rem_{cabinetId}_{id} (zéro doublon, zéro accumulation).
     */
    suspend fun syncReminderToCloud(context: Context, reminder: ClientReminderEntity): String? {
        try {
            val prefs = context.getSharedPreferences("comptapocket_prefs", Context.MODE_PRIVATE)
            if (!prefs.getBoolean("is_licensed", false)) return null
            if (!prefs.getBoolean("cloud_sync_enabled", false)) return null
            if (reminder.id <= 0 || reminder.smsEnvoye) return null

            val token = prefs.getString("fcm_token", "") ?: ""
            val cabinetId = getCabinetId(context)
            val cabinetName = prefs.getString("cabinet_name", "Cabinet Comptable") ?: "Cabinet Comptable"
            val docKey = buildDeterministicDocKey(context, reminder.id, reminder.firebaseKey)

            // Signature anti-réécriture inutile : si rien n'a changé, 0 écriture Firestore
            val stateSignature = "${reminder.clientName}|${reminder.telephone}|${reminder.category}|${reminder.reminderType}|${reminder.dueDate}|${reminder.sendDate}|${reminder.sendTime}|${reminder.texteSms.hashCode()}"
            val sigPrefKey = "cloud_sig_$docKey"
            if (prefs.getString(sigPrefKey, null) == stateSignature) {
                return docKey
            }

            val epochMs = try {
                val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                val timeStr = if (reminder.sendTime.length == 5) reminder.sendTime else "09:00"
                sdf.parse("${reminder.sendDate} $timeStr")?.time ?: System.currentTimeMillis()
            } catch (_: Exception) {
                System.currentTimeMillis()
            }

            val data = hashMapOf(
                "localId" to reminder.id,
                "cabinetId" to cabinetId,
                "cabinetName" to cabinetName,
                "clientName" to reminder.clientName,
                "category" to reminder.category,
                "telephone" to reminder.telephone,
                "email" to (reminder.email ?: ""),
                "taxId" to (reminder.taxId ?: ""),
                "reminderType" to reminder.reminderType,
                "dueDate" to reminder.dueDate,
                "sendDate" to reminder.sendDate,
                "sendTime" to reminder.sendTime,
                "texteSms" to reminder.texteSms,
                "language" to reminder.language,
                "smsEnvoye" to false,
                "reminderTimestamp" to epochMs,
                "targetFcmToken" to token,
                "updatedAt" to System.currentTimeMillis(),
                "source" to "android"
            )

            FirebaseFirestore.getInstance()
                .collection(COLLECTION_REMINDERS)
                .document(docKey)
                .set(data, SetOptions.merge())
                .await()

            prefs.edit().putString(sigPrefKey, stateSignature).apply()
            Log.i(TAG, "Rappel #${reminder.id} synchronisé sur Cloud ($docKey)")
            return docKey
        } catch (e: Exception) {
            Log.w(TAG, "Erreur syncReminderToCloud: ${e.message}")
            return null
        }
    }

    /**
     * Supprime le document de rappel Cloud une fois le SMS envoyé ou le rappel supprimé,
     * afin que comptapocket_reminders ne garde jamais d'historique mort consommant des lectures Cron.
     */
    fun markSmsSentInCloud(context: Context, docKey: String?) {
        deleteReminderFromCloud(context, docKey)
    }

    fun deleteReminderFromCloud(context: Context, docKey: String?) {
        try {
            if (docKey.isNullOrBlank()) return
            val prefs = context.getSharedPreferences("comptapocket_prefs", Context.MODE_PRIVATE)
            prefs.edit().remove("cloud_sig_$docKey").apply()
            if (!prefs.getBoolean("cloud_sync_enabled", false)) return

            FirebaseFirestore.getInstance()
                .collection(COLLECTION_REMINDERS)
                .document(docKey)
                .delete()
                .addOnSuccessListener {
                    Log.i(TAG, "Rappel Cloud nettoyé ($docKey)")
                }
        } catch (e: Exception) {
            Log.w(TAG, "Erreur nettoyage Cloud ($docKey): ${e.message}")
        }
    }
}
