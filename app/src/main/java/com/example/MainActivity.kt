package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.configureAppCheck
import com.example.auth.AuthManager
import com.example.data.AssessmentDoc
import com.example.data.AssessmentType
import com.example.data.ExerciseItem
import com.example.data.LessonNote
import com.example.data.OstoraRepository
import com.example.data.PaymentConfig
import com.example.data.StarterNoteTemplate
import com.example.data.SubscriptionStatus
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
import com.example.ui.screens.SubscriptionScreen
import com.example.ui.theme.OstoraDzTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            OstoraDzTheme {
                OstoraAppRoot()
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
fun OstoraAppRoot() {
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
        key(user.uid) {
            AuthenticatedOstoraShell(
                currentUserId = user.uid,
                userDisplayName = user.displayName.orEmpty(),
                userEmail = user.email,
                userPhone = user.phoneNumber,
                connectedProviders = AuthManager.getConnectedAuthMethods(user),
                accountCreatedTimestamp = user.metadata?.creationTimestamp
            )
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
    accountCreatedTimestamp: Long?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingExportJson by remember { mutableStateOf<String?>(null) }
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: OstoraViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                OstoraViewModel(
                    repository = OstoraRepository(db),
                    currentUserId = currentUserId,
                    defaultDisplayName = userDisplayName
                )
            }
        }
    )


    val exportDataLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val json = pendingExportJson
        pendingExportJson = null
        if (uri != null && json != null) {
            scope.launch(Dispatchers.IO) {
                val result = runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("تعذر فتح الملف المختار")
                }
                withContext(Dispatchers.Main) {
                    viewModel.notifyMessage(
                        result.fold({ "حُفظ ملف البيانات في المكان الذي اخترته." }, { "تعذر حفظ الملف في المكان المختار؛ تحقق من المساحة والصلاحيات." })
                    )
                }
            }
        } else if (uri == null) {
            viewModel.notifyMessage("أُلغي حفظ نسخة البيانات؛ لم يُحذف شيء من الحساب.")
        }
    }
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val notesState by viewModel.lessonNotesState.collectAsStateWithLifecycle()
    val assessmentsState by viewModel.assessmentsState.collectAsStateWithLifecycle()
    val logsState by viewModel.pedagogicalLogsState.collectAsStateWithLifecycle()
    val gradesState by viewModel.studentGradesState.collectAsStateWithLifecycle()
    val timetableState by viewModel.timetableSlotsState.collectAsStateWithLifecycle()
    val attendanceState by viewModel.attendanceState.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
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
    var assessmentsSectionTab by rememberSaveable { mutableIntStateOf(0) }
    var showSubscriptionScreen by rememberSaveable { mutableStateOf(false) }
    var showAiDialog by rememberSaveable { mutableStateOf(false) }
    var showScannerDialog by rememberSaveable { mutableStateOf(false) }
    var aiDialogMode by rememberSaveable { mutableIntStateOf(0) }
    var pendingTemplate by remember { mutableStateOf<StarterNoteTemplate?>(null) }
    var pendingAiNote by remember { mutableStateOf<LessonNote?>(null) }
    var pendingAiAssessment by remember { mutableStateOf<AssessmentDoc?>(null) }

    val profile = (profileState as? UiState.Success)?.data
    val notes = (notesState as? UiState.Success)?.data.orEmpty()
    val assessments = (assessmentsState as? UiState.Success)?.data.orEmpty()
    val logs = (logsState as? UiState.Success)?.data.orEmpty()
    val grades = (gradesState as? UiState.Success)?.data.orEmpty()
    val timetableSlots = (timetableState as? UiState.Success)?.data.orEmpty()
    val attendanceRecords = (attendanceState as? UiState.Success)?.data.orEmpty()
    val paymentConfig = (paymentConfigState as? UiState.Success)?.data ?: PaymentConfig()
    val mySubRequests = (mySubRequestsState as? UiState.Success)?.data.orEmpty()
    val adminSubRequests = (adminSubRequestsState as? UiState.Success)?.data.orEmpty()
    val adminActivationCodes = (adminActivationCodesState as? UiState.Success)?.data.orEmpty()
    val isProActive = profile?.hasProAccess(isAdmin) ?: isAdmin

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
                            isAdmin = isAdmin,
                            paymentConfig = paymentConfig,
                            myRequests = mySubRequests,
                            adminRequests = adminSubRequests,
                            adminActivationCodes = adminActivationCodes,
                            onBack = { showSubscriptionScreen = false },
                            onSubmitPayment = { plan, method, receipt, payer, note, onDone ->
                                viewModel.submitSubscriptionPayment(plan, method, receipt, payer, note, onDone)
                            },
                            onRedeemCode = { code, onDone ->
                                viewModel.redeemActivationCode(code, onDone)
                            },
                            onCreateActivationCode = { plan, note, onCreated ->
                                viewModel.createActivationCode(plan, note, onCreated)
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
                                isAdmin = isAdmin,
                                notes = notes,
                                assessments = assessments,
                                logs = logs,
                                grades = grades,
                                timetableSlots = timetableSlots,
                                attendanceCount = attendanceRecords.size,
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
                                onNavigateToNotes = { selectedTab = 1 },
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
                                    selectedTab = 1
                                }
                            )
                            1 -> LessonNotesScreen(
                                notes = notes,
                                profile = profile,
                                isProActive = isProActive,
                                pendingTemplate = pendingTemplate,
                                onConsumePendingTemplate = { pendingTemplate = null },
                                pendingAiNote = pendingAiNote,
                                onConsumePendingAiNote = { pendingAiNote = null },
                                onOpenAiGenerator = {
                                    aiDialogMode = 0
                                    viewModel.resetAiState()
                                    showAiDialog = true
                                },
                                onSaveNote = { note, onDone -> viewModel.saveLessonNote(note, onDone) },
                                onImportTemplates = { templates -> viewModel.importStarterTemplates(templates) },
                                onDeleteNote = { id -> viewModel.deleteLessonNote(id) },
                                onRequirePro = { showSubscriptionScreen = true },
                                onMessage = { msg -> viewModel.notifyMessage(msg) }
                            )
                            2 -> AssessmentsScreen(
                                assessments = assessments,
                                profile = profile,
                                isProActive = isProActive,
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
                                aiState = aiState,
                                onToggleResource = { key -> viewModel.toggleCurriculumResource(key) },
                                onToggleTenureItem = { key -> viewModel.toggleTenureChecklistItem(key) },
                                onSaveLog = { log, onDone -> viewModel.savePedagogicalLog(log, onDone) },
                                onDeleteLog = { id -> viewModel.deletePedagogicalLog(id) },
                                onSaveGrade = { grade, onDone -> viewModel.saveStudentGrade(grade, onDone) },
                                onDeleteGrade = { id -> viewModel.deleteStudentGrade(id) },
                                onImportGradesBatch = { list, onDone -> viewModel.importStudentGradesBatch(list, onDone) },
                                onAutoFillObservations = { list -> viewModel.autoFillRaqmanaObservations(list) },
                                onGenerateRemediation = { classLabel, level, term, focus ->
                                    viewModel.generateAiRemediationWorksheet(
                                        classLabel = classLabel,
                                        level = level,
                                        term = term,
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
                                onMessage = { msg -> viewModel.notifyMessage(msg) }
                            )
                            else -> ProfileScreen(
                                profile = profile,
                                isAdmin = isAdmin,
                                userEmail = userEmail,
                                userPhone = userPhone,
                                connectedProviders = connectedProviders,
                                accountCreatedTimestamp = accountCreatedTimestamp,
                                notesCount = notes.size,
                                assessmentsCount = assessments.size,
                                onOpenSubscription = { showSubscriptionScreen = true },
                                onSave = { name, wilaya, school, year, levels ->
                                    viewModel.saveProfileHeader(name, wilaya, school, year, levels)
                                },
                                onExportData = {
                                    viewModel.exportMyData { json ->
                                        pendingExportJson = json
                                        exportDataLauncher.launch("OstoraDz2-my-data.json")
                                    }
                                },
                                onDeleteAccount = {
                                    viewModel.deleteMyAccount {
                                        context.cacheDir.resolve("exports").deleteRecursively()
                                        AuthManager.signOut(context, credentialManager, scope)
                                    }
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
                    pendingAiNote = LessonNote(
                        level = lvl.code,
                        sequenceTitle = "مقطع مستخرج من الكتاب المدرسي",
                        resourceTitle = result.title.ifBlank { "نشاط تطبيقي ممسوح" },
                        applicationStage = result.statement,
                        summaryStage = result.solution,
                        pedagogicalNotes = result.feedback
                    )
                    selectedTab = 1
                }
            )
        }
    }
}
