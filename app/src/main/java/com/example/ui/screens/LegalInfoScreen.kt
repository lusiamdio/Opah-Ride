package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.InkBlack
import com.example.ui.theme.MutedGray
import com.example.ui.theme.OpahOrange
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SurfacePill

@Composable
fun LegalInfoScreen(
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureWhite)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Voltar",
                    tint = InkBlack
                )
            }
            Text(
                text = "Privacidade e Termos",
                style = MaterialTheme.typography.titleLarge,
                color = InkBlack
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                LegalSectionCard(
                    title = "1. Localização em Tempo Real (GPS)",
                    body = "A Opahride utiliza localização precisa apenas quando está a planear uma viagem ou quando um motorista se encontra online. Durante o modo online do motorista, um serviço em primeiro plano exibe uma notificação persistente e permite parar a partilha a qualquer momento."
                )
            }
            item {
                LegalSectionCard(
                    title = "2. Documentos KYC e Privacidade",
                    body = "A selecção de documentos (BI, Carta de Condução, Livrete, Seguro e Inspecção) utiliza o selector de fotos nativo do Android sem exigir permissões amplas de armazenamento. Os dados pessoais (nome, histórico e registos SOS) são isolados por utilizador autenticado através de regras de segurança zero-trust."
                )
            }
            item {
                LegalSectionCard(
                    title = "3. Tarifas em Kwanza e Comissão de 12%",
                    body = "Os valores propostos entre passageiro e motorista são negociados em Kwanzas (Kz). A Opahride aplica uma comissão transparente de 12% sobre o valor bruto de cada viagem concluída pelo motorista."
                )
            }
            item {
                LegalSectionCard(
                    title = "4. Pagamentos e Fiscais",
                    body = "A Carteira Opahride regista apenas saldos de viagens confirmadas na sua conta. Carregamentos digitais directos requerem integração certificada com processador de pagamentos (ex.: EMIS/Multicaixa Express) e facturação electrónica conforme as normas fiscais aplicáveis."
                )
            }
            item {
                LegalSectionCard(
                    title = "5. Segurança, SOS e Controlo de Fadiga",
                    body = "O botão SOS permite contactar rapidamente a Polícia (113), Emergência Médica (112) e Bombeiros (115), partilhar a localização e registar o alerta no histórico da sua conta. O controlo de fadiga alerta motoristas após 4 horas acumuladas online."
                )
            }
            item {
                LegalSectionCard(
                    title = "6. Serviços de IA e Grounding",
                    body = "A Oficina IA e o Radar ao Vivo utilizam modelos Gemini através do Firebase AI Logic com fontes Google Search ou Google Maps em modo mutuamente exclusivo. Verifique sempre as condições reais na estrada antes de iniciar manobras."
                )
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun LegalSectionCard(title: String, body: String) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfacePill,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = OpahOrange,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = InkBlack
            )
        }
    }
}
