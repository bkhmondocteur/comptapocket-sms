package com.comptapocket.sms.presentation

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.comptapocket.sms.backup.BackupManager
import com.comptapocket.sms.data.local.ClientCategory
import com.comptapocket.sms.data.local.ClientEntity
import com.comptapocket.sms.data.local.ClientReminderEntity
import com.comptapocket.sms.data.local.ReminderType
import com.comptapocket.sms.update.UpdateInfo
import com.comptapocket.sms.update.UpdateManager
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: ClientReminderViewModel,
    onNavigateToSettings: () -> Unit,
    initialClientForReminder: ClientEntity? = null,
    onClearInitialClient: () -> Unit = {}
) {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("comptapocket_prefs", Context.MODE_PRIVATE)
    val cabinetName = prefs.getString("cabinet_name", "Cabinet Comptable") ?: "Cabinet Comptable"

    val clientCards by viewModel.filteredClientCards.collectAsState()
    val reminders by viewModel.filteredReminders.collectAsState()
    val activeReminders by viewModel.activeReminders.collectAsState()
    val allReminders by viewModel.allReminders.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val categoryFilter by viewModel.categoryFilter.collectAsState()
    val typeFilter by viewModel.typeFilter.collectAsState()

    var showClientDialog by remember { mutableStateOf(false) }
    var editingReminder by remember { mutableStateOf<ClientReminderEntity?>(null) }
    var showBatchDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var autoUpdateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var clientCardToDelete by remember { mutableStateOf<ClientWithActions?>(null) }

    var showBackupFolderDialog by remember {
        mutableStateOf(
            !BackupManager.isBackupFolderConfigured(context) && !BackupManager.hasPromptBeenShown(context)
        )
    }

    val backupFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            val folderName = BackupManager.saveBackupFolderUri(context, uri)
            Toast.makeText(context, "Dossier sélectionné : $folderName", Toast.LENGTH_LONG).show()
            viewModel.triggerAutoBackup()
        } else {
            BackupManager.markPromptAsShown(context)
        }
    }

    LaunchedEffect(Unit) {
        try {
            val update = UpdateManager.checkUpdate()
            if (update.hasUpdate) {
                autoUpdateInfo = update
            }
        } catch (_: Exception) {
        }
    }

    var quickDateChangeTarget by remember { mutableStateOf<ClientReminderEntity?>(null) }
    var showSendConfirmDialog by remember { mutableStateOf(false) }

    LaunchedEffect(initialClientForReminder) {
        if (initialClientForReminder != null) {
            editingReminder = ClientReminderEntity(
                id = 0,
                clientName = initialClientForReminder.clientName,
                category = initialClientForReminder.category,
                telephone = initialClientForReminder.telephone,
                email = initialClientForReminder.email ?: "",
                taxId = initialClientForReminder.taxId ?: "",
                reminderType = ReminderType.DECLARATION_MENSUELLE,
                dueDate = "",
                sendDate = "",
                sendTime = "09:00",
                texteSms = "",
                smsEnvoye = false
            )
            showClientDialog = true
            onClearInitialClient()
        }
    }

    val allClientsList by viewModel.allClients.collectAsState()
    val entreprisesCount = allClientsList.count { it.category == ClientCategory.ENTREPRISE }
    val physiquesCount = allClientsList.count { it.category == ClientCategory.PERSONNE_PHYSIQUE }
    val pendingCount = activeReminders.count { !it.smsEnvoye }
    val sentCount = activeReminders.count { it.smsEnvoye }

    Scaffold(
        containerColor = ComptaPalette.Background,
        topBar = {
            ExecutiveTopHeader(
                title = "ComptaPocket SMS",
                subtitle = cabinetName,
                showLogo = true,
                actions = {
                    HeaderActionButton(
                        icon = Icons.Default.Send,
                        contentDescription = "Envoyer tout",
                        badgeCount = pendingCount,
                        enabledTint = pendingCount > 0,
                        onClick = {
                            if (pendingCount > 0) {
                                showSendConfirmDialog = true
                            } else {
                                Toast.makeText(context, "Aucun SMS en attente.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    HeaderActionButton(
                        icon = Icons.Default.Info,
                        contentDescription = "À propos",
                        onClick = { showAboutDialog = true }
                    )
                    HeaderActionButton(
                        icon = Icons.Default.Settings,
                        contentDescription = "Paramètres",
                        onClick = onNavigateToSettings
                    )
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editingReminder = null
                    showClientDialog = true
                },
                containerColor = ComptaPalette.NavyPrimary,
                contentColor = Color.White,
                shape = RoundedCornerShape(16.dp),
                icon = { Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(20.dp)) },
                text = { SingleLineText("Nouveau", fontWeight = FontWeight.Bold, fontSize = 13.5.sp) }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // 1. Bandeau KPI exécutif interactif (1 ligne stricte par libellé)
            ExecutiveKpiStrip(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                metrics = listOf(
                    KpiMetric(
                        label = "Sociétés",
                        count = entreprisesCount,
                        accentColor = ComptaPalette.EntrepriseFg,
                        selected = categoryFilter == ClientCategory.ENTREPRISE,
                        onClick = {
                            viewModel.setCategoryFilter(
                                if (categoryFilter == ClientCategory.ENTREPRISE) "ALL" else ClientCategory.ENTREPRISE
                            )
                        }
                    ),
                    KpiMetric(
                        label = "Physiques",
                        count = physiquesCount,
                        accentColor = ComptaPalette.PhysiqueFg,
                        selected = categoryFilter == ClientCategory.PERSONNE_PHYSIQUE,
                        onClick = {
                            viewModel.setCategoryFilter(
                                if (categoryFilter == ClientCategory.PERSONNE_PHYSIQUE) "ALL" else ClientCategory.PERSONNE_PHYSIQUE
                            )
                        }
                    ),
                    KpiMetric(
                        label = "Attente",
                        count = pendingCount,
                        accentColor = ComptaPalette.PendingFg
                    ),
                    KpiMetric(
                        label = "Envoyés",
                        count = sentCount,
                        accentColor = ComptaPalette.SentFg
                    )
                )
            )

            // 2. Barre de recherche compacte sur 1 ligne
            CompactSearchField(
                value = searchQuery,
                onValueChange = { viewModel.setSearchQuery(it) },
                placeholder = "Rechercher client, tél ou matricule...",
                modifier = Modifier.padding(horizontal = 12.dp)
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 3. Filtres rapides épurés côte à côte
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompactDropdownPill(
                    prefix = "Cat.",
                    selectedLabel = when (categoryFilter) {
                        ClientCategory.ENTREPRISE -> "Sociétés"
                        ClientCategory.PERSONNE_PHYSIQUE -> "Physiques"
                        else -> "Toutes"
                    },
                    options = listOf(
                        SegmentOption("ALL", "Toutes les catégories"),
                        SegmentOption(ClientCategory.ENTREPRISE, "Sociétés / Entreprises"),
                        SegmentOption(ClientCategory.PERSONNE_PHYSIQUE, "Personnes physiques")
                    ),
                    onSelect = { viewModel.setCategoryFilter(it) },
                    modifier = Modifier.weight(1f)
                )

                CompactDropdownPill(
                    prefix = "Type",
                    selectedLabel = when (typeFilter) {
                        ReminderType.DECLARATION_MENSUELLE -> "DM"
                        ReminderType.CNSS -> "CNSS"
                        ReminderType.ACOMPTES_PROVISIONNELS -> "AP"
                        ReminderType.AUTRE -> "Autre"
                        else -> "Tous"
                    },
                    options = listOf(
                        SegmentOption("ALL", "Toutes les échéances"),
                        SegmentOption(ReminderType.DECLARATION_MENSUELLE, "DM • Déclaration mensuelle"),
                        SegmentOption(ReminderType.CNSS, "CNSS • Cotisations sociales"),
                        SegmentOption(ReminderType.ACOMPTES_PROVISIONNELS, "AP • Acompte provisionnel"),
                        SegmentOption(ReminderType.AUTRE, "Autre échéance")
                    ),
                    onSelect = { viewModel.setTypeFilter(it) },
                    modifier = Modifier.weight(1f)
                )
            }

            // 4. Compteur + Action Dates groupées sur 1 ligne garantie
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SingleLineText(
                    text = "${clientCards.size} client(s) • ${reminders.size} échéance(s)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = ComptaPalette.TextSecondary,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    onClick = { showBatchDialog = true },
                    shape = RoundedCornerShape(10.dp),
                    color = ComptaPalette.NavySoft,
                    border = BorderStroke(1.dp, ComptaPalette.NavyPrimary.copy(alpha = 0.22f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.DateRange,
                            contentDescription = null,
                            tint = ComptaPalette.NavyPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        SingleLineText(
                            text = "Dates groupées",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = ComptaPalette.NavyPrimary
                        )
                    }
                }
            }

            // 5. Liste des Cartes Clients
            if (clientCards.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = ComptaPalette.Surface,
                        border = BorderStroke(1.dp, ComptaPalette.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(ComptaPalette.NavySoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.DateRange,
                                    contentDescription = null,
                                    modifier = Modifier.size(28.dp),
                                    tint = ComptaPalette.NavyPrimary
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            SingleLineText(
                                text = "Aucune échéance affichée",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = ComptaPalette.TextPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Appuyez sur « Nouveau » pour ajouter un client et planifier automatiquement ses rappels fiscaux.",
                                fontSize = 13.sp,
                                color = ComptaPalette.TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(clientCards, key = { it.clientKey }) { clientCard ->
                        ClientCard(
                            clientWithActions = clientCard,
                            onCallClient = {
                                if (clientCard.telephone.isNotBlank()) {
                                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${clientCard.telephone}"))
                                    context.startActivity(intent)
                                }
                            },
                            onEditClient = {
                                editingReminder = clientCard.reminders.firstOrNull()
                                showClientDialog = true
                            },
                            onDeleteClient = {
                                clientCardToDelete = clientCard
                            },
                            onSendSingleSms = { reminder ->
                                viewModel.sendRemindersNow(listOf(reminder)) {
                                    Toast.makeText(
                                        context,
                                        "SMS envoyé à ${reminder.clientName} (${ReminderType.getShortLabel(reminder.reminderType)})",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            onResetStatus = { reminderId ->
                                viewModel.resetSmsStatus(reminderId)
                                Toast.makeText(context, "Statut remis en attente", Toast.LENGTH_SHORT).show()
                            },
                            onQuickDateChange = { reminder ->
                                quickDateChangeTarget = reminder
                            }
                        )
                    }
                }
            }
        }
    }

    // Confirmation de suppression de carte client
    clientCardToDelete?.let { targetCard ->
        AlertDialog(
            onDismissRequest = { clientCardToDelete = null },
            shape = RoundedCornerShape(20.dp),
            containerColor = ComptaPalette.Surface,
            title = {
                SingleLineText(
                    text = "Supprimer ce client ?",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
            },
            text = {
                Text(
                    text = "Voulez-vous supprimer « ${targetCard.clientName.ifBlank { targetCard.telephone }} » et tous ses rappels programmés ?",
                    fontSize = 14.sp,
                    color = ComptaPalette.TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteRemindersForClient(targetCard.clientName, targetCard.telephone, targetCard.category)
                        Toast.makeText(context, "Client supprimé", Toast.LENGTH_SHORT).show()
                        clientCardToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ComptaPalette.DangerFg)
                ) {
                    SingleLineText("Supprimer", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { clientCardToDelete = null }) {
                    SingleLineText("Annuler")
                }
            }
        )
    }

    // Dialogue d'ajout ou d'édition d'un client
    if (showClientDialog) {
        ClientDialog(
            initialReminder = editingReminder,
            viewModel = viewModel,
            onDismiss = {
                showClientDialog = false
                editingReminder = null
            },
            onSave = { name, cat, phone, email, taxId, type, due, sendD, sendT, sms, lang ->
                if (editingReminder != null) {
                    viewModel.updateReminder(
                        id = editingReminder!!.id,
                        clientName = name,
                        category = cat,
                        telephone = phone,
                        email = email,
                        taxId = taxId,
                        reminderType = type,
                        dueDate = due,
                        sendDate = sendD,
                        sendTime = sendT,
                        texteSms = sms,
                        language = lang
                    )
                    Toast.makeText(context, "Client mis à jour", Toast.LENGTH_SHORT).show()
                } else {
                    viewModel.addReminder(
                        clientName = name,
                        category = cat,
                        telephone = phone,
                        email = email,
                        taxId = taxId,
                        reminderType = type,
                        dueDate = due,
                        sendDate = sendD,
                        sendTime = sendT,
                        texteSms = sms,
                        language = lang
                    )
                    Toast.makeText(context, "Client enregistré", Toast.LENGTH_SHORT).show()
                }
                showClientDialog = false
                editingReminder = null
            }
        )
    }

    // Dialogue de modification collective des dates d'envoi
    if (showBatchDialog) {
        BatchDateDialog(
            allReminders = allReminders,
            onDismiss = { showBatchDialog = false },
            onApplyExactDate = { targetCat, newDate, newTime ->
                viewModel.batchUpdateSendDate(targetCat, newDate, newTime)
                val label = if (targetCat == null) "tous les clients" else ClientCategory.getLabel(targetCat)
                Toast.makeText(context, "Date modifiée pour $label ($newDate à $newTime)", Toast.LENGTH_LONG).show()
            },
            onApplyShiftDays = { targetCat, days ->
                viewModel.batchShiftSendDays(targetCat, days)
                Toast.makeText(context, "Dates décalées de $days jour(s)", Toast.LENGTH_LONG).show()
            }
        )
    }

    // Dialogue rapide individuel pour changer la date d'envoi d'un client précis
    quickDateChangeTarget?.let { target ->
        val cal = Calendar.getInstance()
        var tempDate by remember { mutableStateOf(target.sendDate) }
        var tempTime by remember { mutableStateOf(target.sendTime) }

        AlertDialog(
            onDismissRequest = { quickDateChangeTarget = null },
            shape = RoundedCornerShape(20.dp),
            containerColor = ComptaPalette.Surface,
            title = {
                Column {
                    SingleLineText(
                        text = "Date d'envoi du SMS",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = ComptaPalette.TextPrimary
                    )
                    SingleLineText(
                        text = target.clientName.ifBlank { target.telephone },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = ComptaPalette.NavyPrimary
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        color = ComptaPalette.NavySoft,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SingleLineText(
                            text = "Échéance légale : ${target.dueDate}",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = ComptaPalette.NavyPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }

                    OutlinedTextField(
                        value = tempDate,
                        onValueChange = { tempDate = it },
                        label = { SingleLineText("Date d'envoi") },
                        readOnly = true,
                        singleLine = true,
                        trailingIcon = {
                            IconButton(onClick = {
                                DatePickerDialog(
                                    context,
                                    { _, y, m, d ->
                                        tempDate = String.format("%04d-%02d-%02d", y, m + 1, d)
                                    },
                                    cal.get(Calendar.YEAR),
                                    cal.get(Calendar.MONTH),
                                    cal.get(Calendar.DAY_OF_MONTH)
                                ).show()
                            }) {
                                Icon(Icons.Default.DateRange, contentDescription = null, tint = ComptaPalette.NavyPrimary)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = tempTime,
                        onValueChange = { tempTime = it },
                        label = { SingleLineText("Heure d'envoi") },
                        readOnly = true,
                        singleLine = true,
                        trailingIcon = {
                            IconButton(onClick = {
                                TimePickerDialog(
                                    context,
                                    { _, h, min ->
                                        tempTime = String.format("%02d:%02d", h, min)
                                    },
                                    9, 0, true
                                ).show()
                            }) {
                                Icon(Icons.Default.Notifications, contentDescription = null, tint = ComptaPalette.NavyPrimary)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.updateIndividualSendDate(target.id, tempDate, tempTime)
                    Toast.makeText(context, "Date d'envoi mise à jour", Toast.LENGTH_SHORT).show()
                    quickDateChangeTarget = null
                }) {
                    SingleLineText("Enregistrer", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { quickDateChangeTarget = null }) {
                    SingleLineText("Annuler")
                }
            }
        )
    }

    // Confirmation d'envoi groupé
    if (showSendConfirmDialog) {
        val pendingList = activeReminders.filter { !it.smsEnvoye }
        AlertDialog(
            onDismissRequest = { showSendConfirmDialog = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = ComptaPalette.Surface,
            title = {
                SingleLineText(
                    text = "Envoi groupé de SMS",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
            },
            text = {
                Text(
                    text = "Envoyer immédiatement les SMS aux ${pendingList.size} échéance(s) en attente via la carte SIM du téléphone ?",
                    fontSize = 14.sp,
                    color = ComptaPalette.TextSecondary
                )
            },
            confirmButton = {
                Button(onClick = {
                    showSendConfirmDialog = false
                    Toast.makeText(context, "Envoi de ${pendingList.size} SMS...", Toast.LENGTH_SHORT).show()
                    viewModel.sendRemindersNow(pendingList) {
                        Toast.makeText(context, "Tous les SMS ont été envoyés !", Toast.LENGTH_LONG).show()
                    }
                }) {
                    SingleLineText("Envoyer (${pendingList.size})", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSendConfirmDialog = false }) {
                    SingleLineText("Annuler")
                }
            }
        )
    }

    // Dialogue de choix du dossier de sauvegarde
    if (showBackupFolderDialog) {
        AlertDialog(
            onDismissRequest = {
                BackupManager.markPromptAsShown(context)
                showBackupFolderDialog = false
            },
            shape = RoundedCornerShape(20.dp),
            containerColor = ComptaPalette.Surface,
            title = {
                SingleLineText(
                    text = "Dossier de sauvegarde",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Sélectionnez un dossier sur votre téléphone pour enregistrer automatiquement vos sauvegardes clients.",
                        fontSize = 13.5.sp,
                        color = ComptaPalette.TextSecondary
                    )
                    Surface(
                        color = ComptaPalette.NavySoft,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            SingleLineText(
                                text = "Rotation automatique (5 fichiers)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = ComptaPalette.NavyPrimary
                            )
                            Text(
                                text = "Chaque ajout, modification ou suppression génère une sauvegarde. La 6ème sauvegarde remplace automatiquement la plus ancienne.",
                                fontSize = 12.sp,
                                color = ComptaPalette.TextSecondary
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBackupFolderDialog = false
                        BackupManager.markPromptAsShown(context)
                        backupFolderLauncher.launch(null)
                    }
                ) {
                    SingleLineText("Choisir un dossier", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        BackupManager.markPromptAsShown(context)
                        showBackupFolderDialog = false
                    }
                ) {
                    SingleLineText("Plus tard")
                }
            }
        )
    }

    if (showAboutDialog) {
        AboutDialog(onDismiss = { showAboutDialog = false })
    }

    if (autoUpdateInfo != null) {
        val update = autoUpdateInfo!!
        AlertDialog(
            onDismissRequest = { autoUpdateInfo = null },
            shape = RoundedCornerShape(20.dp),
            containerColor = ComptaPalette.Surface,
            title = {
                SingleLineText(
                    text = "Mise à jour v${update.latestVersion}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
            },
            text = {
                Column {
                    Text(
                        text = "Une nouvelle version de ComptaPocket SMS est disponible.",
                        fontSize = 13.5.sp,
                        color = ComptaPalette.TextSecondary
                    )
                    if (update.changelog.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            color = ComptaPalette.SurfaceSubtle,
                            border = BorderStroke(1.dp, ComptaPalette.Border),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                SingleLineText("Nouveautés", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ComptaPalette.NavyPrimary)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(update.changelog, fontSize = 12.sp, color = ComptaPalette.TextSecondary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        UpdateManager.startDownload(context, update.downloadUrl)
                        autoUpdateInfo = null
                    }
                ) {
                    SingleLineText("Télécharger", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { autoUpdateInfo = null }) {
                    SingleLineText("Plus tard")
                }
            }
        )
    }
}

@Composable
fun ClientCard(
    clientWithActions: ClientWithActions,
    onCallClient: () -> Unit,
    onEditClient: () -> Unit,
    onDeleteClient: () -> Unit,
    onSendSingleSms: (ClientReminderEntity) -> Unit,
    onResetStatus: (Int) -> Unit,
    onQuickDateChange: (ClientReminderEntity) -> Unit
) {
    val isEntreprise = clientWithActions.category == ClientCategory.ENTREPRISE
    val catFg = if (isEntreprise) ComptaPalette.EntrepriseFg else ComptaPalette.PhysiqueFg
    val catBg = if (isEntreprise) ComptaPalette.EntrepriseBg else ComptaPalette.PhysiqueBg
    val catBorder = if (isEntreprise) ComptaPalette.EntrepriseBorder else ComptaPalette.PhysiqueBorder
    val catShort = if (isEntreprise) "Société" else "Physique"

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = ComptaPalette.Surface,
        border = BorderStroke(1.dp, ComptaPalette.Border),
        shadowElevation = 1.5.dp
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // 1. En-tête Client aéré sur 1 ligne par information
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = catBg,
                    border = BorderStroke(1.dp, catBorder),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isEntreprise) Icons.Default.AccountBox else Icons.Default.Person,
                            contentDescription = null,
                            tint = catFg,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    SingleLineText(
                        text = clientWithActions.clientName.ifBlank {
                            if (isEntreprise) "Société (${clientWithActions.telephone})" else "Client (${clientWithActions.telephone})"
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = ComptaPalette.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = catBg
                        ) {
                            SingleLineText(
                                text = catShort,
                                color = catFg,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                            )
                        }
                        SingleLineText(
                            text = if (!clientWithActions.taxId.isNullOrBlank()) {
                                "${clientWithActions.telephone} • MF ${clientWithActions.taxId}"
                            } else {
                                clientWithActions.telephone
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = ComptaPalette.TextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Actions rapides compactes (Appeler / Modifier / Supprimer)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    SmallTonalIconButton(
                        icon = Icons.Default.Phone,
                        tint = ComptaPalette.SentFg,
                        bg = ComptaPalette.SentBg,
                        contentDescription = "Appeler",
                        onClick = onCallClient
                    )
                    SmallTonalIconButton(
                        icon = Icons.Default.Edit,
                        tint = ComptaPalette.NavyPrimary,
                        bg = ComptaPalette.NavySoft,
                        contentDescription = "Modifier",
                        onClick = onEditClient
                    )
                    SmallTonalIconButton(
                        icon = Icons.Default.Delete,
                        tint = ComptaPalette.DangerFg,
                        bg = ComptaPalette.DangerBg,
                        contentDescription = "Supprimer",
                        onClick = onDeleteClient
                    )
                }
            }

            if (clientWithActions.reminders.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    clientWithActions.reminders.forEach { reminder ->
                        DeclarationActionRow(
                            reminder = reminder,
                            onSendNow = { onSendSingleSms(reminder) },
                            onResetStatus = { onResetStatus(reminder.id) },
                            onQuickDateChange = { onQuickDateChange(reminder) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SmallTonalIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    bg: Color,
    contentDescription: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(9.dp),
        color = bg,
        modifier = Modifier.size(30.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
fun DeclarationActionRow(
    reminder: ClientReminderEntity,
    onSendNow: () -> Unit,
    onResetStatus: () -> Unit,
    onQuickDateChange: () -> Unit
) {
    var expandedSms by remember { mutableStateOf(false) }

    val (typeBg, typeFg, typeCode) = when (reminder.reminderType) {
        ReminderType.DECLARATION_MENSUELLE -> Triple(ComptaPalette.DmBg, ComptaPalette.DmFg, "DM")
        ReminderType.CNSS -> Triple(ComptaPalette.CnssBg, ComptaPalette.CnssFg, "CNSS")
        ReminderType.ACOMPTES_PROVISIONNELS -> Triple(ComptaPalette.ApBg, ComptaPalette.ApFg, "AP")
        else -> Triple(ComptaPalette.OtherBg, ComptaPalette.OtherFg, "Autre")
    }

    Surface(
        color = ComptaPalette.SurfaceSubtle,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, ComptaPalette.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            // Ligne 1 : Badge Type + Date d'échéance légale  |  Badge Statut (1 ligne garantie)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = typeBg,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        SingleLineText(
                            text = typeCode,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = typeFg,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    SingleLineText(
                        text = "Échéance : ${reminder.dueDate}",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ComptaPalette.TextPrimary
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Pilule de statut cliquable (réinitialisation)
                Surface(
                    onClick = onResetStatus,
                    color = if (reminder.smsEnvoye) ComptaPalette.SentBg else ComptaPalette.PendingBg,
                    border = BorderStroke(
                        1.dp,
                        if (reminder.smsEnvoye) ComptaPalette.SentBorder else ComptaPalette.PendingBorder
                    ),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (reminder.smsEnvoye) Icons.Default.CheckCircle else Icons.Default.Notifications,
                            contentDescription = null,
                            tint = if (reminder.smsEnvoye) ComptaPalette.SentFg else ComptaPalette.PendingFg,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        SingleLineText(
                            text = if (reminder.smsEnvoye) "Envoyé" else "En attente",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (reminder.smsEnvoye) ComptaPalette.SentFg else ComptaPalette.PendingFg
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Ligne 2 : Bouton Date d'envoi modifiable  |  Aperçu SMS + Envoi direct (1 ligne garantie)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    onClick = onQuickDateChange,
                    shape = RoundedCornerShape(8.dp),
                    color = ComptaPalette.NavySoft
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.DateRange,
                            contentDescription = "Modifier date d'envoi",
                            tint = ComptaPalette.NavyPrimary,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        SingleLineText(
                            text = "Envoi : ${reminder.sendDate} • ${reminder.sendTime}",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = ComptaPalette.NavyPrimary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            tint = ComptaPalette.NavyPrimary.copy(alpha = 0.75f),
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { expandedSms = !expandedSms }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SingleLineText(
                            text = "SMS",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ComptaPalette.TextSecondary
                        )
                        Icon(
                            imageVector = if (expandedSms) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = ComptaPalette.TextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }

                    if (!reminder.smsEnvoye) {
                        Surface(
                            onClick = onSendNow,
                            shape = RoundedCornerShape(8.dp),
                            color = ComptaPalette.NavyPrimary,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Send,
                                    contentDescription = "Envoyer maintenant",
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (expandedSms) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    color = ComptaPalette.Surface,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, ComptaPalette.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = reminder.texteSms,
                        fontSize = 12.sp,
                        color = ComptaPalette.TextSecondary,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
        }
    }
}
