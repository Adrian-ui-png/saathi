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
import com.saathi.app.R
import com.saathi.app.ai.AssistantViewModel
import com.saathi.app.ai.SaathiCompanionScreen
import com.saathi.app.i18n.SaathiLocaleProvider
import com.saathi.app.i18n.withLanguage
import com.saathi.app.launcher.LauncherHelper
import com.saathi.app.model.ElderlyTextSize
import com.saathi.app.model.SeniorTab
import com.saathi.app.model.SosPhase
import com.saathi.app.model.UserRole
import com.saathi.app.sos.ShakeSosSensorMonitor
import com.saathi.app.state.SaathiViewModel
import com.saathi.app.wellbeing.WellbeingScreen
import com.saathi.app.ui.screens.CloseContactsScreen
import com.saathi.app.ui.screens.DigitalGuardScreen
import com.saathi.app.ui.screens.ElderlyHomeScreen
import com.saathi.app.ui.screens.EmergencyStatusScreen
import com.saathi.app.ui.screens.SosCountdownDialog
import com.saathi.app.ui.screens.FamilyDashboardScreen
import com.saathi.app.ui.screens.InterestsPreferencesScreen
import com.saathi.app.ui.screens.LoginScreen
import com.saathi.app.ui.screens.ManageFatherScreen
import com.saathi.app.ui.screens.MyAppsScreen
import com.saathi.app.ui.screens.WelcomeScreen
import com.saathi.app.ui.theme.SaathiTheme

object SaathiRoutes {
    const val WELCOME = "welcome"
    const val LOGIN = "login/{role}"
    const val ELDERLY_HOME = "elderly_home"
    const val FAMILY_DASHBOARD = "family_dashboard"
    const val MANAGE_FATHER = "manage_father"
    const val CLOSE_CONTACTS = "close_contacts"
    const val MY_APPS = "my_apps"
    const val DIGITAL_GUARD = "digital_guard"
    const val COMPANION = "saathi_companion"
    const val WELLBEING = "wellbeing"
    const val SOS = "sos"
    const val INTERESTS_PREFERENCES = "interests_preferences/{onboarding}/{role}"

    fun loginRoute(role: UserRole): String = "login/${role.name}"
    fun interestsRoute(onboarding: Boolean, role: UserRole): String =
        "interests_preferences/$onboarding/${role.name}"
}

