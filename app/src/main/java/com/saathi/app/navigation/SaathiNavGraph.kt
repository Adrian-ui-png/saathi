package com.saathi.app.navigation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.saathi.app.launcher.LauncherHelper
import com.saathi.app.model.SeniorTab
import com.saathi.app.model.UserRole
import com.saathi.app.state.SaathiViewModel
import com.saathi.app.ui.screens.DigitalGuardScreen
import com.saathi.app.ui.screens.ElderlyHomeScreen
import com.saathi.app.ui.screens.FamilyDashboardScreen
import com.saathi.app.ui.screens.LoginScreen
import com.saathi.app.ui.screens.MyAppsScreen
import com.saathi.app.ui.screens.SosScreen
import com.saathi.app.ui.screens.WelcomeScreen

object SaathiRoutes {
    const val WELCOME = "welcome"
    const val LOGIN = "login/{role}"
    const val ELDERLY_HOME = "elderly_home"
    const val FAMILY_DASHBOARD = "family_dashboard"
    const val MY_APPS = "my_apps"
    const val DIGITAL_GUARD = "digital_guard"
    const val SOS = "sos"

    fun loginRoute(role: UserRole): String = "login/${role.name}"
}

@Composable
fun SaathiNavGraph(
    startDestination: String = SaathiRoutes.WELCOME,
    homePressTrigger: Int = 0,
    navController: NavHostController = rememberNavController(),
    saathiViewModel: SaathiViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by saathiViewModel.uiState.collectAsState()

    val defaultLauncherPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        saathiViewModel.refreshLauncherState(context)
        if (LauncherHelper.isDefaultHomeLauncher(context)) {
            saathiViewModel.showStatusBanner("Saathi is now your Default Home Screen!")
        }
    }

    val requestSetDefaultLauncher: () -> Unit = {
        val intent = LauncherHelper.createSetDefaultLauncherIntent(context)
        runCatching { defaultLauncherPicker.launch(intent) }
            .onFailure {
                saathiViewModel.showStatusBanner("Open Phone Settings > Apps > Default Home App to select Saathi.")
            }
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                saathiViewModel.refreshLauncherState(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(homePressTrigger) {
        if (homePressTrigger > 0) {
            saathiViewModel.selectSeniorTab(SeniorTab.HOME)
            navController.navigate(SaathiRoutes.ELDERLY_HOME) {
                popUpTo(navController.graph.startDestinationId) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = { fadeIn() },
        exitTransition = { fadeOut() }
    ) {
        composable(SaathiRoutes.WELCOME) {
            WelcomeScreen(
                onRoleSelected = { role ->
                    saathiViewModel.selectRole(role)
                    navController.navigate(SaathiRoutes.loginRoute(role))
                }
            )
        }

        composable(
            route = SaathiRoutes.LOGIN,
            arguments = listOf(navArgument("role") { type = NavType.StringType })
        ) { backStackEntry ->
            val roleArg = backStackEntry.arguments?.getString("role")
            val role = runCatching { UserRole.valueOf(roleArg ?: "") }
                .getOrDefault(UserRole.SENIOR)

            LoginScreen(
                role = role,
                seniorPhone = uiState.seniorPhoneInput,
                familyEmail = uiState.familyEmailInput,
                familyPairingCode = uiState.familyPairingCode,
                onSeniorPhoneChange = saathiViewModel::updateSeniorPhone,
                onFamilyEmailChange = saathiViewModel::updateFamilyEmail,
                onFamilyPairingCodeChange = saathiViewModel::updateFamilyPairingCode,
                onBackClick = { navController.popBackStack() },
                onLoginSuccess = {
                    LauncherHelper.saveRole(context, role)
                    val destination = if (role == UserRole.SENIOR) {
                        saathiViewModel.selectSeniorTab(SeniorTab.HOME)
                        SaathiRoutes.ELDERLY_HOME
                    } else {
                        SaathiRoutes.FAMILY_DASHBOARD
                    }
                    navController.navigate(destination) {
                        popUpTo(SaathiRoutes.WELCOME) { inclusive = true }
                    }
                }
            )
        }

        composable(SaathiRoutes.ELDERLY_HOME) {
            ElderlyHomeScreen(
                state = uiState,
                onSelectTab = saathiViewModel::selectSeniorTab,
                onOpenSos = { navController.navigate(SaathiRoutes.SOS) },
                onOpenMyApps = { navController.navigate(SaathiRoutes.MY_APPS) },
                onOpenDigitalGuard = { navController.navigate(SaathiRoutes.DIGITAL_GUARD) },
                onDailyCheckIn = saathiViewModel::completeDailyCheckIn,
                onCallContact = { contact ->
                    val opened = LauncherHelper.dialPhoneNumber(context, contact.phone)
                    if (!opened) {
                        saathiViewModel.showStatusBanner("Calling ${contact.name} (${contact.phone})...")
                    }
                },
                onSetDefaultLauncher = requestSetDefaultLauncher,
                onOpenSystemSettings = {
                    if (!LauncherHelper.openSystemSettings(context)) {
                        saathiViewModel.showStatusBanner("Unable to open phone settings.")
                    }
                },
                onToggleLargeText = saathiViewModel::toggleLargeText,
                onToggleAutoCheckLinks = saathiViewModel::toggleAutoCheckLinks,
                onToggleDailyReminder = saathiViewModel::toggleDailyReminder,
                onToggleLocationSharing = saathiViewModel::toggleLocationSharing,
                onSwitchRole = {
                    LauncherHelper.saveRole(context, null)
                    navController.navigate(SaathiRoutes.WELCOME) {
                        popUpTo(SaathiRoutes.ELDERLY_HOME) { inclusive = true }
                    }
                },
                onDismissBanner = saathiViewModel::dismissStatusBanner
            )
        }

        composable(SaathiRoutes.MY_APPS) {
            MyAppsScreen(
                installedApps = uiState.installedApps,
                pinnedPackageNames = uiState.pinnedPackageNames,
                onLaunchApp = { app ->
                    if (!LauncherHelper.launchApp(context, app.packageName)) {
                        saathiViewModel.showStatusBanner("Could not open ${app.label}.")
                    }
                },
                onTogglePin = { packageName ->
                    saathiViewModel.togglePinnedPackage(context, packageName)
                },
                onOpenSystemSettings = {
                    LauncherHelper.openSystemSettings(context)
                },
                onBackClick = { navController.popBackStack() }
            )
        }

        composable(SaathiRoutes.FAMILY_DASHBOARD) {
            FamilyDashboardScreen(
                state = uiState,
                onResolveAlert = saathiViewModel::resolveAlert,
                onSetPrimaryEmergency = saathiViewModel::setPrimaryEmergencyContact,
                onAddFamilyContact = saathiViewModel::addFamilyContact,
                onToggleLargeText = saathiViewModel::toggleLargeText,
                onToggleAutoCheckLinks = saathiViewModel::toggleAutoCheckLinks,
                onToggleDailyReminder = saathiViewModel::toggleDailyReminder,
                onToggleLocationSharing = saathiViewModel::toggleLocationSharing,
                onOpenDigitalGuard = { navController.navigate(SaathiRoutes.DIGITAL_GUARD) },
                onSwitchRole = {
                    LauncherHelper.saveRole(context, null)
                    navController.navigate(SaathiRoutes.WELCOME) {
                        popUpTo(SaathiRoutes.FAMILY_DASHBOARD) { inclusive = true }
                    }
                }
            )
        }

        composable(SaathiRoutes.DIGITAL_GUARD) {
            DigitalGuardScreen(
                inputText = uiState.digitalGuardInput,
                result = uiState.digitalGuardResult,
                onInputChange = saathiViewModel::updateDigitalGuardInput,
                onCheckClick = { text -> saathiViewModel.analyzeLinkOrMessage(text) },
                onClearClick = saathiViewModel::clearDigitalGuard,
                onCallFamilyHelp = {
                    val primary = uiState.familyContacts.firstOrNull()
                    if (primary != null) {
                        if (!LauncherHelper.dialPhoneNumber(context, primary.phone)) {
                            saathiViewModel.showStatusBanner("Calling ${primary.name} to check this message...")
                        }
                    }
                    navController.popBackStack()
                },
                onBackClick = { navController.popBackStack() }
            )
        }

        composable(SaathiRoutes.SOS) {
            SosScreen(
                isSosActive = uiState.isSosActive,
                sosActivatedAt = uiState.sosActivatedAt,
                locationSharingEnabled = uiState.remoteSettings.locationSharingEnabled,
                elderlyProfile = uiState.elderlyProfile,
                emergencyContacts = uiState.familyContacts,
                onTriggerSos = saathiViewModel::triggerSos,
                onMarkSafe = saathiViewModel::markSosSafe,
                onToggleLocationSharing = saathiViewModel::toggleLocationSharing,
                onCallContact = { contact ->
                    if (!LauncherHelper.dialPhoneNumber(context, contact.phone)) {
                        saathiViewModel.showStatusBanner("Calling ${contact.name} (${contact.phone})...")
                    }
                },
                onBackClick = { navController.popBackStack() }
            )
        }
    }
}
