package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocalPolice
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.model.GroundingMode
import com.example.data.model.UserRole
import com.example.ui.theme.InkBlack
import com.example.ui.theme.MutedGray
import com.example.ui.theme.OpahOrange
import com.example.ui.theme.OpahOrangeTint
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusRedTint
import com.example.ui.theme.SurfacePill
import com.google.android.gms.maps.model.LatLng
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatKz(amountKz: Int): String {
    val nf = NumberFormat.getIntegerInstance(Locale("pt", "AO"))
    return "${nf.format(amountKz).replace(',', '.')} Kz"
}

fun formatTripDate(timestampMs: Long): String {
    val sdf = SimpleDateFormat("dd MMM, HH:mm", Locale("pt", "AO"))
    return sdf.format(Date(timestampMs))
}

fun openExternalGoogleMapsNavigation(
    context: Context,
    destination: LatLng,
    label: String
) {
    val navUri = Uri.parse(
        "google.navigation:q=${destination.latitude},${destination.longitude}&mode=d"
    )
    val navIntent = Intent(Intent.ACTION_VIEW, navUri).apply {
        setPackage("com.google.android.apps.maps")
    }
    val fallbackUri = Uri.parse(
        "https://www.google.com/maps/dir/?api=1&destination=${destination.latitude},${destination.longitude}&travelmode=driving"
    )
    try {
        if (navIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(navIntent)
        } else {
            context.startActivity(Intent(Intent.ACTION_VIEW, fallbackUri))
        }
    } catch (_: Exception) {
        Toast.makeText(
            context,
            "Não foi possível abrir o Google Maps para $label.",
            Toast.LENGTH_SHORT
        ).show()
    }
}

fun openExternalUrl(context: Context, url: String) {
    val cleanUrl = url.trim()
    if (cleanUrl.isBlank()) return
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(cleanUrl))
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, "Ligação indisponível neste dispositivo.", Toast.LENGTH_SHORT).show()
    }
}

fun dialEmergency(context: Context, number: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")))
    } catch (_: Exception) {
        Toast.makeText(context, "Ligue para $number", Toast.LENGTH_SHORT).show()
    }
}

fun shareLiveLocation(context: Context, location: LatLng, roleLabel: String) {
    val link = "https://www.google.com/maps/search/?api=1&query=${location.latitude},${location.longitude}"
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(
            Intent.EXTRA_TEXT,
            "Alerta Opahride ($roleLabel): estou em Luanda nesta localização em tempo real: $link"
        )
    }
    context.startActivity(Intent.createChooser(shareIntent, "Partilhar localização"))
}

@Composable
fun OpahridePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    containerColor: Color = OpahOrange,
    contentColor: Color = PureWhite,
    testTag: String = "primary_button"
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = SurfacePill,
            disabledContentColor = MutedGray
        ),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        modifier = modifier
            .heightIn(min = 52.dp)
            .testTag(testTag)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ElevatedWhiteSearchBar(
    text: String,
    placeholder: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector = Icons.Rounded.Search,
    trailingContent: (@Composable () -> Unit)? = null,
    testTag: String = "search_bar"
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = PureWhite,
        shadowElevation = 10.dp,
        tonalElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(OpahOrangeTint),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = placeholder,
                    tint = OpahOrange,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = text.ifBlank { placeholder },
                style = MaterialTheme.typography.titleMedium,
                color = if (text.isBlank()) MutedGray else InkBlack,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (trailingContent != null) {
                Spacer(Modifier.width(8.dp))
                trailingContent()
            }
        }
    }
}

@Composable
fun SosPillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "sos_button"
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = StatusRed,
        shadowElevation = 8.dp,
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Emergency,
                contentDescription = "Emergência SOS",
                tint = PureWhite,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "SOS",
                style = MaterialTheme.typography.labelLarge,
                color = PureWhite,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
