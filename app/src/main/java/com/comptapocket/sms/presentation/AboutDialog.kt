package com.comptapocket.sms.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.comptapocket.sms.BuildConfig
import com.comptapocket.sms.R
import com.comptapocket.sms.update.UpdateInfo
import com.comptapocket.sms.update.UpdateManager
import kotlinx.coroutines.launch

@Composable
fun AboutDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var isChecking by remember { mutableStateOf(false) }
    var updateResult by remember { mutableStateOf<UpdateInfo?>(null) }
    var checkError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        containerColor = ComptaPalette.Surface,
        title = null,
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(6.dp))

                Box(
                    modifier = Modifier
                        .size(82.dp)
                        .clip(CircleShape)
                        .border(2.dp, ComptaPalette.GoldPrimary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.app_logo),
                        contentDescription = "Logo ComptaPocket SMS",
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                SingleLineText(
                    text = "ComptaPocket SMS",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 19.sp,
                    color = ComptaPalette.NavyPrimary
                )

                Spacer(modifier = Modifier.height(4.dp))

                Surface(
                    color = ComptaPalette.NavySoft,
                    shape = RoundedCornerShape(20.dp)
                ) {
                    SingleLineText(
                        text = "Version ${BuildConfig.VERSION_NAME} • Build ${BuildConfig.VERSION_CODE}",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = ComptaPalette.NavyPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    color = ComptaPalette.SurfaceSubtle,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ComptaPalette.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Solution professionnelle d'automatisation des rappels fiscaux (DM, AP) et sociaux (CNSS) pour cabinets comptables.",
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(12.dp),
                        color = ComptaPalette.TextSecondary
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (isChecking) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        SingleLineText("Vérification en cours...", fontSize = 12.5.sp, color = ComptaPalette.TextSecondary)
                    }
                } else if (updateResult != null) {
                    val info = updateResult!!
                    if (info.hasUpdate) {
                        Surface(
                            color = ComptaPalette.PendingBg,
                            border = BorderStroke(1.dp, ComptaPalette.PendingBorder),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Info, contentDescription = null, tint = ComptaPalette.PendingFg, modifier = Modifier.size(17.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    SingleLineText(
                                        text = "Version v${info.latestVersion} disponible",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = ComptaPalette.PendingFg
                                    )
                                }
                                if (info.changelog.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = info.changelog,
                                        fontSize = 11.5.sp,
                                        color = ComptaPalette.TextSecondary
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = { UpdateManager.startDownload(context, info.downloadUrl) },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = ComptaPalette.PendingFg)
                                ) {
                                    SingleLineText("Télécharger la mise à jour", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        Surface(
                            color = ComptaPalette.SentBg,
                            border = BorderStroke(1.dp, ComptaPalette.SentBorder),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ComptaPalette.SentFg, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                SingleLineText(
                                    text = "Application à jour (v${info.currentVersion})",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ComptaPalette.SentFg
                                )
                            }
                        }
                    }
                } else if (checkError != null) {
                    Text(
                        text = checkError ?: "",
                        fontSize = 12.sp,
                        color = ComptaPalette.DangerFg,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = {
                        isChecking = true
                        checkError = null
                        updateResult = null
                        coroutineScope.launch {
                            try {
                                updateResult = UpdateManager.checkUpdate()
                            } catch (e: Exception) {
                                checkError = "Serveur de mise à jour injoignable."
                            } finally {
                                isChecking = false
                            }
                        }
                    },
                    shape = RoundedCornerShape(11.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    SingleLineText("Vérifier les mises à jour", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                SingleLineText("Fermer", fontWeight = FontWeight.Bold)
            }
        }
    )
}
