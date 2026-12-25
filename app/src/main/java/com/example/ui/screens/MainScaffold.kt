package com.example.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppTab
import com.example.data.model.UserRole
import com.example.data.remote.signOutGoogle
import com.example.ui.components.SosEmergencyDialog
import com.example.ui.components.SosPillButton
import com.example.ui.theme.InkBlack
import com.example.ui.theme.MutedGray
import com.example.ui.theme.OpahOrange
import com.example.ui.theme.OpahOrangeTint
import com.example.ui.theme.PureWhite
import com.example.ui.viewmodel.OpahrideViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@Composable
fun MainScaffold(
    viewModel: OpahrideViewModel,
    credentialManager: CredentialManager? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val riderState by viewModel.riderState.collectAsStateWithLifecycle()
    val driverState by viewModel.driverState.collectAsStateWithLifecycle()
    val groundingMode by viewModel.groundingMode.collectAsStateWithLifecycle()
    val aiUiState by viewModel.aiUiState.collectAsStateWithLifecycle()
    val radarUiState by viewModel.radarUiState.collectAsStateWithLifecycle()
    val aiMessages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val trips by viewModel.tripHistory.collectAsStateWithLifecycle()
    val walletTxs by viewModel.walletTransactions.collectAsStateWithLifecycle()
    val showSos by viewModel.showSosDialog.collectAsStateWithLifecycle()

    val kycPhotos by viewModel.kycPhotos.collectAsStateWithLifecycle()
    val kycStatuses by viewModel.kycStatuses.collectAsStateWithLifecycle()
    val cloudSyncStatus by viewModel.cloudSyncStatus.collectAsStateWithLifecycle()
    val sosIncidents by viewModel.sosIncidents.collectAsStateWithLifecycle()
    val openCloudRides by viewModel.openCloudRides.collectAsStateWithLifecycle()
    val placePredictions by viewModel.placePredictions.collectAsStateWithLifecycle()
    val placesSearchLoading by viewModel.placesSearchLoading.collectAsStateWithLifecycle()
    val placesSearchError by viewModel.placesSearchError.collectAsStateWithLifecycle()
    val rideChatMessages by viewModel.rideChatMessages.collectAsStateWithLifecycle()
    val isForegroundGpsActive by viewModel.isForegroundGpsActive.collectAsStateWithLifecycle()
    val phoneVerified by viewModel.phoneVerified.collectAsStateWithLifecycle()
    val verifiedPhone by viewModel.verifiedPhone.collectAsStateWithLifecycle()
    val otpSentToMasked by viewModel.otpSentToMasked.collectAsStateWithLifecycle()
    val deleteAccountState by viewModel.deleteAccountState.collectAsStateWithLifecycle()
    val otpActionState by viewModel.otpActionState.collectAsStateWithLifecycle()
    val emailReceiptState by viewModel.emailReceiptState.collectAsStateWithLifecycle()
    val currentUserEmail = remember { Firebase.auth.currentUser?.email.orEmpty() }

    var showLegalScreen by remember { mutableStateOf(false) }

    if (showLegalScreen) {
        LegalInfoScreen(onBack = { showLegalScreen = false })
        return
    }

    val activityLabel = if (session.role == UserRole.PASSAGEIRO) "Viagens" else "Ganhos"
    val navItems = listOf(
        Triple(AppTab.MAPA, "Mapa", Pair(Icons.Rounded.Map, Icons.Outlined.Map)),
        Triple(AppTab.IA, "Oficina IA", Pair(Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome)),
        Triple(AppTab.ATIVIDADE, activityLabel, Pair(Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong)),
        Triple(AppTab.PERFIL, "Perfil", Pair(Icons.Rounded.Person, Icons.Outlined.Person))
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            containerColor = PureWhite,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = PureWhite,
                        tonalElevation = 8.dp,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        navItems.forEach { (tab, label, icons) ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) icons.first else icons.second,
                                        contentDescription = label
                                    )
                                },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = OpahOrange,
                                    selectedTextColor = InkBlack,
                                    indicatorColor = OpahOrangeTint,
                                    unselectedIconColor = MutedGray,
                                    unselectedTextColor = MutedGray
                                ),
                                modifier = Modifier.testTag("tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = PureWhite,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        navItems.forEach { (tab, label, icons) ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) icons.first else icons.second,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = OpahOrange,
                                    selectedTextColor = InkBlack,
                                    indicatorColor = OpahOrangeTint,
                                    unselectedIconColor = MutedGray,
                                    unselectedTextColor = MutedGray
                                )
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (selectedTab) {
                        AppTab.MAPA -> {
                            if (session.role == UserRole.PASSAGEIRO) {
                                RiderHomeScreen(
                                    state = riderState,
                                    walletBalanceKz = session.walletBalanceKz,
                                    radarState = radarUiState,
                                    onOpenPlanner = viewModel::openTripPlanner,
                                    onClosePlanner = viewModel::closeTripPlannerToIdle,
                                    onSelectPickup = viewModel::setPickup,
                                    onSelectDestination = viewModel::setDestination,
                                    onSelectCategory = viewModel::selectCategory,
                                    onAdjustFare = viewModel::adjustRiderOffer,
                                    onSelectPayment = viewModel::selectPaymentMethod,
                                    onRequestOffers = viewModel::requestDriverOffers,
                                    onCancelRide = viewModel::cancelRiderRide,
                                    onCompleteNow = viewModel::completeRiderTripNow,
                                    onDismissReceipt = viewModel::dismissRiderReceipt,
                                    onOpenRadarAi = {
                                        viewModel.selectTab(AppTab.IA)
                                        viewModel.refreshRadarLuanda()
                                    },
                                    placePredictions = placePredictions,
                                    placesSearchLoading = placesSearchLoading,
                                    placesSearchError = placesSearchError,
                                    hasMapsApiKey = viewModel.hasMapsApiKey,
                                    chatMessages = rideChatMessages,
                                    onSearchPlaces = viewModel::searchPlaces,
                                    onSelectPrediction = viewModel::selectPlacePrediction,
                                    onClearPlaceSearch = viewModel::clearPlaceSearch,
                                    onSendChatMessage = viewModel::sendRideChatMessage,
                                    onSubmitRating = viewModel::submitTripRating
                                )
                            } else {
                                DriverHomeScreen(
                                    state = driverState,
                                    session = session,
                                    onToggleOnline = viewModel::toggleDriverOnline,
                                    onToggleFatigueControl = viewModel::toggleFatigueControl,
                                    onAdjustCounterOffer = viewModel::adjustDriverCounterOffer,
                                    onAdvanceTrip = viewModel::advanceDriverTripStage,
                                    onDismissReceipt = viewModel::dismissDriverReceipt,
                                    onGpsUpdated = viewModel::updateUserGpsLocation,
                                    isForegroundGpsActive = isForegroundGpsActive,
                                    openCloudRides = openCloudRides,
                                    chatMessages = rideChatMessages,
                                    onStartGpsService = { viewModel.startDriverGpsService(context) },
                                    onStopGpsService = { viewModel.stopDriverGpsService(context) },
                                    onAcceptCloudRide = viewModel::acceptOpenCloudRide,
                                    onSendChatMessage = viewModel::sendRideChatMessage,
                                    onSubmitRating = viewModel::submitTripRating
                                )
                            }
                        }

                        AppTab.IA -> {
                            OficinaAiScreen(
                                groundingMode = groundingMode,
                                aiUiState = aiUiState,
                                radarUiState = radarUiState,
                                messages = aiMessages,
                                canSetDestination = session.role == UserRole.PASSAGEIRO && viewModel.hasMapsApiKey,
                                onSelectGroundingMode = viewModel::setGroundingMode,
                                onSendPrompt = { viewModel.sendAiPrompt(it) },
                                onRefreshRadar = { viewModel.refreshRadarLuanda() },
                                onClearHistory = viewModel::clearAiHistory,
                                onUsePlaceAsDestination = viewModel::selectAiPlaceAsDestination
                            )
                        }

                        AppTab.ATIVIDADE -> {
                            ActivityEarningsScreen(
                                role = session.role,
                                walletBalanceKz = session.walletBalanceKz,
                                trips = trips,
                                walletTransactions = walletTxs,
                                defaultEmail = currentUserEmail,
                                emailReceiptState = emailReceiptState,
                                onSendEmailReceipt = viewModel::sendTripReceiptByEmail,
                                onClearEmailReceiptState = viewModel::clearEmailReceiptState
                            )
                        }

                        AppTab.PERFIL -> {
                            ProfileScreen(
                                session = session,
                                onSwitchRole = viewModel::switchRole,
                                onToggleFatigueControl = viewModel::toggleFatigueControl,
                                onResetFatigueTimer = viewModel::resetFatigueTimer,
                                onOpenSos = { viewModel.setSosDialogVisible(true) },
                                onSignOut = {
                                    viewModel.prepareSignOut(context)
                                    val cm = credentialManager ?: CredentialManager.create(context)
                                    signOutGoogle(cm, scope)
                                },
                                kycPhotos = kycPhotos,
                                kycStatuses = kycStatuses,
                                cloudSyncStatus = cloudSyncStatus,
                                sosIncidents = sosIncidents,
                                onKycPhotoSelected = viewModel::saveKycPhoto,
                                onOpenLegal = { showLegalScreen = true },
                                isPhoneVerified = phoneVerified,
                                verifiedPhone = verifiedPhone,
                                otpSentToMasked = otpSentToMasked,
                                otpActionState = otpActionState,
                                onRequestPhoneOtp = viewModel::requestPhoneOtp,
                                onVerifyPhoneOtp = viewModel::confirmPhoneOtp,
                                onClearOtpState = viewModel::clearOtpActionState,
                                deleteAccountState = deleteAccountState,
                                onDeleteAccount = {
                                    val cm = credentialManager ?: CredentialManager.create(context)
                                    viewModel.deleteAccount(context) {
                                        signOutGoogle(cm, scope)
                                    }
                                },
                                onClearDeleteAccountState = viewModel::clearDeleteAccountState
                            )
                        }
                    }

                    // Always-available SOS pill button
                    SosPillButton(
                        onClick = { viewModel.setSosDialogVisible(true) },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(
                                top = if (selectedTab == AppTab.MAPA) 156.dp else 14.dp,
                                end = 16.dp
                            )
                    )
                }
            }
        }
    }

    if (showSos) {
        val currentLoc = if (session.role == UserRole.PASSAGEIRO) {
            riderState.pickup.latLng
        } else {
            driverState.currentPosition
        }
        SosEmergencyDialog(
            role = session.role,
            currentLocation = currentLoc,
            onDismiss = { viewModel.setSosDialogVisible(false) },
            context = context,
            onLogSosAction = { action -> viewModel.recordSosAction(action, currentLoc) }
        )
    }
}
