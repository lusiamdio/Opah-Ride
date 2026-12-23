package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.remote.BackendActionState
import com.example.ui.theme.InkBlack
import com.example.ui.theme.MutedGray
import com.example.ui.theme.OpahOrange
import com.example.ui.theme.OpahOrangeTint
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldTint
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusRedTint
import com.example.ui.theme.SurfacePill

@Composable
fun PhoneVerificationCard(
    initialPhone: String,
    isVerified: Boolean,
    verifiedPhone: String,
    otpSentToMasked: String?,
    actionState: BackendActionState,
    onRequestOtp: (String) -> Unit,
    onVerifyOtp: (String, String) -> Unit,
    onClearState: () -> Unit,
    modifier: Modifier = Modifier
) {
    var phoneDraft by remember(initialPhone, verifiedPhone) {
        mutableStateOf(verifiedPhone.ifBlank { initialPhone })
    }
    var codeDraft by remember { mutableStateOf("") }
    var showChangePhone by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (isVerified && !showChangePhone) StatusEmeraldTint else SurfacePill,
        modifier = modifier
            .fillMaxWidth()
            .testTag("phone_verification_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isVerified) Icons.Rounded.Verified else Icons.Rounded.PhoneAndroid,
                        contentDescription = null,
                        tint = if (isVerified) StatusEmerald else OpahOrange,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Verificação SMS (Global)",
                        style = MaterialTheme.typography.titleSmall,
                        color = InkBlack
                    )
                }
                if (isVerified) {
                    Surface(shape = CircleShape, color = PureWhite) {
                        Text(
                            text = "Verificado",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusEmerald,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (isVerified && !showChangePhone) {
                Text(
                    text = "O número $verifiedPhone foi validado com segurança via servidor Opahride.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkBlack
                )
                OpahridePrimaryButton(
                    text = "Alterar número verificado",
                    containerColor = PureWhite,
                    contentColor = InkBlack,
                    onClick = {
                        showChangePhone = true
                        onClearState()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "change_verified_phone_button"
                )
            } else {
                Text(
                    text = "Introduza o número com indicativo do país (E.164). Enviado através de servidor seguro (Cloud Functions).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedGray
                )

                TextField(
                    value = phoneDraft,
                    onValueChange = {
                        phoneDraft = it.take(18)
                        if (actionState is BackendActionState.Error) onClearState()
                    },
                    placeholder = { Text("+244 / +351 / +1 ...", color = MutedGray) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(14.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = PureWhite,
                        unfocusedContainerColor = PureWhite,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedTextColor = InkBlack,
                        unfocusedTextColor = InkBlack
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("otp_phone_input")
                )

                if (otpSentToMasked != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = OpahOrangeTint,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Código de 6 dígitos enviado para $otpSentToMasked.",
                            style = MaterialTheme.typography.labelSmall,
                            color = OpahOrange,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }

                    TextField(
                        value = codeDraft,
                        onValueChange = { next ->
                            codeDraft = next.filter { it.isDigit() }.take(6)
                        },
                        placeholder = { Text("Código OTP (6 dígitos)", color = MutedGray) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        shape = RoundedCornerShape(14.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = PureWhite,
                            unfocusedContainerColor = PureWhite,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            focusedTextColor = InkBlack,
                            unfocusedTextColor = InkBlack
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("otp_code_input")
                    )

                    OpahridePrimaryButton(
                        text = if (actionState is BackendActionState.Loading) "A validar..." else "Confirmar código OTP",
                        icon = Icons.Rounded.Verified,
                        enabled = codeDraft.length == 6 && actionState !is BackendActionState.Loading,
                        onClick = { onVerifyOtp(phoneDraft, codeDraft) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "verify_otp_button"
                    )
                }

                OpahridePrimaryButton(
                    text = if (actionState is BackendActionState.Loading && otpSentToMasked == null) {
                        "A enviar SMS..."
                    } else if (otpSentToMasked != null) {
                        "Reenviar código SMS"
                    } else {
                        "Enviar código OTP"
                    },
                    icon = Icons.Rounded.Sms,
                    containerColor = if (otpSentToMasked == null) OpahOrange else PureWhite,
                    contentColor = if (otpSentToMasked == null) PureWhite else InkBlack,
                    enabled = actionState !is BackendActionState.Loading,
                    onClick = { onRequestOtp(phoneDraft) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "send_otp_button"
                )
            }

            BackendFeedbackBanner(state = actionState)
        }
    }
}

@Composable
fun EmailReceiptSection(
    defaultEmail: String,
    actionState: BackendActionState,
    onSendEmail: (String) -> Unit,
    onClearState: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    var emailDraft by remember(defaultEmail) { mutableStateOf(defaultEmail) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!expanded && actionState !is BackendActionState.Success) {
            OpahridePrimaryButton(
                text = "Enviar recibo por email",
                icon = Icons.Rounded.Email,
                containerColor = SurfacePill,
                contentColor = InkBlack,
                onClick = {
                    expanded = true
                    onClearState()
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "open_email_receipt_button"
            )
        } else {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SurfacePill,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Enviar recibo seguro por email",
                        style = MaterialTheme.typography.labelLarge,
                        color = InkBlack
                    )
                    TextField(
                        value = emailDraft,
                        onValueChange = {
                            emailDraft = it.take(254)
                            if (actionState is BackendActionState.Error) onClearState()
                        },
                        placeholder = { Text("nome@exemplo.ao", color = MutedGray) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        shape = RoundedCornerShape(12.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = PureWhite,
                            unfocusedContainerColor = PureWhite,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            focusedTextColor = InkBlack,
                            unfocusedTextColor = InkBlack
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("receipt_email_input")
                    )

                    if (actionState is BackendActionState.Loading) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(
                                color = OpahOrange,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        OpahridePrimaryButton(
                            text = "Confirmar envio",
                            icon = Icons.Rounded.Email,
                            containerColor = InkBlack,
                            enabled = emailDraft.isNotBlank(),
                            onClick = { onSendEmail(emailDraft) },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "send_email_receipt_button"
                        )
                    }
                }
            }
        }

        BackendFeedbackBanner(state = actionState)
    }
}

@Composable
private fun BackendFeedbackBanner(state: BackendActionState) {
    when (state) {
        is BackendActionState.Success -> {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = StatusEmeraldTint,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StatusEmerald, modifier = Modifier.size(16.dp))
                    Text(state.message, style = MaterialTheme.typography.bodySmall, color = StatusEmerald)
                }
            }
        }
        is BackendActionState.Error -> {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = StatusRedTint,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = StatusRed, modifier = Modifier.size(16.dp))
                    Text(state.message, style = MaterialTheme.typography.bodySmall, color = StatusRed)
                }
            }
        }
        else -> Unit
    }
}
