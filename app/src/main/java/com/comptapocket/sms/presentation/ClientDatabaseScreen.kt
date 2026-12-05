package com.comptapocket.sms.presentation

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.comptapocket.sms.data.local.ClientCategory
import com.comptapocket.sms.data.local.ClientEntity
import com.comptapocket.sms.data.local.ClientReminderEntity
import com.comptapocket.sms.data.local.ReminderType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientDatabaseScreen(
    viewModel: ClientReminderViewModel,
    onNavigateToSettings: () -> Unit,
    onAddReminderForClient: (ClientEntity) -> Unit
) {
    val context = LocalContext.current
    val clients by viewModel.filteredClients.collectAsState()
    val allClients by viewModel.allClients.collectAsState()
    val allReminders by viewModel.allReminders.collectAsState()

    val searchQuery by viewModel.clientSearchQuery.collectAsState()
    val categoryFilter by viewModel.clientCategoryFilter.collectAsState()

    var showEditDialog by remember { mutableStateOf(false) }
    var editingClient by remember { mutableStateOf<ClientEntity?>(null) }
    var clientToDelete by remember { mutableStateOf<ClientEntity?>(null) }

    val totalCount = allClients.size
    val entreprisesCount = allClients.count { it.category == ClientCategory.ENTREPRISE }
    val physiquesCount = allClients.count { it.category == ClientCategory.PERSONNE_PHYSIQUE }

    Scaffold(
        containerColor = ComptaPalette.Background,
        topBar = {
            ExecutiveTopHeader(
                title = "Base Clients",
                subtitle = "$totalCount client(s) répertorié(s)",
                showLogo = true,
                actions = {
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
                    editingClient = null
                    showEditDialog = true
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
            // 1. Synthèse KPI interactive sur 1 ligne stricte
            ExecutiveKpiStrip(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                metrics = listOf(
                    KpiMetric(
                        label = "Total",
                        count = totalCount,
                        accentColor = ComptaPalette.NavyPrimary,
                        selected = categoryFilter == "ALL",
                        onClick = { viewModel.setClientCategoryFilter("ALL") }
                    ),
                    KpiMetric(
                        label = "Sociétés",
                        count = entreprisesCount,
                        accentColor = ComptaPalette.EntrepriseFg,
                        selected = categoryFilter == ClientCategory.ENTREPRISE,
                        onClick = { viewModel.setClientCategoryFilter(ClientCategory.ENTREPRISE) }
                    ),
                    KpiMetric(
                        label = "Physiques",
                        count = physiquesCount,
                        accentColor = ComptaPalette.PhysiqueFg,
                        selected = categoryFilter == ClientCategory.PERSONNE_PHYSIQUE,
                        onClick = { viewModel.setClientCategoryFilter(ClientCategory.PERSONNE_PHYSIQUE) }
                    )
                )
            )

            // 2. Barre de recherche compacte (placeholder 1 ligne garantie)
            CompactSearchField(
                value = searchQuery,
                onValueChange = { viewModel.setClientSearchQuery(it) },
                placeholder = "Rechercher nom, tél ou matricule...",
                modifier = Modifier.padding(horizontal = 12.dp)
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 3. Sélecteur segmenté 3 colonnes (aucun débordement ni mot sur 2 lignes)
            SegmentedFilterBar(
                options = listOf(
                    SegmentOption("ALL", "Tous ($totalCount)"),
                    SegmentOption(ClientCategory.ENTREPRISE, "Sociétés ($entreprisesCount)"),
                    SegmentOption(ClientCategory.PERSONNE_PHYSIQUE, "Physiques ($physiquesCount)")
                ),
                selectedValue = categoryFilter,
                onSelect = { viewModel.setClientCategoryFilter(it) },
                modifier = Modifier.padding(horizontal = 12.dp)
            )

            Spacer(modifier = Modifier.height(6.dp))

            // 4. Liste des fiches clients
            if (clients.isEmpty()) {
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
                                    Icons.Default.Person,
                                    contentDescription = null,
                                    modifier = Modifier.size(28.dp),
                                    tint = ComptaPalette.NavyPrimary
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            SingleLineText(
                                text = "Aucun client enregistré",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = ComptaPalette.TextPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Appuyez sur « Nouveau » pour ajouter une société ou une personne physique à votre annuaire.",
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
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(clients, key = { it.id }) { client ->
                        val clientReminders = allReminders.filter { rem ->
                            if (rem.category != client.category) return@filter false
                            if (client.clientName.isNotBlank() && rem.clientName.isNotBlank()) {
                                rem.clientName.trim().equals(client.clientName.trim(), ignoreCase = true)
                            } else {
                                rem.telephone.trim() == client.telephone.trim()
                            }
                        }

                        ClientDirectoryCard(
                            client = client,
                            reminders = clientReminders,
                            onEdit = {
                                editingClient = client
                                showEditDialog = true
                            },
                            onDelete = {
                                clientToDelete = client
                            },
                            onAddReminder = {
                                onAddReminderForClient(client)
                            },
                            onCall = {
                                if (client.telephone.isNotBlank()) {
                                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${client.telephone}"))
                                    context.startActivity(intent)
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        ClientDataDialog(
            client = editingClient,
            onDismiss = {
                showEditDialog = false
                editingClient = null
            },
            onSave = { name, category, phone, email, taxId, address, notes ->
                if (editingClient != null) {
                    viewModel.updateClientInDatabase(
                        id = editingClient!!.id,
                        oldName = editingClient!!.clientName,
                        oldPhone = editingClient!!.telephone,
                        oldCategory = editingClient!!.category,
                        newName = name,
                        newCategory = category,
                        newPhone = phone,
                        newEmail = email,
                        newTaxId = taxId,
                        address = address,
                        notes = notes
                    )
                    Toast.makeText(context, "Client mis à jour", Toast.LENGTH_SHORT).show()
                } else {
                    viewModel.addClientToDatabase(
                        clientName = name,
                        category = category,
                        telephone = phone,
                        email = email,
                        taxId = taxId,
                        address = address,
                        notes = notes
                    )
                    Toast.makeText(context, "Client enregistré", Toast.LENGTH_SHORT).show()
                }
                showEditDialog = false
                editingClient = null
            }
        )
    }

    clientToDelete?.let { client ->
        AlertDialog(
            onDismissRequest = { clientToDelete = null },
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
                    text = "Voulez-vous supprimer « ${client.clientName.ifBlank { client.telephone }} » de la base ainsi que toutes ses échéances programmées ?",
                    fontSize = 14.sp,
                    color = ComptaPalette.TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteClientFromDatabase(client, deleteReminders = true)
                        Toast.makeText(context, "Client et échéances supprimés", Toast.LENGTH_SHORT).show()
                        clientToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ComptaPalette.DangerFg)
                ) {
                    SingleLineText("Supprimer", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { clientToDelete = null }) {
                    SingleLineText("Annuler")
                }
            }
        )
    }
}

@Composable
fun ClientDirectoryCard(
    client: ClientEntity,
    reminders: List<ClientReminderEntity>,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAddReminder: () -> Unit,
    onCall: () -> Unit
) {
    val isEntreprise = client.category == ClientCategory.ENTREPRISE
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
            // 1. En-tête : Badge Catégorie + Nom + Coordonnées + Appel rapide
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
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
                            text = client.clientName.ifBlank {
                                if (isEntreprise) "Société sans nom" else "Personne physique"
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
                                text = if (!client.taxId.isNullOrBlank()) {
                                    "${client.telephone} • MF ${client.taxId}"
                                } else {
                                    client.telephone
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = ComptaPalette.TextSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                SmallTonalIconButton(
                    icon = Icons.Default.Phone,
                    tint = ComptaPalette.SentFg,
                    bg = ComptaPalette.SentBg,
                    contentDescription = "Appeler",
                    onClick = onCall
                )
            }

            if (!client.email.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Email,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                        tint = ComptaPalette.TextMuted
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    SingleLineText(
                        text = client.email,
                        fontSize = 12.sp,
                        color = ComptaPalette.TextSecondary
                    )
                }
            }

            // 2. Liste condensée des échéances du client (1 ligne par échéance)
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                color = ComptaPalette.SurfaceSubtle,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, ComptaPalette.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    SingleLineText(
                        text = "${reminders.size} rappel(s) enregistré(s)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = ComptaPalette.TextMuted
                    )

                    if (reminders.isEmpty()) {
                        SingleLineText(
                            text = "Aucune échéance active",
                            fontSize = 11.5.sp,
                            color = ComptaPalette.TextMuted
                        )
                    } else {
                        reminders.forEach { rem ->
                            val (tBg, tFg, tCode) = when (rem.reminderType) {
                                ReminderType.DECLARATION_MENSUELLE -> Triple(ComptaPalette.DmBg, ComptaPalette.DmFg, "DM")
                                ReminderType.CNSS -> Triple(ComptaPalette.CnssBg, ComptaPalette.CnssFg, "CNSS")
                                ReminderType.ACOMPTES_PROVISIONNELS -> Triple(ComptaPalette.ApBg, ComptaPalette.ApFg, "AP")
                                else -> Triple(ComptaPalette.OtherBg, ComptaPalette.OtherFg, "Autre")
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        color = tBg,
                                        shape = RoundedCornerShape(5.dp)
                                    ) {
                                        SingleLineText(
                                            text = tCode,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = tFg,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(7.dp))
                                    SingleLineText(
                                        text = rem.dueDate,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ComptaPalette.TextPrimary
                                    )
                                }

                                Surface(
                                    color = if (rem.smsEnvoye) ComptaPalette.SentBg else ComptaPalette.PendingBg,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    SingleLineText(
                                        text = if (rem.smsEnvoye) "Envoyé" else "En attente",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (rem.smsEnvoye) ComptaPalette.SentFg else ComptaPalette.PendingFg,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Barre d'actions inférieure épurée (1 ligne stricte)
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onAddReminder,
                    shape = RoundedCornerShape(9.dp),
                    color = ComptaPalette.NavySoft,
                    border = BorderStroke(1.dp, ComptaPalette.NavyPrimary.copy(alpha = 0.20f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = ComptaPalette.NavyPrimary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        SingleLineText(
                            text = "Nouveau rappel",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = ComptaPalette.NavyPrimary
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SmallTonalIconButton(
                        icon = Icons.Default.Edit,
                        tint = ComptaPalette.NavyPrimary,
                        bg = ComptaPalette.NavySoft,
                        contentDescription = "Modifier client",
                        onClick = onEdit
                    )
                    SmallTonalIconButton(
                        icon = Icons.Default.Delete,
                        tint = ComptaPalette.DangerFg,
                        bg = ComptaPalette.DangerBg,
                        contentDescription = "Supprimer client",
                        onClick = onDelete
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientDataDialog(
    client: ClientEntity? = null,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        category: String,
        phone: String,
        email: String?,
        taxId: String?,
        address: String?,
        notes: String?
    ) -> Unit
) {
    var name by remember { mutableStateOf(client?.clientName ?: "") }
    var category by remember { mutableStateOf(client?.category ?: ClientCategory.ENTREPRISE) }
    var phone by remember { mutableStateOf(client?.telephone ?: "") }
    var email by remember { mutableStateOf(client?.email ?: "") }
    var taxId by remember { mutableStateOf(client?.taxId ?: "") }
    var address by remember { mutableStateOf(client?.address ?: "") }
    var notes by remember { mutableStateOf(client?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        containerColor = ComptaPalette.Surface,
        title = {
            SingleLineText(
                text = if (client == null) "Nouveau client" else "Modifier le client",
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
                // Sélecteur segmenté de catégorie (1 clic direct, 0 menu déroulant lourd)
                SegmentedFilterBar(
                    options = listOf(
                        SegmentOption(ClientCategory.ENTREPRISE, "Société"),
                        SegmentOption(ClientCategory.PERSONNE_PHYSIQUE, "Pers. physique")
                    ),
                    selectedValue = category,
                    onSelect = { category = it }
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = {
                        SingleLineText(
                            if (category == ClientCategory.ENTREPRISE) "Raison sociale *" else "Nom et prénom *"
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { SingleLineText("Téléphone mobile *") },
                    placeholder = { SingleLineText("Ex: 98123456") },
                    leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                )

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
                    value = address,
                    onValueChange = { address = it },
                    label = { SingleLineText("Adresse / Ville") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { SingleLineText("Notes internes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank() && phone.isNotBlank()) {
                        onSave(name.trim(), category, phone.trim(), email.trim(), taxId.trim(), address.trim(), notes.trim())
                    }
                },
                enabled = name.isNotBlank() && phone.isNotBlank()
            ) {
                SingleLineText(
                    text = if (client == null) "Enregistrer" else "Mettre à jour",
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
