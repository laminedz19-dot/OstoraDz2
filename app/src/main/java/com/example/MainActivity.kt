package com.example

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.configureAppCheck
import com.example.auth.AuthManager
import com.example.notifications.ReminderScheduler
import com.example.security.BiometricLockHelper
import com.example.security.BiometricLockOverlay
import com.example.widget.OstoraTimetableWidgetProvider
import com.example.data.AppPreferencesRepository
import com.example.data.AppThemeMode
import com.example.data.AssessmentDoc
import com.example.data.AssessmentType
import com.example.data.EducationRecordsRepository
import com.example.data.ExerciseItem
import com.example.data.LessonNote
import com.example.data.OstoraRepository
import com.example.data.OstoraUserPrefs
import com.example.data.PaymentConfig
import com.example.data.StarterNoteTemplate
import com.example.data.SubscriptionStatus
import com.example.data.SupabaseClientProvider
import com.example.data.SupabaseEducationRecords
import com.example.ui.OstoraViewModel
import com.example.ui.UiState
import com.example.ui.screens.AiAssistantDialog
import com.example.ui.screens.AssessmentsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExerciseScannerDialog
import com.example.ui.screens.LessonNotesScreen
import com.example.ui.screens.PedagogicalHubScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RemindersDialog
import com.example.ui.screens.SubscriptionScreen
import com.example.ui.theme.OstoraDzTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            val prefsRepo = remember(applicationContext) { AppPreferencesRepository(applicationContext) }
            val userPrefs by prefsRepo.preferencesFlow.collectAsStateWithLifecycle(initialValue = OstoraUserPrefs())
            val isDarkTheme = when (userPrefs.themeMode) {
                AppThemeMode.DARK -> true
                AppThemeMode.LIGHT -> false
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            OstoraDzTheme(darkTheme = isDarkTheme) {
                OstoraAppRoot(
                    prefsRepo = prefsRepo,
                    userPrefs = userPrefs,
                    isDarkTheme = isDarkTheme
                )
            }
        }
    }
}

