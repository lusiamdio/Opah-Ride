package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.TripReceipt
import com.example.data.model.UserRole
import com.example.data.model.WalletTransaction
import com.example.data.remote.BackendActionState
import com.example.ui.components.formatKz
import com.example.ui.components.formatTripDate
import com.example.ui.theme.InkBlack
import com.example.ui.theme.MutedGray
import com.example.ui.theme.OpahOrange
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldTint
import com.example.ui.theme.SurfacePill

@Composable
fun ActivityEarningsScreen(
    role: UserRole,
    walletBalanceKz: Int,
    trips: List<TripReceipt>,
    walletTransactions: List<WalletTransaction>,
    defaultEmail: String = "",
    emailReceiptState: BackendActionState = BackendActionState.Idle,
    onSendEmailReceipt: ((String, String) -> Unit)? = null,
    onClearEmailReceiptState: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedReceipt by remember { mutableStateOf<TripReceipt?>(null) }

    val roleTrips = remember(trips, role) {
        trips.filter { it.role == role }
    }

    val totalGrossKz = remember(roleTrips) { roleTrips.sumOf { it.grossFareKz } }
    val totalCommissionKz = remember(roleTrips) { roleTrips.sumOf { it.commissionKz } }
    val totalNetKz = remember(roleTrips) { roleTrips.sumOf { it.netDriverKz } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(PureWhite),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(
                modifier = Modifier.padding(end = 88.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (role == UserRole.PASSAGEIRO) "Viagens e Carteira" else "Ganhos e Comissões",
                    style = MaterialTheme.typography.headlineMedium,
                    color = InkBlack
                )
                Text(
                    text = if (role == UserRole.PASSAGEIRO) {
                        "Histórico real sincronizado na sua conta"
                    } else {
                        "Resumo transparente com comissão fixa de 12%"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedGray
                )
            }
        }

        if (role == UserRole.PASSAGEIRO) {
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = InkBlack,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = OpahOrange)
                            Text("Carteira Opahride", style = MaterialTheme.typography.titleSmall, color = PureWhite)
                        }
                        Text(
                            text = formatKz(walletBalanceKz),
                            style = MaterialTheme.typography.displayLarge,
                            color = PureWhite,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Info,
                                contentDescription = null,
                                tint = PureWhite.copy(alpha = 0.7f),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Os carregamentos automáticos requerem ligação certificada a gateway de pagamentos (ex.: Multicaixa Express ou Stripe).",
                                style = MaterialTheme.typography.bodySmall,
                                color = PureWhite.copy(alpha = 0.75f)
                            )
                        }
                    }
                }
            }
        } else {
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = InkBlack,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Receita líquida (${roleTrips.size} viagens)",
                            style = MaterialTheme.typography.labelMedium,
                            color = PureWhite.copy(alpha = 0.7f)
                        )
                        Text(
                            text = formatKz(totalNetKz),
                            style = MaterialTheme.typography.displayLarge,
                            color = PureWhite,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Bruto", style = MaterialTheme.typography.labelSmall, color = PureWhite.copy(alpha = 0.65f))
                                Text(formatKz(totalGrossKz), style = MaterialTheme.typography.titleSmall, color = PureWhite)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Comissão (12%)", style = MaterialTheme.typography.labelSmall, color = OpahOrange)
                                Text("- ${formatKz(totalCommissionKz)}", style = MaterialTheme.typography.titleSmall, color = OpahOrange)
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Histórico de viagens",
                style = MaterialTheme.typography.titleMedium,
                color = InkBlack
            )
        }

        if (roleTrips.isEmpty()) {
            item {
                Surface(shape = RoundedCornerShape(18.dp), color = SurfacePill, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            "Ainda não existem viagens concluídas.",
                            style = MaterialTheme.typography.titleSmall,
                            color = InkBlack
                        )
                        Text(
                            "As suas viagens reais e recibos serão guardados aqui automaticamente.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedGray
                        )
                    }
                }
            }
        } else {
            items(roleTrips, key = { it.id }) { trip ->
                Surface(
                    onClick = { selectedReceipt = trip },
                    shape = RoundedCornerShape(18.dp),
                    color = SurfacePill,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = if (role == UserRole.PASSAGEIRO) Icons.Rounded.ReceiptLong else Icons.Rounded.DirectionsCar,
                            contentDescription = null,
                            tint = OpahOrange,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${trip.pickupName} → ${trip.destinationName}", style = MaterialTheme.typography.titleSmall, color = InkBlack)
                            Text(
                                "${formatTripDate(trip.timestampMs)} · ${trip.categoryLabel} · ${trip.paymentLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedGray
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = formatKz(if (role == UserRole.PASSAGEIRO) trip.grossFareKz else trip.netDriverKz),
                                style = MaterialTheme.typography.titleSmall,
                                color = InkBlack,
                                fontWeight = FontWeight.Bold
                            )
                            Text("Ver recibo", style = MaterialTheme.typography.labelSmall, color = OpahOrange)
                        }
                    }
                }
            }
        }

        if (role == UserRole.PASSAGEIRO) {
            item {
                Spacer(Modifier.height(6.dp))
                Text("Movimentos da carteira", style = MaterialTheme.typography.titleMedium, color = InkBlack)
            }
            if (walletTransactions.isEmpty()) {
                item {
                    Surface(shape = RoundedCornerShape(16.dp), color = SurfacePill, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Sem movimentos registados.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedGray,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(walletTransactions.take(20), key = { "${it.id}_${it.timestampMs}" }) { tx ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (tx.isCredit) StatusEmeraldTint else SurfacePill,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tx.title, style = MaterialTheme.typography.bodySmall, color = InkBlack, fontWeight = FontWeight.Medium)
                                Text(formatTripDate(tx.timestampMs), style = MaterialTheme.typography.labelSmall, color = MutedGray)
                            }
                            Text(
                                text = if (tx.isCredit) "+ ${formatKz(tx.amountKz)}" else "- ${formatKz(tx.amountKz)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (tx.isCredit) StatusEmerald else InkBlack,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    selectedReceipt?.let { receipt ->
        TripReceiptDialog(
            receipt = receipt,
            defaultEmail = defaultEmail,
            emailReceiptState = emailReceiptState,
            onSendEmailReceipt = onSendEmailReceipt?.let { callback ->
                { email -> callback(receipt.id, email) }
            },
            onClearEmailReceiptState = onClearEmailReceiptState,
            onDismiss = {
                onClearEmailReceiptState()
                selectedReceipt = null
            }
        )
    }
}
