package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AiChatMessage
import com.example.data.model.AiUiState
import com.example.data.model.GroundedSource
import com.example.data.model.GroundingMode
import com.example.data.model.RadarUiState
import com.example.ui.components.GroundingModeToggle
import com.example.ui.components.openExternalUrl
import com.example.ui.theme.InkBlack
import com.example.ui.theme.MutedGray
import com.example.ui.theme.OpahOrange
import com.example.ui.theme.OpahOrangeTint
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusRedTint
import com.example.ui.theme.SurfacePill

@Composable
fun OficinaAiScreen(
    groundingMode: GroundingMode,
    aiUiState: AiUiState,
    radarUiState: RadarUiState,
    messages: List<AiChatMessage>,
    canSetDestination: Boolean = false,
    onSelectGroundingMode: (GroundingMode) -> Unit,
    onSendPrompt: (String) -> Unit,
    onRefreshRadar: () -> Unit,
    onClearHistory: () -> Unit,
    onUsePlaceAsDestination: (GroundedSource) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val searchPrompts = listOf(
        "Trânsito agora na minha zona",
        "Obras e desvios perto de mim hoje",
        "Meteorologia actual",
        "Voos no aeroporto mais próximo",
        "Eventos hoje perto de mim"
    )
    val mapsPrompts = listOf(
        "Postos de combustível perto de mim",
        "Restaurantes abertos agora",
        "Paragens seguras de recolha",
        "Cafés perto da minha localização",
        "Hospitais ou farmácias 24h"
    )
    val activeChips = if (groundingMode == GroundingMode.GOOGLE_SEARCH) searchPrompts else mapsPrompts

    LaunchedEffect(messages.size, aiUiState) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PureWhite)
            .imePadding()
    ) {
        // Header + Mutually exclusive toggle
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 88.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Oficina IA",
                        style = MaterialTheme.typography.headlineMedium,
                        color = InkBlack
                    )
                    Text(
                        text = "Assistente Gemini com fontes ao vivo",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedGray
                    )
                }
                if (messages.isNotEmpty()) {
                    IconButton(onClick = onClearHistory, modifier = Modifier.testTag("ai_clear_history")) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Limpar histórico", tint = MutedGray)
                    }
                }
            }

            // Strictly mutually exclusive Search vs Maps Grounding
            GroundingModeToggle(
                selectedMode = groundingMode,
                onModeSelected = onSelectGroundingMode
            )
        }

        // Scrollable body: Radar ao Vivo + Chat messages
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "radar_card") {
                RadarLuandaCard(
                    mode = groundingMode,
                    radarState = radarUiState,
                    canSetDestination = canSetDestination,
                    onRefresh = onRefreshRadar,
                    onOpenSource = { openExternalUrl(context, it.uri) },
                    onUsePlaceAsDestination = onUsePlaceAsDestination
                )
            }

            item(key = "quick_chips") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    activeChips.forEach { prompt ->
                        Surface(
                            onClick = { onSendPrompt(prompt) },
                            shape = CircleShape,
                            color = SurfacePill,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = prompt,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = InkBlack,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            if (messages.isEmpty() && aiUiState is AiUiState.Idle) {
                item(key = "empty_hint") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = SurfacePill,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = OpahOrange,
                                modifier = Modifier.size(30.dp)
                            )
                            Text(
                                text = if (groundingMode == GroundingMode.GOOGLE_SEARCH) {
                                    "Modo Pesquisa Google activo"
                                } else {
                                    "Modo Google Maps activo"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = InkBlack
                            )
                            Text(
                                text = if (groundingMode == GroundingMode.GOOGLE_SEARCH) {
                                    "Pergunte sobre trânsito, obras, meteorologia, voos ou eventos perto da sua localização."
                                } else {
                                    "Encontre postos, restaurantes e pontos seguros com Google Maps e defina o destino num toque."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedGray
                            )
                        }
                    }
                }
            }

            items(messages, key = { "${it.id}_${it.timestampMs}" }) { msg ->
                AiMessageBubble(
                    message = msg,
                    canSetDestination = canSetDestination,
                    onOpenSource = { openExternalUrl(context, it.uri) },
                    onUsePlaceAsDestination = onUsePlaceAsDestination
                )
            }

            // Streaming bubble
            if (aiUiState is AiUiState.Streaming) {
                item(key = "streaming_bubble") {
                    AiMessageBubble(
                        message = AiChatMessage(
                            isUser = false,
                            text = aiUiState.partialText,
                            groundingMode = aiUiState.mode
                        ),
                        onOpenSource = {}
                    )
                }
            } else if (aiUiState is AiUiState.Loading) {
                item(key = "loading_bubble") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = SurfacePill,
                        modifier = Modifier.fillMaxWidth(0.75f)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = OpahOrange,
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = "A consultar ${groundingMode.labelPt}...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedGray
                            )
                        }
                    }
                }
            } else if (aiUiState is AiUiState.Error) {
                item(key = "error_banner") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = StatusRedTint,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = StatusRed)
                            Text(
                                text = aiUiState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusRed,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }

        // Floating white elevated prompt composer
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = PureWhite,
            shadowElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            if (groundingMode == GroundingMode.GOOGLE_SEARCH) {
                                "Pergunte sobre trânsito ou eventos..."
                            } else {
                                "Procure postos ou locais no Maps..."
                            },
                            color = MutedGray
                        )
                    },
                    singleLine = true,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = PureWhite,
                        unfocusedContainerColor = PureWhite,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedTextColor = InkBlack,
                        unfocusedTextColor = InkBlack
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_prompt_input")
                )
                Surface(
                    onClick = {
                        if (inputText.isNotBlank()) {
                            val prompt = inputText
                            inputText = ""
                            onSendPrompt(prompt)
                        }
                    },
                    shape = CircleShape,
                    color = if (inputText.isNotBlank()) OpahOrange else SurfacePill,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("ai_send_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Enviar",
                            tint = if (inputText.isNotBlank()) PureWhite else MutedGray,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RadarLuandaCard(
    mode: GroundingMode,
    radarState: RadarUiState,
    canSetDestination: Boolean,
    onRefresh: () -> Unit,
    onOpenSource: (GroundedSource) -> Unit,
    onUsePlaceAsDestination: (GroundedSource) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = OpahOrangeTint,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("radar_luanda_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = OpahOrange, modifier = Modifier.size(20.dp))
                    Column {
                        Text("Radar ao Vivo", style = MaterialTheme.typography.titleMedium, color = InkBlack)
                        Text("Fonte activa: ${mode.labelPt}", style = MaterialTheme.typography.labelSmall, color = OpahOrange)
                    }
                }
                Surface(
                    onClick = onRefresh,
                    shape = CircleShape,
                    color = PureWhite,
                    shadowElevation = 2.dp,
                    modifier = Modifier.size(48.dp).testTag("radar_refresh_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (radarState is RadarUiState.Loading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = OpahOrange, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Actualizar Radar", tint = InkBlack)
                        }
                    }
                }
            }

            when (radarState) {
                RadarUiState.Idle -> {
                    Text(
                        text = "Toque em actualizar para obter um resumo ao vivo da sua zona via ${mode.labelPt}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkBlack.copy(alpha = 0.8f)
                    )
                }
                RadarUiState.Loading -> {
                    Text(
                        text = "A analisar dados em tempo real...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedGray
                    )
                }
                is RadarUiState.Ready -> {
                    Text(
                        text = radarState.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = InkBlack
                    )
                    if (radarState.searchQueries.isNotEmpty()) {
                        Text(
                            text = "Pesquisas: ${radarState.searchQueries.take(2).joinToString(" · ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedGray,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (radarState.sources.isNotEmpty()) {
                        SourceChipsRow(
                            sources = radarState.sources,
                            canSetDestination = canSetDestination,
                            onOpenSource = onOpenSource,
                            onUsePlaceAsDestination = onUsePlaceAsDestination
                        )
                    }
                }
                is RadarUiState.Error -> {
                    Text(
                        text = radarState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusRed
                    )
                }
            }
        }
    }
}