fun SosEmergencyDialog(
    role: UserRole,
    currentLocation: LatLng,
    onDismiss: () -> Unit,
    context: Context,
    onLogSosAction: (String) -> Unit = {}
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = PureWhite,
            shadowElevation = 16.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(StatusRedTint),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = StatusRed,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Emergência SOS",
                                style = MaterialTheme.typography.titleLarge,
                                color = InkBlack
                            )
                            Text(
                                text = "Apoio imediato em Luanda",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedGray
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Fechar SOS",
                            tint = InkBlack
                        )
                    }
                }

                SosActionRow(
                    icon = Icons.Rounded.LocalPolice,
                    title = "Polícia Nacional",
                    subtitle = "Linha directa 113",
                    tint = StatusRed,
                    onClick = {
                        onLogSosAction("Chamada Polícia 113")
                        dialEmergency(context, "113")
                    }
                )
                SosActionRow(
                    icon = Icons.Rounded.Call,
                    title = "Emergência Médica (INEMA)",
                    subtitle = "Linha directa 112",
                    tint = StatusRed,
                    onClick = {
                        onLogSosAction("Chamada INEMA 112")
                        dialEmergency(context, "112")
                    }
                )
                SosActionRow(
                    icon = Icons.Rounded.LocalFireDepartment,
                    title = "Bombeiros",
                    subtitle = "Linha directa 115",
                    tint = OpahOrange,
                    onClick = {
                        onLogSosAction("Chamada Bombeiros 115")
                        dialEmergency(context, "115")
                    }
                )

                OpahridePrimaryButton(
                    text = "Partilhar localização em tempo real",
                    icon = Icons.Rounded.Share,
                    containerColor = InkBlack,
                    onClick = {
                        onLogSosAction("Partilha de localização GPS")
                        shareLiveLocation(context, currentLocation, role.labelPt)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "sos_share_location"
                )

                OpahridePrimaryButton(
                    text = "Registar alerta SOS na nuvem",
                    icon = Icons.Rounded.Shield,
                    containerColor = StatusRed,
                    onClick = {
                        onLogSosAction("Alerta SOS registado manualmente")
                        Toast.makeText(context, "Alerta SOS registado no histórico da sua conta.", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "sos_log_alert"
                )
            }
        }
    }
}

@Composable
private fun SosActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = SurfacePill,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = InkBlack)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MutedGray)
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = null,
                tint = MutedGray,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun GroundingModeToggle(
    selectedMode: GroundingMode,
    onModeSelected: (GroundingMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfacePill)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        GroundingMode.entries.forEach { mode ->
            val selected = mode == selectedMode
            val bgColor by animateColorAsState(
                targetValue = if (selected) OpahOrange else Color.Transparent,
                animationSpec = spring(),
                label = "grounding_bg"
            )
            val contentColor by animateColorAsState(
                targetValue = if (selected) PureWhite else InkBlack,
                animationSpec = spring(),
                label = "grounding_fg"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(bgColor)
                    .clickable { onModeSelected(mode) }
                    .testTag("grounding_${mode.name.lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    Icon(
                        imageVector = if (mode == GroundingMode.GOOGLE_SEARCH) {
                            Icons.Rounded.Public
                        } else {
                            Icons.Rounded.Map
                        },
                        contentDescription = mode.labelPt,
                        tint = contentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = mode.labelPt,
                        style = MaterialTheme.typography.labelMedium,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun MapsHandoffChip(
    onClick: () -> Unit,
    label: String = "Google Maps",
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = PureWhite,
        shadowElevation = 6.dp,
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag("maps_handoff_button")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Navigation,
                contentDescription = "Abrir navegação no Google Maps",
                tint = OpahOrange,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = InkBlack,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun RoleAvatar(
    role: UserRole,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val res = if (role == UserRole.PASSAGEIRO) R.drawable.img_avatar_rider else R.drawable.img_avatar_driver
    Image(
        painter = painterResource(id = res),
        contentDescription = "Foto de ${role.labelPt}",
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .shadow(2.dp, CircleShape)
            .clip(CircleShape)
    )
}
