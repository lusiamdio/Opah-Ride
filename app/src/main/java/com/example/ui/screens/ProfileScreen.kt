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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.OpahrideGeoUtils
import com.example.data.model.KycStatus
import com.example.data.model.SessionState
import com.example.data.model.UserRole
import com.example.data.remote.BackendActionState
import com.example.data.remote.CloudSosIncident
import com.example.ui.components.KycDocumentCard
import com.example.ui.components.OpahridePrimaryButton
import com.example.ui.components.PhoneVerificationCard
import com.example.ui.components.RoleAvatar
import com.example.ui.components.formatKz
import com.example.ui.theme.InkBlack
import com.example.ui.theme.MutedGray
import com.example.ui.theme.OpahOrange
import com.example.ui.theme.OpahOrangeTint
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldTint
import com.example.ui.theme.StatusRedTint
import com.example.ui.theme.StatusRed
import com.example.ui.theme.SurfacePill

@Composable
fun ProfileScreen(
    session: SessionState,
    onSwitchRole: (UserRole) -> Unit,
    onToggleFatigueControl: (Boolean) -> Unit,
    onResetFatigueTimer: () -> Unit,
    onOpenSos: () -> Unit,
    onSignOut: () -> Unit,
    kycPhotos: Map<String, String> = emptyMap(),
    kycStatuses: Map<String, String> = emptyMap(),
    cloudSyncStatus: String? = null,
    sosIncidents: List<CloudSosIncident> = emptyList(),
    onKycPhotoSelected: (String, String) -> Unit = { _, _ -> },
    onOpenLegal: () -> Unit = {},
    isPhoneVerified: Boolean = false,
    verifiedPhone: String = "",
    otpSentToMasked: String? = null,
    otpActionState: BackendActionState = BackendActionState.Idle,
    onRequestPhoneOtp: (String) -> Unit = {},
    onVerifyPhoneOtp: (String, String) -> Unit = { _, _ -> },
    onClearOtpState: () -> Unit = {},
    deleteAccountState: BackendActionState = BackendActionState.Idle,
    onDeleteAccount: () -> Unit = {},
    onClearDeleteAccountState: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val oppositeRole = if (session.role == UserRole.PASSAGEIRO) UserRole.MOTORISTA else UserRole.PASSAGEIRO
    var showDeleteConfirm by remember { mutableStateOf(false) }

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
                    text = "Perfil",
                    style = MaterialTheme.typography.headlineMedium,
                    color = InkBlack
                )
                Text(
                    text = if (session.role == UserRole.PASSAGEIRO) {
                        "Conta Passageiro e preferências"
                    } else {
                        "Conta Motorista, KYC e segurança"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedGray
                )
            }
        }

        // Profile Header Card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = SurfacePill,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    RoleAvatar(role = session.role, size = 64.dp)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(session.fullName.ifBlank { session.role.labelPt }, style = MaterialTheme.typography.titleLarge, color = InkBlack)
                        Text(
                            verifiedPhone.ifBlank { session.phone }.ifBlank { "Sem número verificado" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedGray
                        )
                        Surface(shape = CircleShape, color = OpahOrangeTint) {
                            Text(
                                text = session.role.labelPt,
                                style = MaterialTheme.typography.labelSmall,
                                color = OpahOrange,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        if (!cloudSyncStatus.isNullOrBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = StatusEmerald, modifier = Modifier.size(14.dp))
                                Text(cloudSyncStatus, style = MaterialTheme.typography.labelSmall, color = StatusEmerald)
                            }
                        }
                    }
                }
            }
        }

        // Quick Role Switcher (Passageiro <-> Motorista)
        item {
            OpahridePrimaryButton(
                text = "Mudar para ${oppositeRole.labelPt}",
                icon = Icons.Rounded.SwapHoriz,
                containerColor = InkBlack,
                onClick = { onSwitchRole(oppositeRole) },
                modifier = Modifier.fillMaxWidth(),
                testTag = "switch_role_button"
            )
        }

        // Angolan Phone SMS OTP Verification (via secure Cloud Functions proxy)
        item {
            PhoneVerificationCard(
                initialPhone = session.phone,
                isVerified = isPhoneVerified,
                verifiedPhone = verifiedPhone,
                otpSentToMasked = otpSentToMasked,
                actionState = otpActionState,
                onRequestOtp = onRequestPhoneOtp,
                onVerifyOtp = onVerifyPhoneOtp,
                onClearState = onClearOtpState
            )
        }

        if (session.role == UserRole.PASSAGEIRO) {
            item {
                Surface(shape = RoundedCornerShape(18.dp), color = SurfacePill, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Saldo Carteira Opahride", style = MaterialTheme.typography.labelMedium, color = MutedGray)
                            Text(formatKz(session.walletBalanceKz), style = MaterialTheme.typography.titleLarge, color = InkBlack)
                        }
                        Surface(shape = CircleShape, color = PureWhite) {
                            Text(
                                text = session.preferredPayment.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = OpahOrange,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        } else {
            // Driver KYC Checklist
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = OpahOrange, modifier = Modifier.size(20.dp))
                        Text("Checklist KYC", style = MaterialTheme.typography.titleMedium, color = InkBlack)
                    }
                    Text(
                        "${session.completedKycIds.size}/${OpahrideGeoUtils.kycChecklist.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = StatusEmerald
                    )
                }
            }
            item {
                Text(
                    text = "Anexe fotos pelo selector seguro do Android. A aprovação final é realizada pela equipa de verificação.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedGray
                )
            }
            items(OpahrideGeoUtils.kycChecklist, key = { it.id }) { item ->
                val statusName = kycStatuses[item.id]
                    ?: if (item.id in session.completedKycIds) KycStatus.APROVADO.name else KycStatus.PENDENTE.name
                val status = runCatching { KycStatus.valueOf(statusName) }.getOrDefault(KycStatus.PENDENTE)
                KycDocumentCard(
                    item = item,
                    status = status,
                    photoUri = kycPhotos[item.id],
                    onPhotoSelected = { uri -> onKycPhotoSelected(item.id, uri) }
                )
            }

            // Fatigue safety card
            item {
                Surface(shape = RoundedCornerShape(18.dp), color = OpahOrangeTint, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Controlo de fadiga (4 horas)", style = MaterialTheme.typography.titleSmall, color = InkBlack)
                                Text(
                                    "Tempo online hoje: ${session.onlineMinutesToday / 60}h ${session.onlineMinutesToday % 60}m / 4h",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedGray
                                )
                            }
                            Switch(
                                checked = session.fatigueControlEnabled,
                                onCheckedChange = onToggleFatigueControl,
                                colors = SwitchDefaults.colors(checkedThumbColor = PureWhite, checkedTrackColor = OpahOrange)
                            )
                        }
                        OpahridePrimaryButton(
                            text = "Reiniciar após pausa segura",
                            icon = Icons.Rounded.RestartAlt,
                            containerColor = PureWhite,
                            contentColor = InkBlack,
                            onClick = onResetFatigueTimer,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // SOS incident log summary
        item {
            Surface(
                onClick = onOpenSos,
                shape = RoundedCornerShape(18.dp),
                color = if (sosIncidents.isNotEmpty()) StatusRedTint else SurfacePill,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = if (sosIncidents.isNotEmpty()) StatusRed else InkBlack
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Registos SOS na conta", style = MaterialTheme.typography.titleSmall, color = InkBlack)
                        Text(
                            text = if (sosIncidents.isEmpty()) {
                                "Nenhum alerta SOS registado"
                            } else {
                                "${sosIncidents.size} registo(s) · Último: ${sosIncidents.first().actionTaken}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedGray
                        )
                    }
                }
            }
        }

        // Legal & Privacy link
        item {
            Surface(
                onClick = onOpenLegal,
                shape = RoundedCornerShape(18.dp),
                color = SurfacePill,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("open_legal_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.Policy, contentDescription = null, tint = OpahOrange)
                    Text(
                        text = "Privacidade e Termos de Utilização",
                        style = MaterialTheme.typography.titleSmall,
                        color = InkBlack,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(Icons.AutoMirrored.Rounded.ArrowForwardIos, contentDescription = null, tint = MutedGray, modifier = Modifier.size(16.dp))
                }
            }
        }

        item {
            OpahridePrimaryButton(
                text = "Abrir central de emergência SOS",
                containerColor = OpahOrange,
                onClick = onOpenSos,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            OpahridePrimaryButton(
                text = "Terminar sessão",
                icon = Icons.AutoMirrored.Rounded.Logout,
                containerColor = SurfacePill,
                contentColor = InkBlack,
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth(),
                testTag = "sign_out_button"
            )
        }

        item {
            OpahridePrimaryButton(
                text = "Eliminar conta e dados",
                icon = Icons.Rounded.DeleteForever,
                containerColor = StatusRedTint,
                contentColor = StatusRed,
                onClick = {
                    onClearDeleteAccountState()
                    showDeleteConfirm = true
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "delete_account_button"
            )
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showDeleteConfirm) {
        val isDeleting = deleteAccountState is BackendActionState.Loading
        AlertDialog(
            onDismissRequest = { if (!isDeleting) showDeleteConfirm = false },
            containerColor = PureWhite,
            title = {
                Text(
                    text = "Eliminar conta permanentemente?",
                    color = InkBlack,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Esta acção apaga o seu perfil, histórico de viagens, registos SOS, histórico de IA e a sua conta Firebase Auth. Não pode ser desfeita.",
                        color = MutedGray,
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (deleteAccountState is BackendActionState.Error) {
                        Text(
                            text = deleteAccountState.message,
                            color = StatusRed,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (isDeleting) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = StatusRed, strokeWidth = 2.dp)
                            Text("A eliminar dados...", style = MaterialTheme.typography.bodySmall, color = MutedGray)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isDeleting,
                    onClick = onDeleteAccount,
                    modifier = Modifier.testTag("confirm_delete_account_button")
                ) {
                    Text("Eliminar", color = StatusRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isDeleting,
                    onClick = {
                        onClearDeleteAccountState()
                        showDeleteConfirm = false
                    }
                ) {
                    Text("Cancelar", color = InkBlack)
                }
            }
        )
    }
}
