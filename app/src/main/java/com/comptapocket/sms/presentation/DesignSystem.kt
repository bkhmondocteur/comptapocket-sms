package com.comptapocket.sms.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.comptapocket.sms.R

object ComptaPalette {
    // Identité Exécutive : Bleu Marine Royal & Or Médaille
    val NavyDeep = Color(0xFF0A1D3B)
    val NavyPrimary = Color(0xFF123262)
    val NavyAccent = Color(0xFF1D4ED8)
    val NavySoft = Color(0xFFEBF2FC)

    val GoldPrimary = Color(0xFFC89623)
    val GoldLight = Color(0xFFF6E3B4)
    val GoldSurface = Color(0xFFFEF9EC)

    // Surfaces & Arrière-plans
    val Background = Color(0xFFF2F5FA)
    val Surface = Color(0xFFFFFFFF)
    val SurfaceSubtle = Color(0xFFF8FAFC)
    val SurfaceMuted = Color(0xFFE9EFF7)
    val Border = Color(0xFFE1E8F2)
    val BorderStrong = Color(0xFFCBD5E1)

    // Typographie
    val TextPrimary = Color(0xFF0F172A)
    val TextSecondary = Color(0xFF475569)
    val TextMuted = Color(0xFF64748B)

    // Catégories clients
    val EntrepriseFg = Color(0xFF1E40AF)
    val EntrepriseBg = Color(0xFFEFF6FF)
    val EntrepriseBorder = Color(0xFFBFDBFE)

    val PhysiqueFg = Color(0xFF6D28D9)
    val PhysiqueBg = Color(0xFFF5F3FF)
    val PhysiqueBorder = Color(0xFFDDD6FE)

    // Statuts d'envoi
    val SentFg = Color(0xFF15803D)
    val SentBg = Color(0xFFDCFCE7)
    val SentBorder = Color(0xFFBBF7D0)

    val PendingFg = Color(0xFFC2410C)
    val PendingBg = Color(0xFFFFEDD5)
    val PendingBorder = Color(0xFFFED7AA)

    val DangerFg = Color(0xFFB91C1C)
    val DangerBg = Color(0xFFFEE2E2)

    // Types d'échéances
    val DmFg = Color(0xFF1E40AF)
    val DmBg = Color(0xFFDBEAFE)

    val CnssFg = Color(0xFF0F766E)
    val CnssBg = Color(0xFFCCFBF1)

    val ApFg = Color(0xFFB45309)
    val ApBg = Color(0xFFFEF3C7)

    val OtherFg = Color(0xFF6D28D9)
    val OtherBg = Color(0xFFEDE9FE)
}

private val ExecutiveColorScheme = lightColorScheme(
    primary = ComptaPalette.NavyPrimary,
    onPrimary = Color.White,
    primaryContainer = ComptaPalette.NavySoft,
    onPrimaryContainer = ComptaPalette.NavyDeep,
    secondary = ComptaPalette.GoldPrimary,
    onSecondary = Color.White,
    secondaryContainer = ComptaPalette.GoldSurface,
    onSecondaryContainer = Color(0xFF3A2800),
    background = ComptaPalette.Background,
    onBackground = ComptaPalette.TextPrimary,
    surface = ComptaPalette.Surface,
    onSurface = ComptaPalette.TextPrimary,
    surfaceVariant = ComptaPalette.SurfaceMuted,
    onSurfaceVariant = ComptaPalette.TextSecondary,
    outline = ComptaPalette.BorderStrong,
    error = ComptaPalette.DangerFg,
    onError = Color.White
)

@Composable
fun ComptaPocketTheme(content: @Composable () -> Unit) {
    val currentDensity = LocalDensity.current
    // Garantit une mise en page irréprochable même si la police système Android est agrandie à 130-150%
    val controlledDensity = remember(currentDensity.density, currentDensity.fontScale) {
        Density(
            density = currentDensity.density,
            fontScale = currentDensity.fontScale.coerceIn(0.92f, 1.04f)
        )
    }

    CompositionLocalProvider(LocalDensity provides controlledDensity) {
        MaterialTheme(
            colorScheme = ExecutiveColorScheme,
            shapes = Shapes(
                extraSmall = RoundedCornerShape(8.dp),
                small = RoundedCornerShape(10.dp),
                medium = RoundedCornerShape(14.dp),
                large = RoundedCornerShape(18.dp),
                extraLarge = RoundedCornerShape(24.dp)
            ),
            content = content
        )
    }
}

/**
 * Composant texte garanti sur 1 seule ligne : aucun mot ne peut jamais être coupé sur 2 lignes.
 */
@Composable
fun SingleLineText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null,
    style: TextStyle = LocalTextStyle.current
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        textAlign = textAlign,
        style = style,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis
    )
}

/**
 * Bandeau supérieur exécutif Bleu Marine Royal & Or
 */
@Composable
fun ExecutiveTopHeader(
    title: String,
    subtitle: String,
    showLogo: Boolean = true,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.horizontalGradient(
                    colors = listOf(ComptaPalette.NavyDeep, ComptaPalette.NavyPrimary, Color(0xFF19417D))
                )
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (navigationIcon != null) {
                    navigationIcon()
                    Spacer(modifier = Modifier.width(6.dp))
                } else if (showLogo) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, ComptaPalette.GoldPrimary, CircleShape)
                            .background(Color.White.copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.app_logo),
                            contentDescription = "Logo ComptaPocket",
                            modifier = Modifier
                                .size(37.dp)
                                .clip(CircleShape)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                }

                Column(modifier = Modifier.weight(1f)) {
                    SingleLineText(
                        text = title,
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (subtitle.isNotBlank()) {
                        SingleLineText(
                            text = subtitle,
                            color = ComptaPalette.GoldLight,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                content = actions
            )
        }

        // Liseré doré subtil
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.5.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            ComptaPalette.GoldPrimary.copy(alpha = 0.25f),
                            ComptaPalette.GoldPrimary.copy(alpha = 0.75f),
                            ComptaPalette.GoldPrimary.copy(alpha = 0.25f)
                        )
                    )
                )
        )
    }
}