private data class NavDestination(
    val index: Int,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val ostoraDestinations = listOf(
    NavDestination(0, R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    NavDestination(1, R.string.nav_notes, Icons.Rounded.Description, Icons.Outlined.Description, "nav_notes"),
    NavDestination(2, R.string.nav_exams, Icons.Rounded.FactCheck, Icons.Outlined.FactCheck, "nav_exams"),
    NavDestination(3, R.string.nav_pedagogy, Icons.Rounded.AutoStories, Icons.Outlined.AutoStories, "nav_pedagogy"),
    NavDestination(4, R.string.nav_profile, Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile")
)

@Composable
fun OstoraAppRoot(
    prefsRepo: AppPreferencesRepository,
    userPrefs: OstoraUserPrefs,
    isDarkTheme: Boolean
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val context = LocalContext.current
        val activity = context as? FragmentActivity
        val lifecycleOwner = LocalLifecycleOwner.current
        var isUnlocked by remember(userPrefs.biometricLockEnabled) {
            mutableStateOf(!userPrefs.biometricLockEnabled || !BiometricLockHelper.canAuthenticate(context))
        }
        var lockError by remember { mutableStateOf<String?>(null) }

        val triggerUnlock: () -> Unit = {
            if (activity != null && BiometricLockHelper.canAuthenticate(activity)) {
                lockError = null
                BiometricLockHelper.promptAuthenticate(
                    activity = activity,
                    onSuccess = {
                        isUnlocked = true
                        lockError = null
                    },
                    onError = { err -> lockError = err }
                )
            } else {
                isUnlocked = true
            }
        }

        LaunchedEffect(userPrefs.biometricLockEnabled) {
            if (userPrefs.biometricLockEnabled && BiometricLockHelper.canAuthenticate(context) && !isUnlocked) {
                triggerUnlock()
            } else if (!userPrefs.biometricLockEnabled) {
                isUnlocked = true
            }
        }

        DisposableEffect(lifecycleOwner, userPrefs.biometricLockEnabled) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_STOP &&
                    userPrefs.biometricLockEnabled &&
                    BiometricLockHelper.canAuthenticate(context)
                ) {
                    isUnlocked = false
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            key(user.uid, user.email.orEmpty()) {
                AuthenticatedOstoraShell(
                    currentUserId = user.uid,
                    userDisplayName = user.displayName.orEmpty(),
                    userEmail = user.email,
                    userPhone = user.phoneNumber,
                    connectedProviders = AuthManager.getConnectedAuthMethods(user),
                    accountCreatedTimestamp = user.metadata?.creationTimestamp,
                    prefsRepo = prefsRepo,
                    userPrefs = userPrefs,
                    isDarkTheme = isDarkTheme
                )
            }
            if (userPrefs.biometricLockEnabled && !isUnlocked) {
                BiometricLockOverlay(
                    errorMessage = lockError,
                    onUnlockClick = triggerUnlock
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedOstoraShell(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String?,
    userPhone: String?,
    connectedProviders: List<String>,
    accountCreatedTimestamp: Long?,
    prefsRepo: AppPreferencesRepository,
    userPrefs: OstoraUserPrefs,
    isDarkTheme: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: OstoraViewModel = viewModel(
        key = "${currentUserId}_${userEmail.orEmpty()}",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val educationRecords = EducationRecordsRepository(
                    dataSource = SupabaseClientProvider.createOrNull()?.let(::SupabaseEducationRecords)
                )
                OstoraViewModel(
                    repository = OstoraRepository(db = db, educationRecords = educationRecords),
                    currentUserId = currentUserId,
                    defaultDisplayName = userDisplayName
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val notesState by viewModel.lessonNotesState.collectAsStateWithLifecycle()
    val assessmentsState by viewModel.assessmentsState.collectAsStateWithLifecycle()
    val customExercisesState by viewModel.customExercisesState.collectAsStateWithLifecycle()
    val logsState by viewModel.pedagogicalLogsState.collectAsStateWithLifecycle()
    val gradesState by viewModel.studentGradesState.collectAsStateWithLifecycle()
    val timetableState by viewModel.timetableSlotsState.collectAsStateWithLifecycle()
    val attendanceState by viewModel.attendanceState.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val difficultiesAiState by viewModel.difficultiesAiState.collectAsStateWithLifecycle()
    val scannedResult by viewModel.scannedResult.collectAsStateWithLifecycle()
    val paymentConfigState by viewModel.paymentConfigState.collectAsStateWithLifecycle()
    val mySubRequestsState by viewModel.mySubscriptionRequestsState.collectAsStateWithLifecycle()
    val adminSubRequestsState by viewModel.adminSubscriptionRequestsState.collectAsStateWithLifecycle()
    val adminActivationCodesState by viewModel.adminActivationCodesState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.feedbackMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var pedagogySubTab by rememberSaveable { mutableIntStateOf(0) }
    var notesSectionTab by rememberSaveable { mutableIntStateOf(0) }
    var assessmentsSectionTab by rememberSaveable { mutableIntStateOf(0) }
    var showSubscriptionScreen by rememberSaveable { mutableStateOf(false) }
    var showAiDialog by rememberSaveable { mutableStateOf(false) }
    var showScannerDialog by rememberSaveable { mutableStateOf(false) }
    var showRemindersDialog by rememberSaveable { mutableStateOf(false) }
    var aiDialogMode by rememberSaveable { mutableIntStateOf(0) }
    var pendingTemplate by remember { mutableStateOf<StarterNoteTemplate?>(null) }
    var pendingAiNote by remember { mutableStateOf<LessonNote?>(null) }
    var pendingAiAssessment by remember { mutableStateOf<AssessmentDoc?>(null) }
    val pendingTasksCount = remember(userPrefs.tasks) { userPrefs.tasks.count { !it.completed } }

    val profile = (profileState as? UiState.Success)?.data
    val notes = (notesState as? UiState.Success)?.data.orEmpty()
    val assessments = (assessmentsState as? UiState.Success)?.data.orEmpty()
    val customExercises = (customExercisesState as? UiState.Success)?.data.orEmpty()
    val logs = (logsState as? UiState.Success)?.data.orEmpty()
    val grades = (gradesState as? UiState.Success)?.data.orEmpty()
    val timetableSlots = (timetableState as? UiState.Success)?.data.orEmpty()
    val attendanceRecords = (attendanceState as? UiState.Success)?.data.orEmpty()
    val paymentConfig = (paymentConfigState as? UiState.Success)?.data ?: PaymentConfig()
    val mySubRequests = (mySubRequestsState as? UiState.Success)?.data.orEmpty()
    val adminSubRequests = (adminSubRequestsState as? UiState.Success)?.data.orEmpty()
    val adminActivationCodes = (adminActivationCodesState as? UiState.Success)?.data.orEmpty()
    val isProActive = profile?.hasProAccess(viewModel.isAdmin) ?: viewModel.isAdmin

    LaunchedEffect(timetableSlots, profile?.fullName) {
        OstoraTimetableWidgetProvider.updateSnapshot(
            context = context,
            teacherName = profile?.fullName.orEmpty(),
            slots = timetableSlots
        )
    }

    LaunchedEffect(profile?.subscriptionStatus, profile?.expiresAt, profile?.trialStartedAt) {
        if (profile != null) {
            ReminderScheduler.maybeNotifySubscriptionExpiry(
                context = context,
                profile = profile,
                isAdmin = viewModel.isAdmin
            )
        }
    }

    val isInitialLoading = profileState is UiState.Loading &&
        notesState is UiState.Loading &&
        assessmentsState is UiState.Loading

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail && !showSubscriptionScreen) {
                    NavigationBar {
                        ostoraDestinations.forEach { dest ->
                            val selected = selectedTab == dest.index
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = dest.index },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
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
                if (useRail && !showSubscriptionScreen) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        ostoraDestinations.forEach { dest ->
                            val selected = selectedTab == dest.index
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = dest.index },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (isInitialLoading) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    } else if (showSubscriptionScreen) {
                        SubscriptionScreen(
                            profile = profile,
                            userEmail = userEmail.orEmpty(),
                            isAdmin = viewModel.isAdmin,
                            paymentConfig = paymentConfig,
                            myRequests = mySubRequests,
                            adminRequests = if (viewModel.isAdmin) adminSubRequests else emptyList(),
                            adminActivationCodes = if (viewModel.isAdmin) adminActivationCodes else emptyList(),
                            onBack = { showSubscriptionScreen = false },
                            onSubmitPayment = { plan, method, receipt, payer, note, receiptImageBase64, onDone ->
                                viewModel.submitSubscriptionPayment(plan, method, receipt, payer, note, receiptImageBase64, onDone)
                            },
                            onExtractCode = { raw -> viewModel.extractActivationCode(raw) },
                            onRedeemCode = { code, onResult ->
                                viewModel.redeemActivationCode(code, onResult)
                            },
                            onCreateActivationCodeBatch = { plan, count, durationDays, note, onCreated ->
                                viewModel.createActivationCodeBatch(plan, count, durationDays, note, onCreated)
                            },
                            onToggleCodeDisabled = { codeId, disabled ->
                                viewModel.toggleActivationCodeDisabled(codeId, disabled)
                            },
                            onAdminUpdateTeacherSub = { targetUid, active, plan, durationDays ->
                                viewModel.adminUpdateTeacherSubscription(targetUid, active, plan, durationDays)
                            },
                            onDeleteActivationCode = { codeId ->
                                viewModel.deleteActivationCode(codeId)
                            },
                            onSavePaymentConfig = { holder, ccp, rip, support, onDone ->
                                viewModel.savePaymentConfig(holder, ccp, rip, support, onDone)
                            },
                            onReviewRequest = { req, approve, adminNote ->
                                viewModel.reviewSubscriptionRequest(req, approve, adminNote)
                            },
                            onNotify = { msg -> viewModel.notifyMessage(msg) }
                        )
                    } else {
                        when (selectedTab) {
                            0 -> DashboardScreen(
                                profile = profile,
                                isAdmin = viewModel.isAdmin,
                                notes = notes,
                                assessments = assessments,
                                logs = logs,
                                grades = grades,
                                timetableSlots = timetableSlots,
                                attendanceCount = attendanceRecords.size,
                                isDarkTheme = isDarkTheme,
                                pendingTasksCount = pendingTasksCount,
                                onToggleDarkTheme = {
                                    val nextMode = if (isDarkTheme) AppThemeMode.LIGHT else AppThemeMode.DARK
                                    scope.launch { prefsRepo.setThemeMode(nextMode) }
                                },
                                onOpenReminders = { showRemindersDialog = true },
                                onOpenMisconceptions = {
                                    notesSectionTab = 3
                                    selectedTab = 1
                                },
                                onOpenProfile = { selectedTab = 4 },
                                onOpenSubscription = { showSubscriptionScreen = true },
                                onOpenAiAssistant = { mode ->
                                    aiDialogMode = mode
                                    viewModel.resetAiState()
                                    showAiDialog = true
                                },
                                onOpenScanner = {
                                    viewModel.resetScanResult()
                                    showScannerDialog = true
                                },
                                onNavigateToNotes = {
                                    notesSectionTab = 0
                                    selectedTab = 1
                                },
                                onNavigateToExams = {
                                    assessmentsSectionTab = 0
                                    selectedTab = 2
                                },
                                onNavigateToBem = {
                                    assessmentsSectionTab = 1
                                    selectedTab = 2
                                },
                                onNavigateToPedagogy = { subIdx ->
                                    pedagogySubTab = subIdx
                                    selectedTab = 3
                                },
                                onLogSlotToDaily = { slot ->
                                    viewModel.logSlotToDailyNotebook(slot)
                                },
                                onStartFromTemplate = { tpl ->
                                    pendingTemplate = tpl
                                    notesSectionTab = 0
                                    selectedTab = 1
                                }
                            )
                            1 -> LessonNotesScreen(
                                notes = notes,
                                profile = profile,
                                isProActive = isProActive,
                                teacherSignatureData = userPrefs.teacherSignatureData,
                                initialSectionTab = notesSectionTab,
                                pendingTemplate = pendingTemplate,
                                onConsumePendingTemplate = { pendingTemplate = null },
                                pendingAiNote = pendingAiNote,
                                onConsumePendingAiNote = { pendingAiNote = null },
                                onOpenAiGenerator = {
                                    aiDialogMode = 0
                                    viewModel.resetAiState()
                                    showAiDialog = true
                                },
                                difficultiesAiState = difficultiesAiState,
                                onResetDifficultiesAiState = { viewModel.resetDifficultiesAiState() },
                                onSuggestDifficulties = { lvl, trm, dom, seq, res, onDone ->
                                    viewModel.generateExpectedDifficulties(lvl, trm, dom, seq, res, onDone)
                                },
                                onSaveNote = { note, onDone -> viewModel.saveLessonNote(note, onDone) },
                                onImportTemplates = { templates -> viewModel.importStarterTemplates(templates) },
                                onDeleteNote = { id -> viewModel.deleteLessonNote(id) },
                                onCreateRemedialAssessment = { remedialDoc ->
                                    pendingAiAssessment = remedialDoc
                                    assessmentsSectionTab = 0
                                    selectedTab = 2
                                },
                                onConvertToAssessment = { convertedDoc ->
                                    pendingAiAssessment = convertedDoc
                                    assessmentsSectionTab = 0
                                    selectedTab = 2
                                },
                                onRequirePro = { showSubscriptionScreen = true },
                                onMessage = { msg -> viewModel.notifyMessage(msg) }
                            )
                            2 -> AssessmentsScreen(
                                assessments = assessments,
                                customExercises = customExercises,
                                profile = profile,
                                isProActive = isProActive,
                                teacherSignatureData = userPrefs.teacherSignatureData,
                                initialSectionTab = assessmentsSectionTab,
                                pendingAiAssessment = pendingAiAssessment,
                                onConsumePendingAiAssessment = { pendingAiAssessment = null },
                                onOpenAiGenerator = {
                                    aiDialogMode = 1
                                    viewModel.resetAiState()
                                    showAiDialog = true
                                },
                                onOpenScanner = {
                                    viewModel.resetScanResult()
                                    showScannerDialog = true
                                },
                                onSaveAssessment = { doc, onDone -> viewModel.saveAssessment(doc, onDone) },
                                onDeleteAssessment = { id -> viewModel.deleteAssessment(id) },
                                onSaveCustomExercise = { ex, onDone -> viewModel.saveCustomExercise(ex, onDone) },
                                onDeleteCustomExercise = { id -> viewModel.deleteCustomExercise(id) },
                                onRequirePro = { showSubscriptionScreen = true },
                                onMessage = { msg -> viewModel.notifyMessage(msg) }
                            )
                            3 -> PedagogicalHubScreen(
                                selectedSubTab = pedagogySubTab,
                                onSelectSubTab = { pedagogySubTab = it },
                                profile = profile,
                                logs = logs,
                                grades = grades,
                                timetableSlots = timetableSlots,
                                attendanceRecords = attendanceRecords,
                                notes = notes,
                                assessments = assessments,
                                aiState = aiState,
                                onToggleResource = { key -> viewModel.toggleCurriculumResource(key) },
                                onToggleTenureItem = { key -> viewModel.toggleTenureChecklistItem(key) },
                                onSaveLog = { log, resKey, onDone -> viewModel.savePedagogicalLog(log, resKey, onDone) },
                                onDeleteLog = { id -> viewModel.deletePedagogicalLog(id) },
                                onSaveGrade = { grade, onDone -> viewModel.saveStudentGrade(grade, onDone) },
                                onDeleteGrade = { id -> viewModel.deleteStudentGrade(id) },
                                onImportGradesBatch = { list, onDone -> viewModel.importStudentGradesBatch(list, onDone) },
                                onAutoFillObservations = { list -> viewModel.autoFillRaqmanaObservations(list) },
                                onGenerateRemediation = { classLabel, level, term, struggling, focus ->
                                    viewModel.generateAiRemediationWorksheet(
                                        classLabel = classLabel,
                                        level = level,
                                        term = term,
                                        strugglingStudents = struggling,
                                        focusTopics = focus
                                    ) { generatedDoc ->
                                        pendingAiAssessment = generatedDoc
                                        assessmentsSectionTab = 0
                                        selectedTab = 2
                                    }
                                },
                                onSaveTimetableSlot = { slot, onDone -> viewModel.saveTimetableSlot(slot, onDone) },
                                onDeleteTimetableSlot = { id -> viewModel.deleteTimetableSlot(id) },
                                onLogSlotToDaily = { slot, hw, obs, resKey ->
                                    viewModel.logSlotToDailyNotebook(slot, hw, obs, resKey)
                                },
                                onSaveAttendance = { rec, onDone -> viewModel.saveAttendanceRecord(rec, onDone) },
                                onDeleteAttendance = { id -> viewModel.deleteAttendanceRecord(id) },
                                onSyncAttendanceToGradebook = { rec -> viewModel.syncAttendanceToGradebook(rec) },
                                onSyncAllAttendanceToGradebook = { list -> viewModel.syncAllAttendanceToGradebook(list) },
                                onCreateAssessmentWithChart = { chartDoc ->
                                    pendingAiAssessment = chartDoc
                                    assessmentsSectionTab = 0
                                    selectedTab = 2
                                },
                                onOpenReminders = { showRemindersDialog = true },
                                onMessage = { msg -> viewModel.notifyMessage(msg) }
                            )
                            else -> ProfileScreen(
                                profile = profile,
                                isAdmin = viewModel.isAdmin,
                                userEmail = userEmail,
                                userPhone = userPhone,
                                connectedProviders = connectedProviders,
                                accountCreatedTimestamp = accountCreatedTimestamp,
                                notesCount = notes.size,
                                assessmentsCount = assessments.size,
                                themeMode = userPrefs.themeMode,
                                pendingTasksCount = pendingTasksCount,
                                teacherSignatureData = userPrefs.teacherSignatureData,
                                biometricLockEnabled = userPrefs.biometricLockEnabled,
                                onThemeModeChange = { mode ->
                                    scope.launch { prefsRepo.setThemeMode(mode) }
                                },
                                onBiometricLockChange = { enabled ->
                                    scope.launch {
                                        prefsRepo.setBiometricLockEnabled(enabled)
                                        viewModel.notifyMessage(
                                            if (enabled) "تم تفعيل قفل البصمة لحماية التطبيق"
                                            else "تم إيقاف قفل البصمة"
                                        )
                                    }
                                },
                                onOpenReminders = { showRemindersDialog = true },
                                onOpenSubscription = { showSubscriptionScreen = true },
                                onSaveSignature = { sig ->
                                    scope.launch {
                                        prefsRepo.setTeacherSignature(sig)
                                        viewModel.notifyMessage(
                                            if (sig.isBlank()) "تم مسح التوقيع الإلكتروني" else "تم حفظ التوقيع الإلكتروني بنجاح"
                                        )
                                    }
                                },
                                onSave = { name, wilaya, school, year, levels ->
                                    viewModel.saveProfileHeader(name, wilaya, school, year, levels)
                                },
                                onSignOut = {
                                    AuthManager.signOut(context, credentialManager, scope)
                                }
                            )
                        }
                    }
                }
            }
        }

        if (showAiDialog) {
            AiAssistantDialog(
                initialMode = aiDialogMode,
                profile = profile,
                aiState = aiState,
                onDismiss = {
                    showAiDialog = false
                    viewModel.resetAiState()
                },
                onResetAiState = { viewModel.resetAiState() },
                onGenerateLessonNote = { level, term, domain, topic, style ->
                    viewModel.generateAiLessonNote(level, term, domain, topic, style) { generatedNote ->
                        showAiDialog = false
                        pendingAiNote = generatedNote
                        selectedTab = 1
                    }
                },
                onGenerateAssessment = { level, term, docType, topics ->
                    viewModel.generateAiAssessment(level, term, docType, topics) { generatedDoc ->
                        showAiDialog = false
                        pendingAiAssessment = generatedDoc
                        assessmentsSectionTab = 0
                        selectedTab = 2
                    }
                }
            )
        }

        if (showScannerDialog) {
            ExerciseScannerDialog(
                aiState = aiState,
                scannedResult = scannedResult,
                onDismiss = {
                    showScannerDialog = false
                    viewModel.resetScanResult()
                },
                onResetScan = { viewModel.resetScanResult() },
                onScanBitmap = { bmp, mode, lvl ->
                    viewModel.scanExerciseImage(bmp, mode, lvl)
                },
                onInsertIntoAssessment = { result, lvl ->
                    showScannerDialog = false
                    viewModel.resetScanResult()
                    pendingAiAssessment = AssessmentDoc(
                        title = result.title.ifBlank { "تمرين مستخرج بالكاميرا" },
                        docType = AssessmentType.SUPPORT_SERIES.code,
                        level = lvl.code,
                        durationLabel = "1 ساعة",
                        totalPoints = result.points.coerceIn(1L, 20L),
                        exercises = listOf(
                            ExerciseItem(
                                title = result.title.ifBlank { "التمرين 1" },
                                points = result.points.coerceIn(1L, 20L),
                                statement = result.statement,
                                solution = buildString {
                                    append(result.solution)
                                    if (result.feedback.isNotBlank()) {
                                        append("\n\nملاحظات وتقييم:\n")
                                        append(result.feedback)
                                    }
                                }
                            )
                        )
                    )
                    assessmentsSectionTab = 0
                    selectedTab = 2
                },
                onCreateLessonNoteFromScan = { result, lvl ->
                    showScannerDialog = false
                    viewModel.resetScanResult()
                    val scanTitle = result.title.ifBlank { "نشاط تطبيقي ممسوح" }
                    val scanEvals = LessonNote.defaultStageEvaluations(scanTitle, "أنشطة عددية")
                    pendingAiNote = LessonNote(
                        level = lvl.code,
                        sequenceTitle = "مقطع مستخرج من الكتاب المدرسي",
                        resourceTitle = scanTitle,
                        warmUpEval = scanEvals.warmUp,
                        discoveryEval = scanEvals.discovery,
                        summaryStage = result.solution,
                        summaryEval = scanEvals.summary,
                        applicationStage = result.statement,
                        applicationEval = scanEvals.application,
                        pedagogicalNotes = result.feedback
                    )
                    selectedTab = 1
                }
            )
        }

        if (showRemindersDialog) {
            RemindersDialog(
                prefs = userPrefs,
                timetableSlots = timetableSlots,
                onUpdateClassReminders = { enabled, lead ->
                    scope.launch { prefsRepo.setClassReminders(enabled, lead) }
                },
                onSaveTasks = { updatedTasks ->
                    scope.launch { prefsRepo.saveTasks(updatedTasks) }
                },
                onMessage = { msg -> viewModel.notifyMessage(msg) },
                onDismiss = { showRemindersDialog = false }
            )
        }
    }
}
