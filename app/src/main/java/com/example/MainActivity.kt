package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.app.configureAppCheck
import com.example.data.model.UserRole
import com.example.data.remote.attemptAutoSignIn
import com.example.data.remote.onGoogleSignInClicked
import com.example.ui.screens.LegalInfoScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MainScaffold
import com.example.ui.theme.OpahrideTheme
import com.example.ui.viewmodel.OpahrideViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI or ViewModels.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        // STEP 2: Render Opahride Compose UI gated behind Firebase Google Sign-In.
        setContent {
            OpahrideTheme {
                val context = LocalContext.current
                val scope = rememberCoroutineScope()
                val credentialManager = remember { CredentialManager.create(context) }

                var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
                var preferredRole by remember { mutableStateOf(UserRole.PASSAGEIRO) }
                var authLoading by remember { mutableStateOf(false) }
                var authError by remember { mutableStateOf<String?>(null) }
                var showLegalFromAuth by remember { mutableStateOf(false) }

                DisposableEffect(Unit) {
                    val listener = FirebaseAuth.AuthStateListener { auth ->
                        currentUser = auth.currentUser
                    }
                    Firebase.auth.addAuthStateListener(listener)
                    onDispose { Firebase.auth.removeAuthStateListener(listener) }
                }

                LaunchedEffect(Unit) {
                    if (Firebase.auth.currentUser == null) {
                        attemptAutoSignIn(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                currentUser = Firebase.auth.currentUser
                                authError = null
                            },
                            onUnauthenticated = {
                                authLoading = false
                            },
                            scope = scope
                        )
                    }
                }

                val user = currentUser
                if (user == null) {
                    if (showLegalFromAuth) {
                        LegalInfoScreen(onBack = { showLegalFromAuth = false })
                    } else {
                        LoginScreen(
                            selectedRole = preferredRole,
                            isLoading = authLoading,
                            errorMessage = authError,
                            onSelectRole = { preferredRole = it },
                            onGoogleSignIn = {
                                authLoading = true
                                authError = null
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        currentUser = Firebase.auth.currentUser
                                        authLoading = false
                                    },
                                    onAuthError = { msg ->
                                        authError = msg
                                        authLoading = false
                                    },
                                    onAuthCancelled = {
                                        authLoading = false
                                    },
                                    scope = scope
                                )
                            },
                            onOpenLegal = { showLegalFromAuth = true }
                        )
                    }
                } else {
                    key(user.uid) {
                        val opahrideViewModel: OpahrideViewModel = viewModel()
                        LaunchedEffect(user.uid) {
                            opahrideViewModel.bindAuthenticatedUser(
                                uid = user.uid,
                                displayName = user.displayName,
                                preferredRole = preferredRole
                            )
                        }
                        MainScaffold(
                            viewModel = opahrideViewModel,
                            credentialManager = credentialManager
                        )
                    }
                }
            }
        }
    }
}