@Composable
private fun AiMessageBubble(
    message: AiChatMessage,
    canSetDestination: Boolean = false,
    onOpenSource: (GroundedSource) -> Unit,
    onUsePlaceAsDestination: (GroundedSource) -> Unit = {}
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (message.isUser) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (message.isUser) 18.dp else 4.dp,
                bottomEnd = if (message.isUser) 4.dp else 18.dp
            ),
            color = if (message.isUser) InkBlack else SurfacePill,
            modifier = Modifier.fillMaxWidth(0.90f)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!message.isUser) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (message.groundingMode == GroundingMode.GOOGLE_SEARCH) {
                                Icons.Rounded.Public
                            } else {
                                Icons.Rounded.Map
                            },
                            contentDescription = null,
                            tint = OpahOrange,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = message.groundingMode.badgePt,
                            style = MaterialTheme.typography.labelSmall,
                            color = OpahOrange,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (message.isUser) PureWhite else InkBlack
                )
            }
        }

        if (!message.isUser && message.sources.isNotEmpty()) {
            SourceChipsRow(
                sources = message.sources,
                canSetDestination = canSetDestination,
                onOpenSource = onOpenSource,
                onUsePlaceAsDestination = onUsePlaceAsDestination
            )
        }
    }
}

@Composable
private fun SourceChipsRow(
    sources: List<GroundedSource>,
    canSetDestination: Boolean,
    onOpenSource: (GroundedSource) -> Unit,
    onUsePlaceAsDestination: (GroundedSource) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        sources.take(6).forEach { src ->
            if (src.isMapsLink && canSetDestination) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PureWhite,
                    shadowElevation = 2.dp
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Surface(
                            onClick = { onOpenSource(src) },
                            shape = RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp),
                            color = PureWhite,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Map,
                                    contentDescription = "Abrir no Google Maps",
                                    tint = OpahOrange,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = src.title.take(22),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkBlack,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            onClick = { onUsePlaceAsDestination(src) },
                            shape = RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp),
                            color = OpahOrangeTint,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("ai_set_destination_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Flag,
                                    contentDescription = "Definir como destino",
                                    tint = OpahOrange,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Ir",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OpahOrange,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            } else {
                Surface(
                    onClick = { onOpenSource(src) },
                    shape = CircleShape,
                    color = PureWhite,
                    shadowElevation = 2.dp,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (src.isMapsLink) Icons.Rounded.Map else Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = OpahOrange,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = src.title.take(26),
                            style = MaterialTheme.typography.labelSmall,
                            color = InkBlack,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