@Composable
fun SaathiNavGraph(
    startDestination: String = SaathiRoutes.WELCOME,
    homePressTrigger: Int = 0,
    navController: NavHostController = rememberNavController(),
    saathiViewModel: SaathiViewModel = viewModel(
        factory = SaathiViewModel.factory(LocalContext.current.applicationContext)
    )
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by saathiViewModel.uiState.collectAsState()
    val assistantViewModel: AssistantViewModel = viewModel(
        factory = AssistantViewModel.factory(context.applicationContext, saathiViewModel)
    )
    val assistantState by assistantViewModel.uiState.collectAsState()

    LaunchedEffect(context, navController, saathiViewModel) {
        assistantViewModel.bindNavigationActions(
            onDialPhone = { contact ->
                val opened = LauncherHelper.dialPhoneNumber(context, contact.phone)
                if (!opened) {
                    saathiViewModel.showStatusBanner("Unable to dial ${contact.name} (${contact.phone}).")
                }
            },
            onNavigateToContacts = { navController.navigate(SaathiRoutes.CLOSE_CONTACTS) },
            onNavigateToWellbeing = { navController.navigate(SaathiRoutes.WELLBEING) },
            onNavigateToDigitalGuard = { navController.navigate(SaathiRoutes.DIGITAL_GUARD) },
            onNavigateToSos = { navController.navigate(SaathiRoutes.SOS) }
        )
    }

    val defaultLauncherPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        saathiViewModel.refreshLauncherState(context)
        if (LauncherHelper.isDefaultHomeLauncher(context)) {
            saathiViewModel.showStatusBanner(
                context.withLanguage(uiState.remoteConfig.preferredLanguage)
                    .getString(R.string.settings_launcher_active)
            )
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

    LaunchedEffect(uiState.navigateToSosStatusTick) {
        if (uiState.navigateToSosStatusTick > 0) {
            navController.navigate(SaathiRoutes.SOS) {
                launchSingleTop = true
            }
        }
    }

    // Apply remote/persisted language and text size across the entire Saathi experience
    SaathiLocaleProvider(language = uiState.remoteConfig.preferredLanguage) {
        val effectiveTextSize = if (uiState.selectedRole == UserRole.FAMILY) {
            ElderlyTextSize.NORMAL
        } else {
            uiState.remoteConfig.textSize
        }

        val isSeniorShakeEligible = uiState.selectedRole == UserRole.SENIOR &&
            uiState.shakeToSosEnabled &&
            uiState.sosPhase == SosPhase.IDLE
        ShakeSosSensorMonitor(
            enabled = isSeniorShakeEligible,
            onShakeDetected = saathiViewModel::startSosCountdown
        )

        SaathiTheme(
            textSize = effectiveTextSize,
            language = uiState.remoteConfig.preferredLanguage
        ) {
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
                    val isSenior = role == UserRole.SENIOR

                    LoginScreen(
                        role = role,
                        nameInput = if (isSenior) uiState.seniorName else uiState.familyNameInput,
                        emailInput = if (isSenior) uiState.seniorEmailInput else uiState.familyEmailInput,
                        passwordInput = if (isSenior) uiState.seniorPasswordInput else uiState.familyPasswordInput,
                        isAuthenticating = uiState.isAuthenticating,
                        authErrorMessage = uiState.authErrorMessage,
                        onNameChange = { value ->
                            if (isSenior) saathiViewModel.updateSeniorName(value)
                            else saathiViewModel.updateFamilyName(value)
                        },
                        onEmailChange = { value ->
                            if (isSenior) saathiViewModel.updateSeniorEmail(value)
                            else saathiViewModel.updateFamilyEmail(value)
                        },
                        onPasswordChange = { value ->
                            if (isSenior) saathiViewModel.updateSeniorPassword(value)
                            else saathiViewModel.updateFamilyPassword(value)
                        },
                        onBackClick = { navController.popBackStack() },
                        onLoginSubmit = { createAccount ->
                            val currentName = if (isSenior) uiState.seniorName else uiState.familyNameInput
                            val currentEmail = if (isSenior) uiState.seniorEmailInput else uiState.familyEmailInput
                            val currentPassword = if (isSenior) uiState.seniorPasswordInput else uiState.familyPasswordInput
                            saathiViewModel.authenticateWithCredentials(
                                role = role,
                                createAccount = createAccount,
                                name = currentName,
                                email = currentEmail,
                                password = currentPassword
                            ) {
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
                        }
                    )
                }

                composable(SaathiRoutes.ELDERLY_HOME) {
                    val localizedCtx = context.withLanguage(uiState.remoteConfig.preferredLanguage)
                    ElderlyHomeScreen(
                        state = uiState,
                        onSelectTab = saathiViewModel::selectSeniorTab,
                        onStartSosCountdown = saathiViewModel::startSosCountdown,
                        onCancelSosCountdown = saathiViewModel::cancelSosCountdown,
                        onOpenSosStatus = {
                            navController.navigate(SaathiRoutes.SOS) {
                                launchSingleTop = true
                            }
                        },
                        onOpenCloseContacts = { navController.navigate(SaathiRoutes.CLOSE_CONTACTS) },
                        onOpenMyApps = { navController.navigate(SaathiRoutes.MY_APPS) },
                        onOpenDigitalGuard = {
                            if (!LauncherHelper.launchExternalDigitalGuardApp(context)) {
                                navController.navigate(SaathiRoutes.DIGITAL_GUARD)
                            }
                        },
                        onOpenCompanion = { navController.navigate(SaathiRoutes.COMPANION) },
                        onOpenWellbeing = { navController.navigate(SaathiRoutes.WELLBEING) },
                        onOpenInterestsPreferences = {
                            navController.navigate(SaathiRoutes.interestsRoute(onboarding = false, role = UserRole.SENIOR))
                        },
                        onUpdateMissionStatus = saathiViewModel::updateFamilyMissionStatus,
                        onApplyWallpaper = { uri ->
                            saathiViewModel.setHomeWallpaper(uri) { ok ->
                                saathiViewModel.showStatusBanner(
                                    localizedCtx.getString(
                                        if (ok) R.string.wallpaper_applied_snackbar
                                        else R.string.wallpaper_error_load
                                    )
                                )
                            }
                        },
                        onResetWallpaper = {
                            saathiViewModel.clearHomeWallpaper {
                                saathiViewModel.showStatusBanner(
                                    localizedCtx.getString(R.string.wallpaper_reset_snackbar)
                                )
                            }
                        },
                        onDailyCheckIn = {
                            saathiViewModel.completeDailyCheckIn(
                                localizedCtx.getString(R.string.home_checkin_snackbar)
                            )
                        },
                        onRequestAssistance = {
                            saathiViewModel.requestFamilyAssistance(
                                localizedCtx.getString(R.string.home_request_assistance_sent)
                            )
                        },
                        onDismissFamilyUpdatedBanner = saathiViewModel::dismissFamilyUpdatedBanner,
                        onCallContact = { contact ->
                            val opened = LauncherHelper.dialPhoneNumber(context, contact.phone)
                            if (!opened) {
                                saathiViewModel.showStatusBanner(
                                    localizedCtx.getString(R.string.home_calling_contact, contact.name, contact.phone)
                                )
                            }
                        },
                        onPermissionsUpdated = { saathiViewModel.refreshLauncherState(context) },
                        onSetDefaultLauncher = requestSetDefaultLauncher,
                        onOpenSystemSettings = {
                            if (!LauncherHelper.openSystemSettings(context)) {
                                saathiViewModel.showStatusBanner("Unable to open phone settings.")
                            }
                        },
                        onSelectLanguage = { lang ->
                            saathiViewModel.updateLanguage(lang, UserRole.SENIOR)
                        },
                        onSelectTextSize = { size ->
                            saathiViewModel.updateTextSize(size, UserRole.SENIOR)
                        },
                        onToggleAutoCheckLinks = { saathiViewModel.toggleAutoCheckLinks(UserRole.SENIOR) },
                        onToggleDailyReminder = { saathiViewModel.toggleDailyReminder(UserRole.SENIOR) },
                        onToggleLocationSharing = { saathiViewModel.toggleLocationSharing(UserRole.SENIOR) },
                        onToggleShakeToSos = saathiViewModel::toggleShakeToSos,
                        onGeneratePairingCode = saathiViewModel::generateNewPairingCode,
                        onRespondToPairingRequest = saathiViewModel::respondToPairingRequest,
                        onRevokeFamilyMember = saathiViewModel::revokeLinkedFamilyMember,
                        onSaveCompanionMemory = { cat, topic, fact ->
                            saathiViewModel.saveCompanionMemory(category = cat, topicKey = topic, fact = fact)
                        },
                        onUpdateCompanionMemory = saathiViewModel::updateCompanionMemory,
                        onDeleteCompanionMemory = saathiViewModel::deleteCompanionMemory,
                        onUpdatePrivacySettings = saathiViewModel::updatePrivacySharingSettings,
                        onSwitchRole = {
                            LauncherHelper.saveRole(context, null)
                            saathiViewModel.signOutSession()
                            navController.navigate(SaathiRoutes.WELCOME) {
                                popUpTo(SaathiRoutes.ELDERLY_HOME) { inclusive = true }
                            }
                        },
                        onDismissBanner = saathiViewModel::dismissStatusBanner
                    )
                }

                composable(SaathiRoutes.CLOSE_CONTACTS) {
                    val localizedCtx = context.withLanguage(uiState.remoteConfig.preferredLanguage)
                    CloseContactsScreen(
                        contacts = uiState.closeContacts,
                        onSaveContact = { id, name, phone, rel, photoUri ->
                            saathiViewModel.saveCloseContact(
                                editingId = id,
                                name = name,
                                phone = phone,
                                relationship = rel,
                                photoUri = photoUri,
                                nameEmptyErr = localizedCtx.getString(R.string.contacts_err_name_empty),
                                nameShortErr = localizedCtx.getString(R.string.contacts_err_name_short),
                                phoneEmptyErr = localizedCtx.getString(R.string.contacts_err_phone_empty),
                                phoneInvalidErr = localizedCtx.getString(R.string.contacts_err_phone_invalid),
                                duplicateErr = localizedCtx.getString(R.string.contacts_err_duplicate)
                            )
                        },
                        onDeleteContact = saathiViewModel::deleteCloseContact,
                        onCallContact = { contact ->
                            val opened = LauncherHelper.dialPhoneNumber(context, contact.phone)
                            if (!opened) {
                                saathiViewModel.showStatusBanner(
                                    localizedCtx.getString(R.string.home_calling_contact, contact.name, contact.phone)
                                )
                            }
                        },
                        onBackClick = { navController.popBackStack() }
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
                    LaunchedEffect(uiState.showInterestsOnboarding) {
                        if (uiState.showInterestsOnboarding) {
                            navController.navigate(SaathiRoutes.interestsRoute(onboarding = true, role = UserRole.FAMILY)) {
                                launchSingleTop = true
                            }
                        }
                    }

                    FamilyDashboardScreen(
                        state = uiState,
                        onResolveAlert = saathiViewModel::resolveAlert,
                        onRefreshLocation = saathiViewModel::requestFamilyLocationRefresh,
                        onOpenManageFather = { navController.navigate(SaathiRoutes.MANAGE_FATHER) },
                        onOpenCloseContacts = { navController.navigate(SaathiRoutes.CLOSE_CONTACTS) },
                        onLinkPairingCode = saathiViewModel::linkParentByPairingCode,
                        onSubmitPairingRequest = saathiViewModel::submitPairingRequest,
                        onSelectElderlyProfile = saathiViewModel::selectManagedElderlyProfile,
                        onToggleLargeText = { saathiViewModel.toggleLargeText(UserRole.FAMILY) },
                        onToggleAutoCheckLinks = { saathiViewModel.toggleAutoCheckLinks(UserRole.FAMILY) },
                        onToggleDailyReminder = { saathiViewModel.toggleDailyReminder(UserRole.FAMILY) },
                        onToggleLocationSharing = { saathiViewModel.toggleLocationSharing(UserRole.FAMILY) },
                        onOpenDigitalGuard = { navController.navigate(SaathiRoutes.DIGITAL_GUARD) },
                        onOpenEditInterests = {
                            navController.navigate(SaathiRoutes.interestsRoute(onboarding = false, role = UserRole.FAMILY))
                        },
                        onAssignMission = { title, date, time, onSuccess ->
                            saathiViewModel.assignFamilyMission(
                                rawTitle = title,
                                scheduledDate = date,
                                scheduledTimeLabel = time,
                                onSuccess = onSuccess
                            )
                        },
                        onMarkNotificationRead = saathiViewModel::markFamilyNotificationRead,
                        onUpdateNotificationPrefs = saathiViewModel::updateFamilyNotificationPrefs,
                        onSwitchRole = {
                            LauncherHelper.saveRole(context, null)
                            saathiViewModel.signOutSession()
                            navController.navigate(SaathiRoutes.WELCOME) {
                                popUpTo(SaathiRoutes.FAMILY_DASHBOARD) { inclusive = true }
                            }
                        }
                    )
                }

                composable(
                    route = SaathiRoutes.INTERESTS_PREFERENCES,
                    arguments = listOf(
                        navArgument("onboarding") { type = NavType.BoolType },
                        navArgument("role") { type = NavType.StringType }
                    )
                ) { backStackEntry ->
                    val isOnboarding = backStackEntry.arguments?.getBoolean("onboarding") ?: false
                    val roleArg = backStackEntry.arguments?.getString("role")
                    val editorRole = runCatching { UserRole.valueOf(roleArg ?: "") }
                        .getOrDefault(UserRole.FAMILY)

                    InterestsPreferencesScreen(
                        state = uiState,
                        editorRole = editorRole,
                        isOnboardingMode = isOnboarding,
                        onSavePreferences = { prefs, baseMillis, elderlyName, honorific ->
                            saathiViewModel.saveInterestsPreferences(
                                edited = prefs,
                                updatedBy = editorRole,
                                baseSnapshotUpdatedAtMillis = baseMillis,
                                elderlyNameOverride = elderlyName,
                                honorificOverride = honorific
                            )
                            navController.popBackStack()
                        },
                        onSkipOnboarding = {
                            saathiViewModel.skipInterestsOnboarding(editorRole)
                            navController.popBackStack()
                        },
                        onBackClick = {
                            if (isOnboarding) {
                                saathiViewModel.dismissInterestsOnboarding()
                            }
                            navController.popBackStack()
                        }
                    )
                }

                composable(SaathiRoutes.MANAGE_FATHER) {
                    ManageFatherScreen(
                        state = uiState,
                        onSelectLanguage = { lang ->
                            saathiViewModel.updateLanguage(lang, UserRole.FAMILY)
                        },
                        onSelectTextSize = { size ->
                            saathiViewModel.updateTextSize(size, UserRole.FAMILY)
                        },
                        onToggleSimplifiedMode = { saathiViewModel.toggleSimplifiedMode(UserRole.FAMILY) },
                        onToggleVoiceAssistant = { saathiViewModel.toggleVoiceAssistantEnabled(UserRole.FAMILY) },
                        onToggleHomeShortcut = { shortcut ->
                            saathiViewModel.toggleHomeShortcut(shortcut, UserRole.FAMILY)
                        },
                        onSelectSosCountdown = { secs ->
                            saathiViewModel.updateSosCountdownSeconds(secs, UserRole.FAMILY)
                        },
                        onToggleLocationSharing = { saathiViewModel.toggleLocationSharing(UserRole.FAMILY) },
                        onToggleScamWarnings = { saathiViewModel.toggleAutoCheckLinks(UserRole.FAMILY) },
                        onToggleDailyReminder = { saathiViewModel.toggleDailyReminder(UserRole.FAMILY) },
                        onOpenCloseContacts = { navController.navigate(SaathiRoutes.CLOSE_CONTACTS) },
                        onBackClick = { navController.popBackStack() }
                    )
                }

                composable(SaathiRoutes.DIGITAL_GUARD) {
                    val localizedCtx = context.withLanguage(uiState.remoteConfig.preferredLanguage)
                    DigitalGuardScreen(
                        inputText = uiState.digitalGuardInput,
                        result = uiState.digitalGuardResult,
                        onInputChange = saathiViewModel::updateDigitalGuardInput,
                        onCheckClick = { text -> saathiViewModel.analyzeLinkOrMessage(text) },
                        onClearClick = saathiViewModel::clearDigitalGuard,
                        onCallFamilyHelp = {
                            val primary = uiState.closeContacts.firstOrNull()
                            if (primary != null) {
                                if (!LauncherHelper.dialPhoneNumber(context, primary.phone)) {
                                    saathiViewModel.showStatusBanner(
                                        localizedCtx.getString(R.string.home_calling_contact, primary.name, primary.phone)
                                    )
                                }
                            } else {
                                navController.navigate(SaathiRoutes.CLOSE_CONTACTS)
                                return@DigitalGuardScreen
                            }
                            navController.popBackStack()
                        },
                        onBackClick = { navController.popBackStack() }
                    )
                }

                composable(SaathiRoutes.COMPANION) {
                    DisposableEffect(lifecycleOwner, assistantViewModel) {
                        val observer = LifecycleEventObserver { _, event ->
                            when (event) {
                                Lifecycle.Event.ON_STOP -> assistantViewModel.onAppBackgrounded()
                                Lifecycle.Event.ON_START -> assistantViewModel.onAppForegrounded()
                                else -> Unit
                            }
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose {
                            lifecycleOwner.lifecycle.removeObserver(observer)
                            assistantViewModel.onScreenExited()
                        }
                    }

                    SaathiCompanionScreen(
                        state = assistantState,
                        onStartVoice = { assistantViewModel.startVoiceConversation(textOnly = false) },
                        onRetrySession = assistantViewModel::retryLastSession,
                        onMicPermissionResult = assistantViewModel::onMicPermissionResult,
                        onStopVoice = { assistantViewModel.stopConversation() },
                        onToggleMute = assistantViewModel::toggleMute,
                        onSetPushToTalkMode = assistantViewModel::setPushToTalkMode,
                        onPushToTalkPress = assistantViewModel::onPushToTalkPress,
                        onPushToTalkRelease = assistantViewModel::onPushToTalkRelease,
                        onSendTextFallback = assistantViewModel::sendTextFallbackMessage,
                        onSaveConnectionConfig = assistantViewModel::saveConnectionConfig,
                        onSaveVadSilenceMs = assistantViewModel::saveVadSilenceDuration,
                        onConfirmCall = assistantViewModel::confirmPendingCall,
                        onDismissCall = assistantViewModel::dismissPendingCall,
                        onOpenSos = {
                            assistantViewModel.dismissSosBanner()
                            navController.navigate(SaathiRoutes.SOS)
                        },
                        onBackClick = {
                            assistantViewModel.onScreenExited()
                            navController.popBackStack()
                        }
                    )
                }

                composable(SaathiRoutes.WELLBEING) {
                    WellbeingScreen(
                        state = uiState.wellbeing,
                        onMarkMedicationTaken = { medId -> saathiViewModel.markMedicationTaken(medId) },
                        onSkipMedicationDose = { medId -> saathiViewModel.skipMedicationDose(medId) },
                        onAddMedication = { name, dosage, timeSlot ->
                            saathiViewModel.addMedication(name = name, dosage = dosage, timeSlotLabel = timeSlot)
                        },
                        onAddReminder = { title, timeLabel, recurrence ->
                            val parsed = com.saathi.app.wellbeing.ReminderTimeParser.parse(timeLabel)
                            if (parsed is com.saathi.app.wellbeing.ReminderTimeParseResult.Resolved) {
                                val res = saathiViewModel.createStructuredReminder(
                                    title = title,
                                    timeLabel = parsed.formattedTime,
                                    hour24 = parsed.hour24,
                                    minute = parsed.minute,
                                    dateIso = parsed.dateIso,
                                    scheduledTriggerMillis = parsed.triggerAtMillis,
                                    timeZoneId = parsed.timeZoneId,
                                    category = "medication",
                                    recurrence = recurrence
                                )
                                saathiViewModel.showStatusBanner(res.message)
                            } else {
                                saathiViewModel.showStatusBanner("Please include AM or PM (for example: 5:30 PM).")
                            }
                        },
                        onCancelReminder = { remId ->
                            saathiViewModel.updateOrCancelReminder(reminderIdOrTitle = remId, cancel = true)
                        },
                        onRecordMood = { mood -> saathiViewModel.recordMood(mood) },
                        onRecordSleep = { quality, hrs -> saathiViewModel.recordSleep(quality, hrs) },
                        onAddActivity = { title -> saathiViewModel.recordActivity(title = title) },
                        onDrinkWater = { saathiViewModel.incrementWaterIntake(1) },
                        onStartExercise = { type -> saathiViewModel.startWellbeingExercise(type, targetMinutes = 5) },
                        onCompleteExercise = saathiViewModel::completeWellbeingExercise,
                        onDismissExercise = saathiViewModel::dismissWellbeingExercise,
                        onBackClick = { navController.popBackStack() }
                    )
                }

                composable(SaathiRoutes.SOS) {
                    val localizedCtx = context.withLanguage(uiState.remoteConfig.preferredLanguage)
                    EmergencyStatusScreen(
                        isSosActive = uiState.isSosActive,
                        isSosDispatching = uiState.isSosDispatching,
                        hasNoContactsError = uiState.sosHasNoContactsError,
                        hasSmsPermission = uiState.hasSmsPermission,
                        activatedAt = uiState.sosActivatedAt,
                        locationState = uiState.sosLocationState,
                        recipientStatuses = uiState.sosRecipientStatuses,
                        closeContacts = uiState.closeContacts,
                        onPermissionsUpdated = { saathiViewModel.refreshLauncherState(context) },
                        onRetryContact = saathiViewModel::retryFailedSms,
                        onRetryAllFailed = saathiViewModel::retryAllFailedSms,
                        onRefreshLocation = saathiViewModel::refreshSosLocation,
                        onOpenCloseContacts = {
                            saathiViewModel.markSosSafeAndFinish()
                            navController.navigate(SaathiRoutes.CLOSE_CONTACTS) {
                                popUpTo(SaathiRoutes.SOS) { inclusive = true }
                            }
                        },
                        onCallContact = { contact ->
                            if (!LauncherHelper.dialPhoneNumber(context, contact.phone)) {
                                saathiViewModel.showStatusBanner(
                                    localizedCtx.getString(R.string.home_calling_contact, contact.name, contact.phone)
                                )
                            }
                        },
                        onReturnHome = {
                            saathiViewModel.markSosSafeAndFinish()
                            navController.popBackStack(SaathiRoutes.ELDERLY_HOME, inclusive = false)
                        },
                        onBackClick = { navController.popBackStack() }
                    )
                }
            }

            if (uiState.sosPhase == SosPhase.COUNTDOWN) {
                SosCountdownDialog(
                    secondsRemaining = uiState.sosCountdownSeconds,
                    contactsCount = uiState.closeContacts.size,
                    onCancelClick = saathiViewModel::cancelSosCountdown
                )
            }
        }
    }
}
