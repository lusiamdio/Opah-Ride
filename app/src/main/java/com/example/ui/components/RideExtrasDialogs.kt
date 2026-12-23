package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.data.model.KycItem
import com.example.data.model.KycStatus
import com.example.data.model.RideChatItem
import com.example.ui.theme.InkBlack
import com.example.ui.theme.MutedGray
import com.example.ui.theme.OpahOrange
import com.example.ui.theme.OpahOrangeTint
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberTint
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldTint
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusRedTint
import com.example.ui.theme.SurfacePill

@Composable
fun KycDocumentCard(
    item: KycItem,
    status: KycStatus,
    photoUri: String?,
    onPhotoSelected: (String) -> Unit
) {
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                onPhotoSelected(uri.toString())
            }
        }
    )

    val (bg, tint, icon) = when (status) {
        KycStatus.APROVADO -> Triple(StatusEmeraldTint, StatusEmerald, Icons.Rounded.CheckCircle)
        KycStatus.EM_ANALISE -> Triple(StatusAmberTint, StatusAmber, Icons.Rounded.HourglassTop)
        KycStatus.REJEITADO -> Triple(StatusRedTint, StatusRed, Icons.Rounded.Close)
        KycStatus.PENDENTE -> Triple(SurfacePill, MutedGray, Icons.Rounded.RadioButtonUnchecked)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bg,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("kyc_${item.id}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!photoUri.isNullOrBlank()) {
                AsyncImage(
                    model = photoUri,
                    contentDescription = "Pré-visualização de ${item.title}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                )
            } else {
                Surface(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = PureWhite,
                    modifier = Modifier.size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = "Escolher foto de ${item.title}",
                            tint = OpahOrange
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall, color = InkBlack)
                Text(item.description, style = MaterialTheme.typography.bodySmall, color = MutedGray)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
                    Text(
                        text = status.labelPt,
                        style = MaterialTheme.typography.labelSmall,
                        color = tint,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Surface(
                onClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                shape = CircleShape,
                color = PureWhite,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                ) {
                    Text(
                        text = if (photoUri.isNullOrBlank()) "Anexar" else "Alterar",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkBlack,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun RideChatDialog(
    counterpartyName: String,
    messages: List<RideChatItem>,
    onSendMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember { mutableStateOf("") }
    val presets = listOf(
        "Estou na Paragem Coberta",
        "Chego em 2 minutos",
        "Qual é a cor da viatura?",
        "Já estou à sua espera"
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = PureWhite,
            shadowElevation = 16.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Chat da viagem", style = MaterialTheme.typography.titleLarge, color = InkBlack)
                        Text(counterpartyName, style = MaterialTheme.typography.bodySmall, color = MutedGray)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Fechar chat", tint = InkBlack)
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (messages.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "Envie uma mensagem rápida sem expor o seu número.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedGray
                                )
                            }
                        }
                    }
                    items(messages, key = { it.id }) { msg ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (msg.isMine) Arrangement.End else Arrangement.Start
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (msg.isMine) InkBlack else SurfacePill
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (msg.isMine) PureWhite else InkBlack
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { preset ->
                        Surface(
                            onClick = { onSendMessage(preset) },
                            shape = CircleShape,
                            color = OpahOrangeTint,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                Text(preset, style = MaterialTheme.typography.labelSmall, color = OpahOrange)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextField(
                        value = draft,
                        onValueChange = { draft = it },
                        placeholder = { Text("Escreva uma mensagem...", color = MutedGray) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = SurfacePill,
                            unfocusedContainerColor = SurfacePill,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            focusedTextColor = InkBlack,
                            unfocusedTextColor = InkBlack
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ride_chat_input")
                    )
                    Surface(
                        onClick = {
                            if (draft.isNotBlank()) {
                                val text = draft.trim()
                                draft = ""
                                onSendMessage(text)
                            }
                        },
                        shape = CircleShape,
                        color = OpahOrange,
                        modifier = Modifier.size(48.dp).testTag("ride_chat_send")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Enviar", tint = PureWhite)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TripRatingBar(
    initialStars: Int = 5,
    onSubmitRating: (Int, String) -> Unit
) {
    var stars by remember { mutableIntStateOf(initialStars.coerceIn(1, 5)) }
    var comment by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(false) }

    if (submitted) {
        Surface(shape = RoundedCornerShape(14.dp), color = StatusEmeraldTint, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StatusEmerald, modifier = Modifier.size(18.dp))
                Text("Avaliação ($stars★) guardada com sucesso!", style = MaterialTheme.typography.labelMedium, color = StatusEmerald)
            }
        }
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Avalie esta viagem", style = MaterialTheme.typography.titleSmall, color = InkBlack)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center
        ) {
            (1..5).forEach { value ->
                IconButton(
                    onClick = { stars = value },
                    modifier = Modifier.testTag("rate_star_$value")
                ) {
                    Icon(
                        imageVector = if (value <= stars) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = "$value estrelas",
                        tint = if (value <= stars) OpahOrange else MutedGray,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }
        TextField(
            value = comment,
            onValueChange = { if (it.length <= 300) comment = it },
            placeholder = { Text("Comentário opcional (máx. 300 car.)", color = MutedGray) },
            maxLines = 2,
            shape = RoundedCornerShape(14.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = SurfacePill,
                unfocusedContainerColor = SurfacePill,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                focusedTextColor = InkBlack,
                unfocusedTextColor = InkBlack
            ),
            modifier = Modifier.fillMaxWidth()
        )
        OpahridePrimaryButton(
            text = "Enviar avaliação ($stars★)",
            containerColor = InkBlack,
            onClick = {
                submitted = true
                onSubmitRating(stars, comment)
            },
            modifier = Modifier.fillMaxWidth(),
            testTag = "submit_rating_button"
        )
    }
}
