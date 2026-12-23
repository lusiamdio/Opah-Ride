package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.UserRole
import com.example.ui.components.OpahridePrimaryButton
import com.example.ui.theme.InkBlack
import com.example.ui.theme.MutedGray
import com.example.ui.theme.OpahOrange
import com.example.ui.theme.OpahOrangeTint
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusRed
import com.example.ui.theme.SurfacePill

@Composable
fun LoginScreen(
    selectedRole: UserRole,
    isLoading: Boolean,
    errorMessage: String?,
    onSelectRole: (UserRole) -> Unit,
    onGoogleSignIn: () -> Unit,
    onOpenLegal: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PureWhite)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Minimalist Luanda Marginal hero artwork fading softly into pure white
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_luanda_hero),
                    contentDescription = "Marginal de Luanda",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    PureWhite.copy(alpha = 0.35f),
                                    PureWhite
                                )
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(OpahOrange),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "O",
                            style = MaterialTheme.typography.headlineMedium,
                            color = PureWhite,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Text(
                        text = "Opahride",
                        style = MaterialTheme.typography.headlineLarge,
                        color = InkBlack,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Mobilidade em Luanda, ao seu ritmo.",
                        style = MaterialTheme.typography.headlineMedium,
                        color = InkBlack
                    )
                    Text(
                        text = "Escolha o seu perfil e inicie sessão segura com Google para sincronizar viagens, chat e segurança SOS na nuvem.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedGray
                    )
                }

                // Unified Role Selector (Passageiro / Motorista)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfacePill)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    UserRole.entries.forEach { role ->
                        val active = role == selectedRole
                        val bg by animateColorAsState(
                            if (active) InkBlack else Color.Transparent,
                            animationSpec = spring(),
                            label = "role_bg"
                        )
                        val fg by animateColorAsState(
                            if (active) PureWhite else InkBlack,
                            animationSpec = spring(),
                            label = "role_fg"
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(bg)
                                .clickable { onSelectRole(role) }
                                .testTag("role_${role.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (role == UserRole.PASSAGEIRO) {
                                        Icons.Rounded.Person
                                    } else {
                                        Icons.Rounded.DirectionsCar
                                    },
                                    contentDescription = role.labelPt,
                                    tint = fg,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = role.labelPt,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = fg
                                )
                            }
                        }
                    }
                }

                // Security highlight pill
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = OpahOrangeTint,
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
                            tint = OpahOrange,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Conta ${selectedRole.labelPt} protegida",
                                style = MaterialTheme.typography.labelLarge,
                                color = InkBlack
                            )
                            Text(
                                text = "Dados isolados por utilizador com sincronização em tempo real.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedGray
                            )
                        }
                    }
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusRed,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = OpahOrange)
                    }
                } else {
                    OpahridePrimaryButton(
                        text = "Continuar com Google (${selectedRole.labelPt})",
                        icon = Icons.Rounded.AccountCircle,
                        onClick = onGoogleSignIn,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "google_sign_in_button"
                    )
                }

                // Honest note regarding +244 SMS OTP external gateway
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfacePill,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MutedGray,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Após iniciar sessão, pode validar o seu número internacional (E.164) em Perfil através do nosso servidor seguro de SMS OTP (Cloud Functions).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedGray
                        )
                    }
                }

                TextButton(
                    onClick = onOpenLegal,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .heightIn(min = 48.dp)
                        .testTag("auth_legal_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Policy,
                        contentDescription = null,
                        tint = OpahOrange,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(
                        text = "Privacidade e Termos de Utilização",
                        style = MaterialTheme.typography.labelLarge,
                        color = InkBlack
                    )
                }

                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
