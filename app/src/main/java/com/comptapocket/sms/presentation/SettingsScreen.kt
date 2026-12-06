package com.comptapocket.sms.presentation

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.comptapocket.sms.backup.BackupManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: ClientReminderViewModel? = null,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("comptapocket_prefs", Context.MODE_PRIVATE)

    var cabinetName by remember { mutableStateOf(prefs.getString("cabinet_name", "Bureau de Comptabilité") ?: "Bureau de Comptabilité") }
    var cabinetPhone by remember { mutableStateOf(prefs.getString("cabinet_phone", "") ?: "") }
    var serverIp by remember { mutableStateOf(prefs.getString("server_ip", "") ?: "") }
    var showAboutDialog by remember { mutableStateOf(false) }

    var autoSendEnabled by remember { mutableStateOf(prefs.getBoolean("auto_send_enabled", true)) }
    var cloudSyncEnabled by remember { mutableStateOf(prefs.getBoolean("cloud_sync_enabled", false)) }

    var dueDayEntreprise by remember { mutableStateOf(prefs.getInt("due_day_entreprise", 28).toString()) }
    var dueDayPhysique by remember { mutableStateOf(prefs.getInt("due_day_physique", 15).toString()) }
    var cnssDueDay by remember { mutableStateOf(prefs.getInt("cnss_due_day", 15).toString()) }
    var acomptesDayEntreprise by remember { mutableStateOf(prefs.getInt("acomptes_day_entreprise", 28).toString()) }
    var acomptesDayPhysique by remember { mutableStateOf(prefs.getInt("acomptes_day_physique", 25).toString()) }

    var defaultDaysBefore by remember { mutableStateOf(prefs.getInt("default_days_before", 3).toString()) }
    var defaultSendTime by remember { mutableStateOf(prefs.getString("default_send_time", "09:00") ?: "09:00") }

    val defaultMensuelle = "Bonjour [Nom], votre bureau comptable [Cabinet] vous rappelle que la date limite de votre déclaration mensuelle est fixée au [Date_Echeance]. Merci de nous faire parvenir vos documents."
    val defaultCnss = "Bonjour [Nom], rappel de votre bureau comptable [Cabinet] : la date limite de paiement des cotisations CNSS est fixée au [Date_Echeance]. Merci de régler dans les délais pour éviter toute pénalité."
    val defaultAcomptes = "Bonjour [Nom], votre bureau comptable [Cabinet] vous informe que l'échéance de l'acompte provisionnel est le [Date_Echeance]. Merci de nous contacter pour validation et dépôt."

    var templateMensuelle by remember { mutableStateOf(prefs.getString("template_mensuelle", defaultMensuelle) ?: defaultMensuelle) }
    var templateCnss by remember { mutableStateOf(prefs.getString("template_cnss", defaultCnss) ?: defaultCnss) }
    var templateAcomptes by remember { mutableStateOf(prefs.getString("template_acomptes", defaultAcomptes) ?: defaultAcomptes) }

    var smtpEmail by remember { mutableStateOf(prefs.getString("smtp_email", "") ?: "") }
    var smtpPassword by remember { mutableStateOf(prefs.getString("smtp_password", "") ?: "") }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { os ->
                    val json = viewModel?.exportDatabaseToJson() ?: "{}"
                    os.write(json.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, "Sauvegarde exportée avec succès", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Erreur sauvegarde : ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val json = context.contentResolver.openInputStream(uri)?.use { stream ->
                    stream.bufferedReader(Charsets.UTF_8).readText()
                }
                if (!json.isNullOrBlank()) {
                    viewModel?.importDatabaseFromJson(json) { _, message ->
                        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Erreur restauration : ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    var backupFolderName by remember { mutableStateOf(BackupManager.getBackupFolderDisplayName(context)) }

    val selectBackupFolderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            val newName = BackupManager.saveBackupFolderUri(context, uri)
            backupFolderName = newName
            Toast.makeText(context, "Dossier sélectionné : $newName", Toast.LENGTH_LONG).show()
            viewModel?.triggerAutoBackup()
        }
    }

    fun saveSettings() {
        prefs.edit()
            .putString("cabinet_name", cabinetName.trim())
            .putString("cabinet_phone", cabinetPhone.trim())
            .putString("server_ip", serverIp.trim())
            .putBoolean("auto_send_enabled", autoSendEnabled)
            .putBoolean("cloud_sync_enabled", cloudSyncEnabled)
            .putInt("due_day_entreprise", dueDayEntreprise.toIntOrNull() ?: 28)
            .putInt("due_day_physique", dueDayPhysique.toIntOrNull() ?: 15)
            .putInt("cnss_due_day", cnssDueDay.toIntOrNull() ?: 15)
            .putInt("acomptes_day_entreprise", acomptesDayEntreprise.toIntOrNull() ?: 28)
            .putInt("acomptes_day_physique", acomptesDayPhysique.toIntOrNull() ?: 25)
            .putInt("default_days_before", defaultDaysBefore.toIntOrNull() ?: 3)
            .putString("default_send_time", defaultSendTime.trim())
            .putString("template_mensuelle", templateMensuelle.trim())
            .putString("template_cnss", templateCnss.trim())
            .putString("template_acomptes", templateAcomptes.trim())
            .putString("smtp_email", smtpEmail.trim())
            .putString("smtp_password", smtpPassword.trim())
            .apply()
    }

    Scaffold(
        containerColor = ComptaPalette.Background,
        topBar = {
            ExecutiveTopHeader(
                title = "Paramètres",
                subtitle = "Configuration du cabinet",
                showLogo = false,
                navigationIcon = {
                    HeaderActionButton(
                        icon = Icons.Default.ArrowBack,
                        contentDescription = "Retour",
                        onClick = onBack
                    )
                },
                actions = {
                    HeaderActionButton(
                        icon = Icons.Default.Done,
                        contentDescription = "Enregistrer",
                        onClick = {
                            saveSettings()
                            Toast.makeText(context, "Paramètres enregistrés", Toast.LENGTH_SHORT).show()
                            onBack()
                        }
                    )
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Automatisation SMS
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ComptaPalette.Surface,
                border = BorderStroke(1.dp, ComptaPalette.Border),
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        SingleLineText(
                            text = "Envoi automatique des SMS",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = ComptaPalette.NavyPrimary
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Expédie les rappels automatiquement aux dates et heures programmées.",
                            fontSize = 12.sp,
                            color = ComptaPalette.TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = autoSendEnabled,
                        onCheckedChange = { autoSendEnabled = it }
                    )
                }
            }

            // 2. Identité du cabinet
            SettingsGroupCard(title = "Identité du cabinet", icon = Icons.Default.AccountBox) {
                OutlinedTextField(
                    value = cabinetName,
                    onValueChange = { cabinetName = it },
                    label = { SingleLineText("Nom du cabinet") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = cabinetPhone,
                    onValueChange = { cabinetPhone = it },
                    label = { SingleLineText("Téléphone du cabinet") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 3. Calendrier fiscal par catégorie
            SettingsGroupCard(title = "Calendrier fiscal par catégorie", icon = Icons.Default.DateRange) {
                SingleLineText(
                    text = "Déclarations mensuelles (DM)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    color = ComptaPalette.TextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = dueDayEntreprise,
                        onValueChange = { dueDayEntreprise = it.filter { c -> c.isDigit() } },
                        label = { SingleLineText("Sociétés (jour)") },
                        supportingText = { SingleLineText("Par défaut : 28") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    OutlinedTextField(
                        value = dueDayPhysique,
                        onValueChange = { dueDayPhysique = it.filter { c -> c.isDigit() } },
                        label = { SingleLineText("Physiques (jour)") },
                        supportingText = { SingleLineText("Par défaut : 15") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }

                SingleLineText(
                    text = "Cotisations sociales (CNSS)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    color = ComptaPalette.TextSecondary
                )
                OutlinedTextField(
                    value = cnssDueDay,
                    onValueChange = { cnssDueDay = it.filter { c -> c.isDigit() } },
                    label = { SingleLineText("Jour d'échéance CNSS") },
                    supportingText = { SingleLineText("Ex: 15 (Janv, Avr, Juil, Oct)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )

                SingleLineText(
                    text = "Acomptes provisionnels (AP)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    color = ComptaPalette.TextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = acomptesDayEntreprise,
                        onValueChange = { acomptesDayEntreprise = it.filter { c -> c.isDigit() } },
                        label = { SingleLineText("Sociétés (jour)") },
                        supportingText = { SingleLineText("Par défaut : 28") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    OutlinedTextField(
                        value = acomptesDayPhysique,
                        onValueChange = { acomptesDayPhysique = it.filter { c -> c.isDigit() } },
                        label = { SingleLineText("Physiques (jour)") },
                        supportingText = { SingleLineText("Par défaut : 25") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }

                SingleLineText(
                    text = "Délai et heure d'envoi par défaut",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    color = ComptaPalette.TextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = defaultDaysBefore,
                        onValueChange = { defaultDaysBefore = it.filter { c -> c.isDigit() } },
                        label = { SingleLineText("Jours avant") },
                        supportingText = { SingleLineText("Ex: 3 jours") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    OutlinedTextField(
                        value = defaultSendTime,
                        onValueChange = { defaultSendTime = it },
                        label = { SingleLineText("Heure d'envoi") },
                        supportingText = { SingleLineText("Ex: 09:00") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (viewModel != null) {
                    OutlinedButton(
                        onClick = {
                            saveSettings()
                            viewModel.realignAllClientsWithFixedSettings()
                            Toast.makeText(context, "Échéances réalignées avec succès", Toast.LENGTH_LONG).show()
                        },
                        shape = RoundedCornerShape(11.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        SingleLineText("Réaligner tous les clients", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }

            // 4. Sauvegarde & Restauration
            SettingsGroupCard(title = "Sauvegarde & restauration", icon = Icons.Default.Share) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            val timeStamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
                            createDocumentLauncher.launch("comptapocket_backup_$timeStamp.json")
                        },
                        shape = RoundedCornerShape(11.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        SingleLineText("Exporter", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }

                    OutlinedButton(
                        onClick = { openDocumentLauncher.launch(arrayOf("application/json", "*/*")) },
                        shape = RoundedCornerShape(11.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        SingleLineText("Importer", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }

                Surface(
                    color = ComptaPalette.SurfaceSubtle,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ComptaPalette.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SingleLineText(
                            text = "Dossier de sauvegarde automatique",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            color = ComptaPalette.TextPrimary
                        )
                        SingleLineText(
                            text = backupFolderName,
                            fontSize = 12.sp,
                            color = ComptaPalette.NavyPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        OutlinedButton(
                            onClick = { selectBackupFolderLauncher.launch(null) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            SingleLineText("Choisir le dossier", fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                        }
                        Text(
                            text = "5 sauvegardes automatiques sont conservées en continu (la 6ème écrase la plus ancienne).",
                            fontSize = 11.5.sp,
                            color = ComptaPalette.TextMuted
                        )
                    }
                }
            }

            // 5. Modèles SMS
            SettingsGroupCard(title = "Modèles de SMS", icon = Icons.Default.Email) {
                SingleLineText(
                    text = "Balises : [Nom], [Cabinet], [Date_Echeance]",
                    fontSize = 11.5.sp,
                    color = ComptaPalette.TextMuted
                )

                OutlinedTextField(
                    value = templateMensuelle,
                    onValueChange = { templateMensuelle = it },
                    label = { SingleLineText("Modèle DM (Mensuelle)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                )

                OutlinedTextField(
                    value = templateCnss,
                    onValueChange = { templateCnss = it },
                    label = { SingleLineText("Modèle CNSS") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                )

                OutlinedTextField(
                    value = templateAcomptes,
                    onValueChange = { templateAcomptes = it },
                    label = { SingleLineText("Modèle AP (Acomptes)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                )
            }

            // 6. Email & Réseau
            SettingsGroupCard(title = "Email & synchronisation", icon = Icons.Default.Settings) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        SingleLineText(
                            text = "Relais Cloud FCM (secours)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            color = ComptaPalette.TextPrimary
                        )
                        Text(
                            text = "Désactivé par défaut pour 0 écriture Firebase (le mode local autonome suffit).",
                            fontSize = 11.5.sp,
                            color = ComptaPalette.TextMuted
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Switch(
                        checked = cloudSyncEnabled,
                        onCheckedChange = { cloudSyncEnabled = it }
                    )
                }

                OutlinedTextField(
                    value = smtpEmail,
                    onValueChange = { smtpEmail = it },
                    label = { SingleLineText("Email Gmail expéditeur") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = smtpPassword,
                    onValueChange = { smtpPassword = it },
                    label = { SingleLineText("Mot de passe application") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = serverIp,
                    onValueChange = { serverIp = it },
                    label = { SingleLineText("Serveur local (IP:Port)") },
                    placeholder = { SingleLineText("Ex: 192.168.1.15:3000") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 7. À propos
            SettingsGroupCard(title = "Application & mises à jour", icon = Icons.Default.Info) {
                OutlinedButton(
                    onClick = { showAboutDialog = true },
                    shape = RoundedCornerShape(11.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    SingleLineText("À propos & mises à jour", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Button(
                onClick = {
                    saveSettings()
                    Toast.makeText(context, "Paramètres enregistrés", Toast.LENGTH_SHORT).show()
                    onBack()
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ComptaPalette.NavyPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                SingleLineText(
                    text = "Enregistrer les paramètres",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showAboutDialog) {
        AboutDialog(onDismiss = { showAboutDialog = false })
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ComptaPalette.Surface,
        border = BorderStroke(1.dp, ComptaPalette.Border),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = ComptaPalette.NavyPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                SingleLineText(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = ComptaPalette.TextPrimary
                )
            }
            content()
        }
    }
}
