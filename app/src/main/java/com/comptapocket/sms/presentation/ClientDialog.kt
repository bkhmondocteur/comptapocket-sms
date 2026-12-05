package com.comptapocket.sms.presentation

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.comptapocket.sms.data.local.ClientCategory
import com.comptapocket.sms.data.local.ClientReminderEntity
import com.comptapocket.sms.data.local.ReminderType
import com.comptapocket.sms.simulation.SimulationDateManager
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientDialog(
    initialReminder: ClientReminderEntity? = null,
    viewModel: ClientReminderViewModel,
    onDismiss: () -> Unit,
    onSave: (
        clientName: String,
        category: String,
        telephone: String,
        email: String,
        taxId: String,
        reminderType: String,
        dueDate: String,
        sendDate: String,
        sendTime: String,
        texteSms: String,
        language: String
    ) -> Unit
) {
    val context = LocalContext.current

    var clientName by remember { mutableStateOf(initialReminder?.clientName ?: "") }
    var category by remember { mutableStateOf(initialReminder?.category ?: ClientCategory.ENTREPRISE) }
    var reminderType by remember { mutableStateOf(initialReminder?.reminderType ?: ReminderType.DECLARATION_MENSUELLE) }
    var telephone by remember { mutableStateOf(initialReminder?.telephone ?: "") }
    var email by remember { mutableStateOf(initialReminder?.email ?: "") }
    var taxId by remember { mutableStateOf(initialReminder?.taxId ?: "") }

    var dueDate by remember {
        mutableStateOf(
            initialReminder?.dueDate ?: viewModel.computeDefaultDueDate(category, reminderType)
        )
    }

    var sendDate by remember {
        mutableStateOf(
            initialReminder?.sendDate ?: viewModel.computeDefaultSendDate(dueDate)
        )
    }

    var sendTime by remember { mutableStateOf(initialReminder?.sendTime ?: viewModel.getDefaultSendTime()) }
    var language by remember { mutableStateOf(initialReminder?.language ?: "fr") }
    var texteSms by remember { mutableStateOf(initialReminder?.texteSms ?: "") }

    var showManualCustomization by remember { mutableStateOf(initialReminder != null) }

    LaunchedEffect(category, reminderType) {
        if (initialReminder == null) {
            val effectiveType = if (reminderType == ReminderType.PACK_COMPLET) ReminderType.DECLARATION_MENSUELLE else reminderType
            val schedule = viewModel.computeInitialSchedule(category, effectiveType)
            dueDate = schedule.dueDate
            sendDate = schedule.sendDate
            sendTime = schedule.sendTime
            texteSms = viewModel.generateSmsText(
                clientName = clientName.ifBlank { "[Nom du Client]" },
                category = category,
                reminderType = effectiveType,
                dueDate = schedule.dueDate,
                language = language
            )
        }
    }

    LaunchedEffect(clientName, dueDate, language) {
        if (initialReminder == null || texteSms.isBlank()) {
            val effectiveType = if (reminderType == ReminderType.PACK_COMPLET) ReminderType.DECLARATION_MENSUELLE else reminderType
            texteSms = viewModel.generateSmsText(
                clientName = clientName.ifBlank { "[Nom du Client]" },
                category = category,
                reminderType = effectiveType,
                dueDate = dueDate.ifBlank { "[Date Limite]" },
                language = language
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        containerColor = ComptaPalette.Surface,
        title = {
            SingleLineText(
                text = if (initialReminder == null) "Nouveau client & rappel" else "Modifier le rappel",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = ComptaPalette.TextPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. Sélecteur segmenté de catégorie sur 1 ligne
                SegmentedFilterBar(
                    options = listOf(
                        SegmentOption(ClientCategory.ENTREPRISE, "Société"),
                        SegmentOption(ClientCategory.PERSONNE_PHYSIQUE, "Pers. physique")
                    ),
                    selectedValue = category,
                    onSelect = { category = it }
                )

                // 2. Nom / Raison sociale
                OutlinedTextField(
                    value = clientName,
                    onValueChange = { clientName = it },
                    label = {
                        SingleLineText(
                            if (category == ClientCategory.ENTREPRISE) "Raison sociale *" else "Nom et prénom *"
                        )
                    },
                    leadingIcon = {
                        Icon(
                            if (category == ClientCategory.ENTREPRISE) Icons.Default.AccountBox else Icons.Default.Person,
                            contentDescription = null
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // 3. Téléphone Mobile
                OutlinedTextField(
                    value = telephone,
                    onValueChange = { telephone = it },
                    label = { SingleLineText("Téléphone mobile *") },
                    placeholder = { SingleLineText("Ex: 98123456") },
                    leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                )

                // 4. Type d'échéance (menu déroulant épuré sur 1 ligne)
                var typeDropdownExpanded by remember { mutableStateOf(false) }

                ExposedDropdownMenuBox(
                    expanded = typeDropdownExpanded,
                    onExpandedChange = { typeDropdownExpanded = !typeDropdownExpanded },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = when (reminderType) {
                            ReminderType.DECLARATION_MENSUELLE -> "DM • Déclaration mensuelle"
                            ReminderType.CNSS -> "CNSS • Cotisations sociales"
                            ReminderType.ACOMPTES_PROVISIONNELS -> "AP • Acomptes provisionnels"
                            ReminderType.PACK_COMPLET -> "Pack Complet (DM + CNSS + AP)"
                            ReminderType.AUTRE -> "Autre échéance"
                            else -> reminderType
                        },
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        label = { SingleLineText("Type d'échéance *") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeDropdownExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                        colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors()
                    )
                    ExposedDropdownMenu(
                        expanded = typeDropdownExpanded,
                        onDismissRequest = { typeDropdownExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { SingleLineText("DM • Déclaration mensuelle") },
                            onClick = {
                                reminderType = ReminderType.DECLARATION_MENSUELLE
                                typeDropdownExpanded = false
                            }
                        )
                        DropdownMenuItem(
                            text = { SingleLineText("CNSS • Cotisations sociales") },
                            onClick = {
                                reminderType = ReminderType.CNSS
                                typeDropdownExpanded = false
                            }
                        )
                        DropdownMenuItem(
                            text = { SingleLineText("AP • Acomptes provisionnels") },
                            onClick = {
                                reminderType = ReminderType.ACOMPTES_PROVISIONNELS
                                typeDropdownExpanded = false
                            }
                        )
                        if (initialReminder == null) {
                            DropdownMenuItem(
                                text = { SingleLineText("Pack Complet (DM + CNSS + AP)") },
                                onClick = {
                                    reminderType = ReminderType.PACK_COMPLET
                                    typeDropdownExpanded = false
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { SingleLineText("Autre échéance") },
                            onClick = {
                                reminderType = ReminderType.AUTRE
                                typeDropdownExpanded = false
                            }
                        )
                    }
                }

                // 5. Aperçu synthétique de la programmation
                val schedulePreview = viewModel.computeInitialSchedule(
                    category,
                    if (reminderType == ReminderType.PACK_COMPLET) ReminderType.DECLARATION_MENSUELLE else reminderType
                )

                Surface(
                    color = ComptaPalette.NavySoft,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ComptaPalette.NavyPrimary.copy(alpha = 0.18f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = ComptaPalette.NavyPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            SingleLineText(
                                text = "Planification automatique",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = ComptaPalette.NavyPrimary
                            )
                        }

                        if (reminderType == ReminderType.PACK_COMPLET) {
                            Text(
                                text = "3 rappels périodiques (DM, CNSS et AP) seront créés selon les dates de cette catégorie.",
                                fontSize = 12.sp,
                                color = ComptaPalette.TextSecondary
                            )
                        } else if (schedulePreview.shouldSendImmediately) {
                            SingleLineText(
                                text = "Envoi immédiat pour l'échéance en cours",
                                fontSize = 12.sp,
                                color = ComptaPalette.PendingFg,
                                fontWeight = FontWeight.Bold
                            )
                            SingleLineText(
                                text = "Échéance légale : $dueDate",
                                fontSize = 11.5.sp,
                                color = ComptaPalette.TextSecondary
                            )
                        } else {
                            SingleLineText(
                                text = "Échéance légale : $dueDate",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ComptaPalette.TextPrimary
                            )
                            SingleLineText(
                                text = "Envoi prévu : $sendDate à $sendTime",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = ComptaPalette.NavyPrimary
                            )
                        }
                    }
                }

                // 6. Options avancées dépliables
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showManualCustomization = !showManualCustomization }
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SingleLineText(
                        text = if (showManualCustomization) "Masquer les options" else "Options avancées (dates, SMS, MF)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = ComptaPalette.NavyPrimary
                    )
                    Icon(
                        if (showManualCustomization) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = ComptaPalette.NavyPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                if (showManualCustomization) {
                    OutlinedTextField(
                        value = taxId,
                        onValueChange = { taxId = it },
                        label = { SingleLineText("Matricule fiscal") },
                        placeholder = { SingleLineText("Ex: 1234567/A/M/000") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { SingleLineText("Adresse email") },
                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                    )

                    OutlinedTextField(
                        value = dueDate,
                        onValueChange = { dueDate = it },
                        label = { SingleLineText("Date limite") },
                        singleLine = true,
                        readOnly = true,
                        modifier = Modifier.fillMaxWidth(),
                        trailingIcon = {
                            IconButton(onClick = {
                                val cal = SimulationDateManager.getTodayCalendar()
                                DatePickerDialog(
                                    context,
                                    { _, year, month, day ->
                                        val picked = String.format("%04d-%02d-%02d", year, month + 1, day)
                                        dueDate = picked
                                        if (initialReminder == null) {
                                            sendDate = viewModel.computeDefaultSendDate(picked)
                                        }
                                    },
                                    cal.get(Calendar.YEAR),
                                    cal.get(Calendar.MONTH),
                                    cal.get(Calendar.DAY_OF_MONTH)
                                ).show()
                            }) {
                                Icon(Icons.Default.DateRange, contentDescription = "Choisir date")
                            }
                        }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = sendDate,
                            onValueChange = { sendDate = it },
                            label = { SingleLineText("Date d'envoi") },
                            singleLine = true,
                            readOnly = true,
                            modifier = Modifier.weight(1.25f),
                            trailingIcon = {
                                IconButton(onClick = {
                                    val cal = SimulationDateManager.getTodayCalendar()
                                    DatePickerDialog(
                                        context,
                                        { _, year, month, day ->
                                            sendDate = String.format("%04d-%02d-%02d", year, month + 1, day)
                                        },
                                        cal.get(Calendar.YEAR),
                                        cal.get(Calendar.MONTH),
                                        cal.get(Calendar.DAY_OF_MONTH)
                                    ).show()
                                }) {
                                    Icon(Icons.Default.DateRange, contentDescription = "Date")
                                }
                            }
                        )

                        OutlinedTextField(
                            value = sendTime,
                            onValueChange = { sendTime = it },
                            label = { SingleLineText("Heure") },
                            singleLine = true,
                            readOnly = true,
                            modifier = Modifier.weight(0.85f),
                            trailingIcon = {
                                IconButton(onClick = {
                                    TimePickerDialog(
                                        context,
                                        { _, hour, minute ->
                                            sendTime = String.format("%02d:%02d", hour, minute)
                                        },
                                        9, 0, true
                                    ).show()
                                }) {
                                    Icon(Icons.Default.Notifications, contentDescription = "Heure")
                                }
                            }
                        )
                    }

                    OutlinedTextField(
                        value = texteSms,
                        onValueChange = { texteSms = it },
                        label = { SingleLineText("Message SMS") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(115.dp),
                        supportingText = {
                            SingleLineText("${texteSms.length} car. • [Nom], [Date_Echeance], [Cabinet]")
                        }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (clientName.isNotBlank() && telephone.isNotBlank()) {
                        onSave(
                            clientName.trim(),
                            category,
                            telephone.trim(),
                            email.trim(),
                            taxId.trim(),
                            reminderType,
                            dueDate,
                            sendDate,
                            sendTime,
                            texteSms.trim(),
                            language
                        )
                    }
                },
                enabled = clientName.isNotBlank() && telephone.isNotBlank()
            ) {
                SingleLineText(
                    text = if (initialReminder == null) "Enregistrer" else "Mettre à jour",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                SingleLineText("Annuler")
            }
        }
    )
}