/**
 * Bouton d'action translucide élégant pour le bandeau exécutif
 */
@Composable
fun HeaderActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    badgeCount: Int = 0,
    enabledTint: Boolean = true
) {
    Box(contentAlignment = Alignment.TopEnd) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(11.dp),
            color = Color.White.copy(alpha = if (enabledTint) 0.14f else 0.07f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = if (enabledTint) Color.White else Color.White.copy(alpha = 0.45f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .offset(x = 3.dp, y = (-3).dp)
                    .defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
                    .clip(CircleShape)
                    .background(ComptaPalette.GoldPrimary)
                    .padding(horizontal = 3.dp),
                contentAlignment = Alignment.Center
            ) {
                SingleLineText(
                    text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

data class KpiMetric(
    val label: String,
    val count: Int,
    val accentColor: Color,
    val selected: Boolean = false,
    val onClick: (() -> Unit)? = null
)

/**
 * Bandeau horizontal de statistiques KPI épuré sur 1 ligne stricte
 */
@Composable
fun ExecutiveKpiStrip(
    metrics: List<KpiMetric>,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = ComptaPalette.Surface,
        border = BorderStroke(1.dp, ComptaPalette.Border),
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp, horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            metrics.forEachIndexed { index, metric ->
                val itemModifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (metric.selected) metric.accentColor.copy(alpha = 0.10f) else Color.Transparent)
                    .then(
                        if (metric.onClick != null) Modifier.clickable { metric.onClick.invoke() }
                        else Modifier
                    )
                    .padding(vertical = 3.dp, horizontal = 2.dp)

                Column(
                    modifier = itemModifier,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    SingleLineText(
                        text = metric.count.toString(),
                        color = metric.accentColor,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    SingleLineText(
                        text = metric.label,
                        color = if (metric.selected) metric.accentColor else ComptaPalette.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = if (metric.selected) FontWeight.Bold else FontWeight.Medium
                    )
                }

                if (index < metrics.lastIndex) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(26.dp)
                            .background(ComptaPalette.Border)
                    )
                }
            }
        }
    }
}

/**
 * Barre de recherche compacte sur 1 seule ligne garantie (jamais de placeholder multi-lignes)
 */
@Composable
fun CompactSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp),
        shape = RoundedCornerShape(13.dp),
        color = ComptaPalette.Surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (value.isNotEmpty()) ComptaPalette.NavyPrimary.copy(alpha = 0.5f) else ComptaPalette.Border
        ),
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = ComptaPalette.TextMuted,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    SingleLineText(
                        text = placeholder,
                        color = ComptaPalette.TextMuted,
                        fontSize = 13.sp
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = ComptaPalette.TextPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    cursorBrush = SolidColor(ComptaPalette.NavyPrimary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (value.isNotEmpty()) {
                IconButton(
                    onClick = { onValueChange("") },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Effacer",
                        tint = ComptaPalette.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

data class SegmentOption<T>(
    val value: T,
    val label: String
)

/**
 * Sélecteur segmenté moderne (style Fintech / Apple) garantissant chaque option sur 1 seule ligne
 */
@Composable
fun <T> SegmentedFilterBar(
    options: List<SegmentOption<T>>,
    selectedValue: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp),
        shape = RoundedCornerShape(12.dp),
        color = ComptaPalette.SurfaceMuted,
        border = BorderStroke(1.dp, ComptaPalette.Border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEach { option ->
                val isSelected = option.value == selectedValue
                Surface(
                    onClick = { onSelect(option.value) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    shape = RoundedCornerShape(9.dp),
                    color = if (isSelected) ComptaPalette.NavyPrimary else Color.Transparent,
                    shadowElevation = if (isSelected) 2.dp else 0.dp
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        SingleLineText(
                            text = option.label,
                            color = if (isSelected) Color.White else ComptaPalette.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

/**
 * Sélecteur déroulant compact sans troncature ni débordement
 */
@Composable
fun <T> CompactDropdownPill(
    prefix: String,
    selectedLabel: String,
    options: List<SegmentOption<T>>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Surface(
            onClick = { expanded = true },
            shape = RoundedCornerShape(11.dp),
            color = ComptaPalette.Surface,
            border = BorderStroke(1.dp, ComptaPalette.Border),
            shadowElevation = 0.5.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SingleLineText(
                        text = "$prefix : ",
                        color = ComptaPalette.TextMuted,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                    SingleLineText(
                        text = selectedLabel,
                        color = ComptaPalette.NavyPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = ComptaPalette.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(ComptaPalette.Surface)
        ) {
            options.forEach { item ->
                DropdownMenuItem(
                    text = {
                        SingleLineText(
                            text = item.label,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = ComptaPalette.TextPrimary
                        )
                    },
                    onClick = {
                        onSelect(item.value)
                        expanded = false
                    }
                )
            }
        }
    }
}
