package com.comptapocket.sms.presentation

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.comptapocket.sms.data.local.ClientCategory
import com.comptapocket.sms.data.local.ClientReminderEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchDateDialog(
    allReminders: List<ClientReminderEntity>,
    onDismiss: () -> Unit,
    onApplyExactDate: (targetCategory: String?, newDate: String, newTime: String) -> Unit,
    onApplyShiftDays: (targetCategory: String?, shiftDays: Int) -> Unit
) {
    val context = LocalContext.current

    var selectedScope by remember { mutableStateOf("ALL") }
    var selectedMode by remember { mutableStateOf("EXACT_DATE") }

    val cal = Calendar.getInstance()
    val format = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    val defaultDate = format.format(cal.time)

    var exactDate by remember { mutableStateOf(defaultDate) }
    var exactTime by remember { mutableStateOf("09:00") }
    var shiftDays by remember { mutableStateOf("1") }

    val targetCount = remember(selectedScope, allReminders) {
        val pending = allReminders.filter { !it.smsEnvoye }
        when (selectedScope) {
            ClientCategory.ENTREPRISE -> pending.count { it.category == ClientCategory.ENTREPRISE }
            ClientCategory.PERSONNE_PHYSIQUE -> pending.count { it.category == ClientCategory.PERSONNE_PHYSIQUE }
            else -> pending.size
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        containerColor = ComptaPalette.Surface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Default.DateRange,
                    contentDescription = null,
                    tint = ComptaPalette.NavyPrimary,
                    modifier = Modifier.size(20.dp)
                )
                SingleLineText(
                    text = "Dates d'envoi groupées",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = ComptaPalette.TextPrimary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Catégorie cible
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SingleLineText(
                        text = "1. Catégorie cible",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = ComptaPalette.TextSecondary
                    )
                    SegmentedFilterBar(
                        options = listOf(
                            SegmentOption("ALL", "Tous"),
                            SegmentOption(ClientCategory.ENTREPRISE, "Sociétés"),
                            SegmentOption(ClientCategory.PERSONNE_PHYSIQUE, "Physiques")
                        ),
                        selectedValue = selectedScope,
                        onSelect = { selectedScope = it }
                    )
                }

                // Compteur d'échéances ciblées
                Surface(
                    color = ComptaPalette.NavySoft,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SingleLineText(
                        text = "Échéances en attente ciblées : $targetCount",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = ComptaPalette.NavyPrimary
                    )
                }

                // 2. Mode d'ajustement
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SingleLineText(
                        text = "2. Mode d'ajustement",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = ComptaPalette.TextSecondary
                    )
                    SegmentedFilterBar(
                        options = listOf(
                            SegmentOption("EXACT_DATE", "Date fixe"),
                            SegmentOption("SHIFT_DAYS", "Décaler (jours)")
                        ),
                        selectedValue = selectedMode,
                        onSelect = { selectedMode = it }
                    )
                }

                if (selectedMode == "EXACT_DATE") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = exactDate,
                            onValueChange = { exactDate = it },
                            label = { SingleLineText("Date d'envoi") },
                            modifier = Modifier.weight(1.25f),
                            singleLine = true,
                            readOnly = true,
                            trailingIcon = {
                                IconButton(onClick = {
                                    val now = Calendar.getInstance()
                                    DatePickerDialog(
                                        context,
                                        { _, y, m, d ->
                                            exactDate = String.format("%04d-%02d-%02d", y, m + 1, d)
                                        },
                                        now.get(Calendar.YEAR),
                                        now.get(Calendar.MONTH),
                                        now.get(Calendar.DAY_OF_MONTH)
                                    ).show()
                                }) {
                                    Icon(Icons.Default.DateRange, contentDescription = null)
                                }
                            }
                        )

                        OutlinedTextField(
                            value = exactTime,
                            onValueChange = { exactTime = it },
                            label = { SingleLineText("Heure") },
                            modifier = Modifier.weight(0.85f),
                            singleLine = true,
                            readOnly = true,
                            trailingIcon = {
                                IconButton(onClick = {
                                    TimePickerDialog(
                                        context,
                                        { _, h, min ->
                                            exactTime = String.format("%02d:%02d", h, min)
                                        },
                                        9, 0, true
                                    ).show()
                                }) {
                                    Icon(Icons.Default.Notifications, contentDescription = null)
                                }
                            }
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = shiftDays,
                        onValueChange = { str -> shiftDays = str.filter { it.isDigit() || it == '-' } },
                        label = { SingleLineText("Décalage en jours") },
                        placeholder = { SingleLineText("Ex: 2 ou -1") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("1" to "+1 j", "2" to "+2 j", "3" to "+3 j", "-1" to "-1 j").forEach { (valStr, label) ->
                            val active = shiftDays == valStr
                            Surface(
                                onClick = { shiftDays = valStr },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(9.dp),
                                color = if (active) ComptaPalette.NavyPrimary else ComptaPalette.SurfaceSubtle,
                                border = BorderStroke(
                                    1.dp,
                                    if (active) ComptaPalette.NavyPrimary else ComptaPalette.Border
                                )
                            ) {
                                SingleLineText(
                                    text = label,
                                    color = if (active) androidx.compose.ui.graphics.Color.White else ComptaPalette.TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val scopeParam = if (selectedScope == "ALL") null else selectedScope
                    if (selectedMode == "EXACT_DATE") {
                        onApplyExactDate(scopeParam, exactDate, exactTime)
                    } else {
                        val days = shiftDays.toIntOrNull() ?: 0
                        onApplyShiftDays(scopeParam, days)
                    }
                    onDismiss()
                },
                enabled = targetCount > 0
            ) {
                SingleLineText("Appliquer ($targetCount)", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                SingleLineText("Annuler")
            }
        }
    )
}
