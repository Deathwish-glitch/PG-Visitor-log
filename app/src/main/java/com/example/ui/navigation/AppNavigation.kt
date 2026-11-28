package com.example.ui.navigation

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.R
import com.example.auth.authStateFlow
import com.example.auth.verifyActiveAdminToken
import com.example.data.local.AppPreferences
import com.example.data.local.PendingVisitorDatabase
import com.example.data.repository.PgRepository
import com.example.ui.screens.AdminMainScreen
import com.example.ui.screens.LandingScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.VisitorRegistrationScreen
import com.example.ui.viewmodel.AdminDashboardViewModel
import com.example.ui.viewmodel.AdminSessionViewModel
import com.example.ui.viewmodel.PortalFormMode
import com.example.ui.viewmodel.VisitorFormViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data object LandingRoute

@Serializable
data object OnboardingRoute

@Serializable
data class VisitorRegistrationRoute(
    val isKioskMode: Boolean = false,
    val openedFromQrScan: Boolean = false
)

@Serializable
data object AdminHomeRoute

@Composable
fun AppNavigation(
    openVisitorFromDeepLink: Boolean = false,
    auth: FirebaseAuth = Firebase.auth
) {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val preferences = remember(app) { AppPreferences(app) }
    val hasSeenOnboarding by preferences.hasSeenOnboarding.collectAsStateWithLifecycle(initialValue = false)

    val sessionViewModel: AdminSessionViewModel = viewModel()
    val sessionState by sessionViewModel.sessionState.collectAsStateWithLifecycle()
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val navController = rememberNavController()

    val startDestination: Any = if (openVisitorFromDeepLink) {
        VisitorRegistrationRoute(isKioskMode = false, openedFromQrScan = true)
    } else {
        LandingRoute
    }

    LaunchedEffect(openVisitorFromDeepLink) {
        if (openVisitorFromDeepLink) {
            sessionViewModel.revokeAdminSession(auth = auth)
            navController.navigate(
                VisitorRegistrationRoute(isKioskMode = false, openedFromQrScan = true)
            ) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable<LandingRoute> {
            LandingScreen(
                authNotice = sessionState.authNotice,
                onAdminSignedIn = { verifiedUid ->
                    sessionViewModel.markAdminVerified(verifiedUid)
                    navController.navigate(AdminHomeRoute) {
                        popUpTo<LandingRoute> { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onContinueAsVisitor = {
                    sessionViewModel.revokeAdminSession(auth = auth)
                    if (hasSeenOnboarding) {
                        navController.navigate(
                            VisitorRegistrationRoute(isKioskMode = false, openedFromQrScan = false)
                        )
                    } else {
                        navController.navigate(OnboardingRoute)
                    }
                }
            )
        }

        composable<OnboardingRoute> {
            val scope = androidx.compose.runtime.rememberCoroutineScope()
            OnboardingScreen(
                onGetStarted = {
                    scope.launch { preferences.setHasSeenOnboarding(true) }
                    navController.navigate(
                        VisitorRegistrationRoute(isKioskMode = false, openedFromQrScan = false)
                    ) {
                        popUpTo<OnboardingRoute> { inclusive = true }
                    }
                }
            )
        }

        composable<VisitorRegistrationRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<VisitorRegistrationRoute>()
            LaunchedEffect(route.isKioskMode) {
                if (!route.isKioskMode) {
                    sessionViewModel.revokeAdminSession(auth = auth)
                }
            }
            val effectiveUserId = if (
                route.isKioskMode &&
                sessionState.canAccessAdmin(
                    firebaseUid = currentUser?.uid,
                    isAnonymous = currentUser?.isAnonymous ?: true
                )
            ) {
                currentUser?.uid
            } else {
                null
            }
            val initialMode = if (route.openedFromQrScan) {
                PortalFormMode.RESIDENT_OUT_IN
            } else {
                PortalFormMode.VISITOR
            }
            val visitorViewModel: VisitorFormViewModel = viewModel(
                key = "visitor_form_${effectiveUserId ?: "guest"}_${route.isKioskMode}_${route.openedFromQrScan}",
                factory = viewModelFactory {
                    initializer {
                        val application = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val db = FirebaseFirestore.getInstance(
                            application.getString(R.string.firestore_database_id)
                        )
                        val pendingDao = PendingVisitorDatabase.getInstance(application).pendingVisitorDao()
                        VisitorFormViewModel(
                            repository = PgRepository(db = db, pendingDao = pendingDao),
                            preferences = AppPreferences(application),
                            initialMode = initialMode
                        )
                    }
                }
            )

            VisitorRegistrationScreen(
                viewModel = visitorViewModel,
                authenticatedUserId = effectiveUserId,
                isKioskMode = route.isKioskMode,
                onNavigateBack = {
                    sessionViewModel.revokeAdminSession(auth = auth)
                    navController.navigate(LandingRoute) {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable<AdminHomeRoute> {
            val user = currentUser
            val hasVerifiedSession = sessionState.canAccessAdmin(
                firebaseUid = user?.uid,
                isAnonymous = user?.isAnonymous ?: true
            )

            LaunchedEffect(user?.uid, hasVerifiedSession) {
                if (!hasVerifiedSession) {
                    sessionViewModel.revokeAdminSession(
                        auth = auth,
                        notice = "Admin Google Sign-In is required to open the owner dashboard."
                    )
                    navController.navigate(LandingRoute) {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                } else {
                    val tokenCheck = verifyActiveAdminToken(auth = auth, forceRefresh = false)
                    if (tokenCheck.isFailure) {
                        sessionViewModel.revokeAdminSession(
                            auth = auth,
                            notice = tokenCheck.exceptionOrNull()?.localizedMessage
                                ?: "Admin session expired. Please sign in again."
                        )
                        navController.navigate(LandingRoute) {
                            popUpTo(0) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
            }

            if (user == null || !hasVerifiedSession) {
                // Zero-trust gate: render LandingScreen and never instantiate AdminDashboardViewModel
                LandingScreen(
                    authNotice = sessionState.authNotice,
                    onAdminSignedIn = { verifiedUid ->
                        sessionViewModel.markAdminVerified(verifiedUid)
                        navController.navigate(AdminHomeRoute) {
                            popUpTo(0) { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                    onContinueAsVisitor = {
                        sessionViewModel.revokeAdminSession(auth = auth)
                        navController.navigate(
                            VisitorRegistrationRoute(isKioskMode = false, openedFromQrScan = false)
                        )
                    }
                )
            } else {
                val uid = user.uid
                key(uid) {
                    val adminViewModel: AdminDashboardViewModel = viewModel(
                        key = uid,
                        factory = viewModelFactory {
                            initializer {
                                val application = checkNotNull(this[APPLICATION_KEY]) {
                                    "APPLICATION_KEY missing from CreationExtras"
                                }
                                val db = FirebaseFirestore.getInstance(
                                    application.getString(R.string.firestore_database_id)
                                )
                                val pendingDao = PendingVisitorDatabase.getInstance(application).pendingVisitorDao()
                                AdminDashboardViewModel(
                                    repository = PgRepository(db = db, pendingDao = pendingDao),
                                    preferences = AppPreferences(application),
                                    currentUserId = uid,
                                    ownerEmail = user.email.orEmpty()
                                )
                            }
                        }
                    )

                    AdminMainScreen(
                        viewModel = adminViewModel,
                        ownerDisplayName = user.displayName.orEmpty(),
                        ownerEmail = user.email.orEmpty(),
                        onOpenKioskMode = {
                            navController.navigate(
                                VisitorRegistrationRoute(isKioskMode = true, openedFromQrScan = false)
                            ) {
                                popUpTo<AdminHomeRoute> { inclusive = true }
                                launchSingleTop = true
                            }
                        },
                        onContinueAsVisitor = {
                            sessionViewModel.revokeAdminSession(auth = auth)
                            navController.navigate(
                                VisitorRegistrationRoute(isKioskMode = false, openedFromQrScan = false)
                            ) {
                                popUpTo(0) { inclusive = true }
                                launchSingleTop = true
                            }
                        },
                        onSignedOut = {
                            sessionViewModel.revokeAdminSession(auth = auth)
                            navController.navigate(LandingRoute) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    )
                }
            }
        }
    }
}
