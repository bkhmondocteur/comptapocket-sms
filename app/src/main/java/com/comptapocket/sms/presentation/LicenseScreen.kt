package com.comptapocket.sms.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.comptapocket.sms.R
import java.security.MessageDigest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LicenseScreen(onLicenseValid: (String, String) -> Unit) {
    var cabinetName by remember { mutableStateOf("") }
    var licenseKey by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ComptaPalette.NavyDeep, ComptaPalette.NavyPrimary, ComptaPalette.Background)
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(110.dp)
                    .clip(CircleShape)
                    .border(2.5.dp, ComptaPalette.GoldPrimary, CircleShape)
                    .background(Color.White.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.app_logo),
                    contentDescription = "Logo ComptaPocket SMS",
                    modifier = Modifier
                        .size(102.dp)
                        .clip(CircleShape)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            SingleLineText(
                text = "ComptaPocket SMS",
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )

            Spacer(modifier = Modifier.height(4.dp))

            SingleLineText(
                text = "Gestion fiscale & rappels automatiques",
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                color = ComptaPalette.GoldLight
            )

            Spacer(modifier = Modifier.height(26.dp))

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = ComptaPalette.Surface,
                border = BorderStroke(1.dp, ComptaPalette.Border),
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SingleLineText(
                        text = "Activation du cabinet",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = ComptaPalette.TextPrimary
                    )

                    OutlinedTextField(
                        value = cabinetName,
                        onValueChange = { cabinetName = it },
                        label = { SingleLineText("Nom du cabinet") },
                        placeholder = { SingleLineText("Ex: Cabinet Foulen") },
                        leadingIcon = { Icon(Icons.Default.AccountBox, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = licenseKey,
                        onValueChange = { licenseKey = it },
                        label = { SingleLineText("Clé de licence") },
                        placeholder = { SingleLineText("XXXX-XXXX-XXXX-XXXX") },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (errorMessage.isNotEmpty()) {
                        Surface(
                            color = ComptaPalette.DangerBg,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage,
                                color = ComptaPalette.DangerFg,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Button(
                        onClick = {
                            if (validateLicense(cabinetName, licenseKey)) {
                                errorMessage = ""
                                onLicenseValid(cabinetName.trim().uppercase(), licenseKey.trim().uppercase())
                            } else {
                                errorMessage = "Clé de licence invalide pour ce cabinet."
                            }
                        },
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ComptaPalette.NavyPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        SingleLineText(
                            text = "Activer la licence",
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

fun validateLicense(name: String, enteredKey: String): Boolean {
    val clean = name.trim().uppercase()
    val cleanKey = enteredKey.trim().uppercase()
    if (clean.isEmpty() || cleanKey.isEmpty()) return false

    val salts = listOf("COMPTA_SEC_2026", "MEDWIN_SEC_2026")
    for (salt in salts) {
        try {
            val raw = clean + salt
            val bytes = MessageDigest.getInstance("MD5").digest(raw.toByteArray(Charsets.UTF_8))
            val md5Hex = bytes.joinToString("") { "%02x".format(it) }.uppercase()
            val keyBase = md5Hex.take(16)
            val expectedKey = "${keyBase.substring(0, 4)}-${keyBase.substring(4, 8)}-${keyBase.substring(8, 12)}-${keyBase.substring(12, 16)}"
            if (cleanKey == expectedKey) return true
        } catch (e: Exception) {
        }
    }
    return false
}
