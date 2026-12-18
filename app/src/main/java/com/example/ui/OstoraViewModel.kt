package com.example.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ExerciseScanMode
import com.example.ai.PedagogicalAiService
import com.example.ai.ScannedExerciseResult
import com.example.data.AcademicTerm
import com.example.data.ActivationCode
import com.example.data.AlgerianCurriculumCatalog
import com.example.data.AssessmentDoc
import com.example.data.AssessmentType
import com.example.data.AttendanceRecord
import com.example.data.CustomExercise
import com.example.data.LessonNote
import com.example.data.LogActivityType
import com.example.data.MathLevel
import com.example.data.NoteTemplateStyle
import com.example.data.OstoraRepository
import com.example.data.PaymentConfig
import com.example.data.PaymentMethod
import com.example.data.PedagogicalLog
import com.example.data.StarterNoteTemplate
import com.example.data.StudentGrade
import com.example.data.SubscriptionPlan
import com.example.data.SubscriptionRequest
import com.example.data.TeacherProfile
import com.example.data.TimetableSlot
import com.example.data.toLessonNote
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiGenerationState {
    data object Idle : AiGenerationState
    data class Loading(val streamedChars: Int = 0) : AiGenerationState
    data class Error(val message: String) : AiGenerationState
}

class OstoraViewModel(
    private val repository: OstoraRepository,
    private val currentUserId: String,
    defaultDisplayName: String,
    private val aiService: PedagogicalAiService = PedagogicalAiService()
) : ViewModel() {

    val isAdmin: Boolean = repository.isCurrentUserAdmin()

    private val _feedbackMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val feedbackMessage: SharedFlow<String> = _feedbackMessage.asSharedFlow()

    private val _aiState = MutableStateFlow<AiGenerationState>(AiGenerationState.Idle)
    val aiState: StateFlow<AiGenerationState> = _aiState.asStateFlow()

    private val _difficultiesAiState = MutableStateFlow<AiGenerationState>(AiGenerationState.Idle)
    val difficultiesAiState: StateFlow<AiGenerationState> = _difficultiesAiState.asStateFlow()

    private val _scannedResult = MutableStateFlow<ScannedExerciseResult?>(null)
    val scannedResult: StateFlow<ScannedExerciseResult?> = _scannedResult.asStateFlow()

    val profileState: StateFlow<UiState<TeacherProfile?>> = repository.observeProfile(currentUserId)
        .map<TeacherProfile?, UiState<TeacherProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing profile", root)
            emit(UiState.Error(root.message ?: "تعذر تحميل ملف الأستاذ"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val lessonNotesState: StateFlow<UiState<List<LessonNote>>> = repository.observeLessonNotes(currentUserId)
        .map<List<LessonNote>, UiState<List<LessonNote>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing lesson notes", root)
            emit(UiState.Error(root.message ?: "تعذر تحميل المذكرات"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val assessmentsState: StateFlow<UiState<List<AssessmentDoc>>> = repository.observeAssessments(currentUserId)
        .map<List<AssessmentDoc>, UiState<List<AssessmentDoc>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing assessments", root)
            emit(UiState.Error(root.message ?: "تعذر تحميل الفروض والاختبارات"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val customExercisesState: StateFlow<UiState<List<CustomExercise>>> =
        repository.observeCustomExercises(currentUserId)
            .map<List<CustomExercise>, UiState<List<CustomExercise>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing custom exercises", root)
                emit(UiState.Error(root.message ?: "تعذر تحميل التمارين المخصصة"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val pedagogicalLogsState: StateFlow<UiState<List<PedagogicalLog>>> = repository.observePedagogicalLogs(currentUserId)
        .map<List<PedagogicalLog>, UiState<List<PedagogicalLog>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing pedagogical logs", root)
            emit(UiState.Error(root.message ?: "تعذر تحميل دفتر النصوص"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val studentGradesState: StateFlow<UiState<List<StudentGrade>>> = repository.observeStudentGrades(currentUserId)
        .map<List<StudentGrade>, UiState<List<StudentGrade>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing student grades", root)
            emit(UiState.Error(root.message ?: "تعذر تحميل دفتر التنقيط"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val timetableSlotsState: StateFlow<UiState<List<TimetableSlot>>> = repository.observeTimetableSlots(currentUserId)
        .map<List<TimetableSlot>, UiState<List<TimetableSlot>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing timetable slots", root)
            emit(UiState.Error(root.message ?: "تعذر تحميل جدول التوقيت"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val attendanceState: StateFlow<UiState<List<AttendanceRecord>>> = repository.observeAttendanceRecords(currentUserId)
        .map<List<AttendanceRecord>, UiState<List<AttendanceRecord>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing attendance records", root)
            emit(UiState.Error(root.message ?: "تعذر تحميل دفتر الغيابات"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val paymentConfigState: StateFlow<UiState<PaymentConfig>> = repository.observePaymentConfig()
        .map<PaymentConfig, UiState<PaymentConfig>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing payment config", root)
            emit(UiState.Success(PaymentConfig()))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Success(PaymentConfig())
        )

    val mySubscriptionRequestsState: StateFlow<UiState<List<SubscriptionRequest>>> =
        repository.observeMySubscriptionRequests(currentUserId)
            .map<List<SubscriptionRequest>, UiState<List<SubscriptionRequest>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing user subscription requests", root)
                emit(UiState.Error(root.message ?: "تعذر تحميل طلبات الاشتراك"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val adminSubscriptionRequestsState: StateFlow<UiState<List<SubscriptionRequest>>> =
        if (isAdmin) {
            repository.observeAllSubscriptionRequests()
                .map<List<SubscriptionRequest>, UiState<List<SubscriptionRequest>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val root = firestoreError ?: error
                    Log.w(TAG, "Error observing admin subscription requests", root)
                    emit(UiState.Error(root.message ?: "تعذر تحميل طلبات الاشتراكات"))
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    initialValue = UiState.Success(emptyList())
                )
        } else {
            MutableStateFlow<UiState<List<SubscriptionRequest>>>(UiState.Success(emptyList())).asStateFlow()
        }

    val adminActivationCodesState: StateFlow<UiState<List<ActivationCode>>> =
        if (isAdmin) {
            repository.observeActivationCodes()
                .map<List<ActivationCode>, UiState<List<ActivationCode>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val root = firestoreError ?: error
                    Log.w(TAG, "Error observing activation codes", root)
                    emit(UiState.Error(root.message ?: "تعذر تحميل رموز التفعيل"))
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    initialValue = UiState.Success(emptyList())
                )
        } else {
            MutableStateFlow<UiState<List<ActivationCode>>>(UiState.Success(emptyList())).asStateFlow()
        }

    init {
        viewModelScope.launch {
            repository.ensureProfileInitialized(defaultDisplayName)
        }
    }

    // --- AI PEDAGOGICAL ASSISTANT ---

    fun resetAiState() {
        _aiState.value = AiGenerationState.Idle
    }

    fun resetScanResult() {
        _scannedResult.value = null
        _aiState.value = AiGenerationState.Idle
    }

    fun generateAiLessonNote(
        level: MathLevel,
        term: AcademicTerm,
        domain: String,
        topic: String,
        style: NoteTemplateStyle,
        onGenerated: (LessonNote) -> Unit
    ) {
        val profile = (profileState.value as? UiState.Success)?.data
        val teacherName = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"
        val schoolName = profile?.schoolName.orEmpty()

        viewModelScope.launch {
            _aiState.value = AiGenerationState.Loading(0)
            try {
                val note = aiService.generateLessonNote(
                    level = level,
                    term = term,
                    domain = domain,
                    topic = topic,
                    style = style,
                    teacherName = teacherName,
                    schoolName = schoolName,
                    onProgressChars = { count ->
                        _aiState.value = AiGenerationState.Loading(count)
                    }
                )
                _aiState.value = AiGenerationState.Idle
                _feedbackMessage.tryEmit("تم توليد المذكرة بالذكاء الاصطناعي باسم ($teacherName)")
                onGenerated(note)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI lesson note generation timed out", e)
                _aiState.value = AiGenerationState.Error("انتهت مهلة التوليد. يرجى التحقق من الاتصال والمحاولة مجدداً.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI lesson note generation failed", e)
                _aiState.value = AiGenerationState.Error(
                    e.localizedMessage ?: "تعذر توليد المذكرة بالذكاء الاصطناعي حالياً."
                )
            }
        }
    }

    fun resetDifficultiesAiState() {
        _difficultiesAiState.value = AiGenerationState.Idle
    }

    fun generateExpectedDifficulties(
        level: MathLevel,
        term: AcademicTerm,
        domain: String,
        sequenceTitle: String,
        resourceTitle: String,
        onGenerated: (String) -> Unit
    ) {
        viewModelScope.launch {
            _difficultiesAiState.value = AiGenerationState.Loading(0)
            try {
                val text = aiService.suggestExpectedDifficulties(
                    level = level,
                    term = term,
                    domain = domain,
                    sequenceTitle = sequenceTitle,
                    resourceTitle = resourceTitle,
                    onProgressChars = { count ->
                        _difficultiesAiState.value = AiGenerationState.Loading(count)
                    }
                )
                _difficultiesAiState.value = AiGenerationState.Idle
                _feedbackMessage.tryEmit("تم استخراج الصعوبات المتوقعة من المنهاج والدليل والوثيقة المرافقة")
                onGenerated(text)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI expected difficulties lookup timed out", e)
                val msg = "انتهت مهلة البحث عن الصعوبات المتوقعة. يرجى المحاولة مجدداً."
                _difficultiesAiState.value = AiGenerationState.Error(msg)
                _feedbackMessage.tryEmit(msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI expected difficulties lookup failed", e)
                val msg = e.localizedMessage ?: "تعذر البحث عن الصعوبات المتوقعة بالذكاء الاصطناعي حالياً."
                _difficultiesAiState.value = AiGenerationState.Error(msg)
                _feedbackMessage.tryEmit(msg)
            }
        }
    }

    fun generateAiAssessment(
        level: MathLevel,
        term: AcademicTerm,
        docType: AssessmentType,
        topics: String,
        onGenerated: (AssessmentDoc) -> Unit
    ) {
        val profile = (profileState.value as? UiState.Success)?.data
        val teacherName = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"
        val schoolName = profile?.schoolName.orEmpty()

        viewModelScope.launch {
            _aiState.value = AiGenerationState.Loading(0)
            try {
                val doc = aiService.generateAssessment(
                    level = level,
                    term = term,
                    docType = docType,
                    topics = topics,
                    teacherName = teacherName,
                    schoolName = schoolName,
                    onProgressChars = { count ->
                        _aiState.value = AiGenerationState.Loading(count)
                    }
                )
                _aiState.value = AiGenerationState.Idle
                _feedbackMessage.tryEmit("تم توليد ${docType.arabicLabel} مع التصحيح النموذجي باسم ($teacherName)")
                onGenerated(doc)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI assessment generation timed out", e)
                _aiState.value = AiGenerationState.Error("انتهت مهلة التوليد. يرجى المحاولة مجدداً.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI assessment generation failed", e)
                _aiState.value = AiGenerationState.Error(
                    e.localizedMessage ?: "تعذر توليد الموضوع بالذكاء الاصطناعي حالياً."
                )
            }
        }
    }

    // --- GRADEBOOK & TIMETABLE ---

    fun saveStudentGrade(grade: StudentGrade, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveStudentGrade(grade)
                .onSuccess {
                    _feedbackMessage.tryEmit("تم حفظ نقاط التلميذ ${grade.studentName}")
                    onSuccess()
                }
                .onFailure {
                    _feedbackMessage.tryEmit(it.message ?: "تعذر حفظ نقاط التلميذ")
                }
        }
    }

    fun deleteStudentGrade(gradeId: String) {
        viewModelScope.launch {
            repository.deleteStudentGrade(gradeId)
                .onSuccess { _feedbackMessage.tryEmit("تم حذف سجل النقاط") }
                .onFailure { _feedbackMessage.tryEmit("تعذر حذف السجل") }
        }
    }

    fun saveTimetableSlot(slot: TimetableSlot, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveTimetableSlot(slot)
                .onSuccess {
                    _feedbackMessage.tryEmit("تم حفظ الحصة في جدول التوقيت الأسبوعي")
                    onSuccess()
                }
                .onFailure {
                    _feedbackMessage.tryEmit(it.message ?: "تعذر حفظ الحصة")
                }
        }
    }

    fun deleteTimetableSlot(slotId: String) {
        viewModelScope.launch {
            repository.deleteTimetableSlot(slotId)
                .onSuccess { _feedbackMessage.tryEmit("تم حذف الحصة من الجدول") }
                .onFailure { _feedbackMessage.tryEmit("تعذر حذف الحصة") }
        }
    }

    fun logSlotToDailyNotebook(
        slot: TimetableSlot,
        homeworkNote: String = "",
        observationNote: String = "",
        markResourceKey: String? = null
    ) {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val title = slot.linkedNoteTitle.ifBlank {
            "حصة رياضيات (${slot.startTime} - ${slot.endTime})"
        }
        val finalObs = observationNote.trim().ifBlank {
            if (slot.room.isNotBlank()) "تم الترحيل من جدول التوقيت (${slot.room})" else "تم الترحيل من جدول التوقيت"
        }
        val entry = PedagogicalLog(
            classGroup = slot.classGroup,
            level = slot.level,
            sessionDate = today,
            activityType = LogActivityType.LESSON.code,
            lessonTitle = title,
            homeworkNote = homeworkNote.trim().take(500),
            observation = finalObs.take(1000)
        )
        viewModelScope.launch {
            repository.savePedagogicalLog(entry)
                .onSuccess {
                    if (!markResourceKey.isNullOrBlank()) {
                        val currentProfile = (profileState.value as? UiState.Success)?.data
                        if (currentProfile != null && markResourceKey !in currentProfile.completedResources) {
                            repository.updateCompletedResources(currentProfile.completedResources + markResourceKey)
                        }
                        _feedbackMessage.tryEmit("تم ترحيل حصة ${slot.classGroup} إلى دفتر النصوص وتحديث التدرج السنوي ✓")
                    } else {
                        _feedbackMessage.tryEmit("تم ترحيل حصة ${slot.classGroup} تلقائياً إلى دفتر النصوص")
                    }
                }
                .onFailure {
                    _feedbackMessage.tryEmit(it.message ?: "تعذر ترحيل الحصة إلى الدفتر اليومي")
                }
        }
    }

    fun autoFillRaqmanaObservations(grades: List<StudentGrade>) {
        if (grades.isEmpty()) return
        viewModelScope.launch {
            var updatedCount = 0
            for (g in grades) {
                val autoRemark = com.example.data.GradeCsvHelper.generateAutoObservation(
                    avg = g.computeTermAverage(),
                    continuousEval = g.continuousEval
                )
                if (g.observation != autoRemark) {
                    val res = repository.saveStudentGrade(g.copy(observation = autoRemark))
                    if (res.isSuccess) updatedCount += 1
                }
            }
            if (updatedCount > 0) {
                _feedbackMessage.tryEmit("تم توليد وحفظ ملاحظات الرقمنة لـ $updatedCount تلميذ تلقائياً")
            } else {
                _feedbackMessage.tryEmit("ملاحظات جميع التلاميذ محدّثة بالفعل")
            }
        }
    }

    // --- AI REMEDIATION & CAMERA EXERCISE SCANNER ---

    fun generateAiRemediationWorksheet(
        classLabel: String,
        level: MathLevel,
        term: AcademicTerm,
        strugglingStudents: List<StudentGrade>,
        focusTopics: String,
        onGenerated: (AssessmentDoc) -> Unit
    ) {
        val profile = (profileState.value as? UiState.Success)?.data
        val teacherName = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"
        val schoolName = profile?.schoolName.orEmpty()

        viewModelScope.launch {
            _aiState.value = AiGenerationState.Loading(0)
            try {
                val doc = aiService.generateRemediationWorksheet(
                    classLabel = classLabel,
                    level = level,
                    term = term,
                    strugglingStudents = strugglingStudents,
                    focusTopics = focusTopics,
                    teacherName = teacherName,
                    schoolName = schoolName,
                    onProgressChars = { count -> _aiState.value = AiGenerationState.Loading(count) }
                )
                _aiState.value = AiGenerationState.Idle
                _feedbackMessage.tryEmit("تم توليد بطاقة المعالجة البيداغوجية لقسم $classLabel بنجاح")
                onGenerated(doc)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI remediation generation timed out", e)
                _aiState.value = AiGenerationState.Error("انتهت مهلة توليد بطاقة المعالجة، يرجى إعادة المحاولة.")
                _feedbackMessage.tryEmit("انتهت مهلة توليد بطاقة المعالجة، يرجى إعادة المحاولة.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI remediation generation failed", e)
                val msg = e.localizedMessage ?: "تعذر توليد بطاقة المعالجة حالياً."
                _aiState.value = AiGenerationState.Error(msg)
                _feedbackMessage.tryEmit(msg)
            }
        }
    }

    fun scanExerciseImage(
        bitmap: Bitmap,
        mode: ExerciseScanMode,
        level: MathLevel
    ) {
        viewModelScope.launch {
            _scannedResult.value = null
            _aiState.value = AiGenerationState.Loading(0)
            try {
                val result = aiService.scanExerciseFromBitmap(
                    bitmap = bitmap,
                    mode = mode,
                    level = level,
                    onProgressChars = { count -> _aiState.value = AiGenerationState.Loading(count) }
                )
                _aiState.value = AiGenerationState.Idle
                _scannedResult.value = result
                _feedbackMessage.tryEmit("تم تحليل الصورة بالذكاء الاصطناعي بنجاح")
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI exercise scan timed out", e)
                _aiState.value = AiGenerationState.Error("انتهت مهلة قراءة الصورة. تأكد من الاتصال وأعد المحاولة.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI exercise scan failed", e)
                _aiState.value = AiGenerationState.Error(
                    e.localizedMessage ?: "تعذر تحليل الصورة بالذكاء الاصطناعي حالياً."
                )
            }
        }
    }

    // --- ATTENDANCE & CSV GRADE IMPORT ---

    fun saveAttendanceRecord(record: AttendanceRecord, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveAttendanceRecord(record)
                .onSuccess {
                    _feedbackMessage.tryEmit("تم تحديث متابعة التلميذ ${record.studentName}")
                    onSuccess()
                }
                .onFailure {
                    _feedbackMessage.tryEmit(it.message ?: "تعذر حفظ سجل المتابعة")
                }
        }
    }

    fun deleteAttendanceRecord(recordId: String) {
        viewModelScope.launch {
            repository.deleteAttendanceRecord(recordId)
                .onSuccess { _feedbackMessage.tryEmit("تم حذف سجل الحضور") }
                .onFailure { _feedbackMessage.tryEmit("تعذر حذف السجل") }
        }
    }

    fun syncAttendanceToGradebook(record: AttendanceRecord) {
        val evalScore = record.computeContinuousEvalScore()
        val existingGrades = (studentGradesState.value as? UiState.Success)?.data.orEmpty()
        val matched = existingGrades.firstOrNull { g ->
            g.studentName.trim().equals(record.studentName.trim(), ignoreCase = true) &&
                g.classGroup.trim().equals(record.classGroup.trim(), ignoreCase = true) &&
                g.term == record.term
        }
        val target = if (matched != null) {
            matched.copy(continuousEval = evalScore)
        } else {
            StudentGrade(
                classGroup = record.classGroup,
                level = record.level,
                term = record.term,
                studentName = record.studentName,
                continuousEval = evalScore,
                testScore = 0.0,
                examScore = 0.0,
                observation = "تم الترحيل من دفتر الغيابات والمشاركة"
            )
        }
        viewModelScope.launch {
            repository.saveStudentGrade(target)
                .onSuccess {
                    _feedbackMessage.tryEmit("تم ترحيل نقطة التقويم المستمر ($evalScore/20) لـ ${record.studentName} إلى دفتر التنقيط")
                }
                .onFailure {
                    _feedbackMessage.tryEmit(it.message ?: "تعذر ترحيل التقويم المستمر")
                }
        }
    }

    fun syncAllAttendanceToGradebook(records: List<AttendanceRecord>) {
        if (records.isEmpty()) return
        val existingGrades = (studentGradesState.value as? UiState.Success)?.data.orEmpty()
        val batchTargets = records.map { record ->
            val evalScore = record.computeContinuousEvalScore()
            val matched = existingGrades.firstOrNull { g ->
                g.studentName.trim().equals(record.studentName.trim(), ignoreCase = true) &&
                    g.classGroup.trim().equals(record.classGroup.trim(), ignoreCase = true) &&
                    g.term == record.term
            }
            if (matched != null) {
                matched.copy(continuousEval = evalScore)
            } else {
                StudentGrade(
                    classGroup = record.classGroup,
                    level = record.level,
                    term = record.term,
                    studentName = record.studentName,
                    continuousEval = evalScore,
                    testScore = 0.0,
                    examScore = 0.0,
                    observation = "تم الترحيل الجماعي من دفتر الغيابات والمشاركة"
                )
            }
        }
        viewModelScope.launch {
            repository.saveStudentGradesBatch(batchTargets)
                .onSuccess { count ->
                    _feedbackMessage.tryEmit("تم ترحيل نقاط التقويم المستمر لـ $count تلميذ إلى دفتر التنقيط دفعةً واحدة ✓")
                }
                .onFailure {
                    _feedbackMessage.tryEmit(it.message ?: "تعذر ترحيل القسم كاملاً إلى دفتر التنقيط")
                }
        }
    }

    fun importStudentGradesBatch(grades: List<StudentGrade>, onSuccess: () -> Unit = {}) {
        if (grades.isEmpty()) {
            _feedbackMessage.tryEmit("لم يتم العثور على صفوف صالحة للاستيراد")
            return
        }
        viewModelScope.launch {
            repository.saveStudentGradesBatch(grades)
                .onSuccess { count ->
                    _feedbackMessage.tryEmit("تم استيراد وحفظ نقاط $count تلميذ بنجاح")
                    onSuccess()
                }
                .onFailure {
                    _feedbackMessage.tryEmit(it.message ?: "تعذر استيراد ملف النقاط")
                }
        }
    }

    // --- SUBSCRIPTION PAYMENTS & PROFILE ---

    fun submitSubscriptionPayment(
        plan: SubscriptionPlan,
        method: PaymentMethod,
        receiptRef: String,
        payerName: String,
        note: String,
        receiptImageBase64: String = "",
        onSuccess: () -> Unit = {}
    ) {
        val teacherName = (profileState.value as? UiState.Success)?.data?.fullName.orEmpty()
        viewModelScope.launch {
            repository.submitSubscriptionPayment(
                plan = plan,
                method = method,
                receiptRef = receiptRef,
                payerName = payerName,
                note = note,
                teacherName = teacherName,
                receiptImageBase64 = receiptImageBase64
            ).onSuccess {
                _feedbackMessage.tryEmit("تم إرسال وصل الدفع بنجاح! سيتم تفعيل اشتراكك بعد المراجعة.")
                onSuccess()
            }.onFailure {
                _feedbackMessage.tryEmit(it.message ?: "تعذر إرسال طلب الدفع")
            }
        }
    }

    fun redeemActivationCode(
        code: String,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val teacherName = (profileState.value as? UiState.Success)?.data?.fullName.orEmpty()
        viewModelScope.launch {
            repository.redeemActivationCode(code, teacherName)
                .onSuccess { receipt ->
                    val validityLabel = if (receipt.durationDays > 0) "لمدة ${receipt.durationDays} يوم" else "بتفعيل دائم"
                    val msg = "مبارك! تم تفعيل ${receipt.plan.arabicTitle} ($validityLabel) بنجاح."
                    _feedbackMessage.tryEmit(msg)
                    onResult(true, msg)
                }
                .onFailure { err ->
                    val msg = err.message ?: "تعذر التحقق من رمز التفعيل"
                    _feedbackMessage.tryEmit(msg)
                    onResult(false, msg)
                }
        }
    }

    fun extractActivationCode(rawInput: String): String =
        repository.extractActivationCode(rawInput)

    fun createActivationCodeBatch(
        plan: SubscriptionPlan,
        count: Int,
        durationDays: Int,
        note: String,
        onCreated: (List<String>) -> Unit = {}
    ) {
        if (!isAdmin) return
        viewModelScope.launch {
            repository.createActivationCodeBatch(plan, count, durationDays, note)
                .onSuccess { codes ->
                    val msg = if (codes.size == 1) {
                        "تم توليد رمز التفعيل الجديد: ${codes.first()}"
                    } else {
                        "تم توليد ${codes.size} رموز تفعيل ونسخها بنجاح"
                    }
                    _feedbackMessage.tryEmit(msg)
                    onCreated(codes)
                }
                .onFailure {
                    _feedbackMessage.tryEmit(it.message ?: "تعذر توليد رموز التفعيل")
                    onCreated(emptyList())
                }
        }
    }

    fun toggleActivationCodeDisabled(codeId: String, disabled: Boolean) {
        if (!isAdmin) return
        viewModelScope.launch {
            repository.toggleActivationCodeDisabled(codeId, disabled)
                .onSuccess {
                    _feedbackMessage.tryEmit(
                        if (disabled) "تم إيقاف الرمز $codeId مؤقتاً"
                        else "تم إعادة تفعيل الرمز $codeId"
                    )
                }
                .onFailure { _feedbackMessage.tryEmit(it.message ?: "تعذر تحديث حالة الرمز") }
        }
    }

    fun adminUpdateTeacherSubscription(
        targetUid: String,
        active: Boolean,
        plan: SubscriptionPlan,
        durationDays: Int
    ) {
        if (!isAdmin) return
        viewModelScope.launch {
            repository.adminUpdateTeacherSubscription(targetUid, active, plan, durationDays)
                .onSuccess {
                    _feedbackMessage.tryEmit(
                        if (active) "تم تفعيل/تمديد اشتراك الأستاذ (${plan.arabicTitle})"
                        else "تم إلغاء تفعيل اشتراك الأستاذ"
                    )
                }
                .onFailure { _feedbackMessage.tryEmit(it.message ?: "تعذر تحديث اشتراك الأستاذ") }
        }
    }

    fun deleteActivationCode(codeId: String) {
        if (!isAdmin) return
        viewModelScope.launch {
            repository.deleteActivationCode(codeId)
                .onSuccess { _feedbackMessage.tryEmit("تم حذف رمز التفعيل $codeId") }
                .onFailure { _feedbackMessage.tryEmit(it.message ?: "تعذر حذف رمز التفعيل") }
        }
    }

    fun savePaymentConfig(
        accountHolder: String,
        ccpAccount: String,
        baridiMobRip: String,
        supportContact: String,
        onSuccess: () -> Unit = {}
    ) {
        if (!isAdmin) return
        viewModelScope.launch {
            repository.savePaymentConfig(accountHolder, ccpAccount, baridiMobRip, supportContact)
                .onSuccess {
                    _feedbackMessage.tryEmit("تم تحديث بيانات الدفع (CCP / BaridiMob)")
                    onSuccess()
                }
                .onFailure {
                    _feedbackMessage.tryEmit(it.message ?: "تعذر حفظ بيانات الدفع")
                }
        }
    }

    fun reviewSubscriptionRequest(
        request: SubscriptionRequest,
        approve: Boolean,
        adminNote: String
    ) {
        if (!isAdmin) return
        viewModelScope.launch {
            repository.reviewSubscriptionRequest(request, approve, adminNote)
                .onSuccess {
                    _feedbackMessage.tryEmit(
                        if (approve) "تم تفعيل اشتراك ${request.teacherName} بنجاح"
                        else "تم رفض الطلب وتسجيل الملاحظة"
                    )
                }
                .onFailure {
                    _feedbackMessage.tryEmit(it.message ?: "تعذر تحديث حالة الاشتراك")
                }
        }
    }

    fun saveProfileHeader(
        fullName: String,
        wilaya: String,
        schoolName: String,
        academicYear: String,
        taughtLevels: List<String>,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.saveProfileHeader(fullName, wilaya, schoolName, academicYear, taughtLevels)
                .onSuccess {
                    _feedbackMessage.tryEmit("تم حفظ بيانات الأستاذ والمؤسسة بنجاح")
                    onSuccess()
                }
                .onFailure {
                    _feedbackMessage.tryEmit(it.message ?: "تعذر حفظ البيانات")
                }
        }
    }

    fun toggleCurriculumResource(resourceKey: String) {
        val currentProfile = (profileState.value as? UiState.Success)?.data ?: return
        val updated = if (resourceKey in currentProfile.completedResources) {
            currentProfile.completedResources - resourceKey
        } else {
            currentProfile.completedResources + resourceKey
        }
        viewModelScope.launch {
            repository.updateCompletedResources(updated)
                .onFailure {
                    _feedbackMessage.tryEmit("تعذر تحديث التدرج السنوي")
                }
        }
    }

    fun toggleTenureChecklistItem(itemKey: String) {
        val currentProfile = (profileState.value as? UiState.Success)?.data ?: return
        val updated = if (itemKey in currentProfile.tenureChecklist) {
            currentProfile.tenureChecklist - itemKey
        } else {
            currentProfile.tenureChecklist + itemKey
        }
        viewModelScope.launch {
            repository.updateTenureChecklist(updated)
                .onFailure {
                    _feedbackMessage.tryEmit("تعذر تحديث قائمة الترسيم")
                }
        }
    }

    fun saveLessonNote(note: LessonNote, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveLessonNote(note)
                .onSuccess {
                    _feedbackMessage.tryEmit("تم حفظ المذكرة البيداغوجية")
                    onSuccess()
                }
                .onFailure {
                    _feedbackMessage.tryEmit(it.message ?: "تعذر حفظ المذكرة")
                }
        }
    }

    fun importStarterTemplates(templates: List<StarterNoteTemplate>) {
        if (templates.isEmpty()) return
        val existingTitles = (lessonNotesState.value as? UiState.Success)?.data
            ?.map { it.resourceTitle.trim() }
            ?.toSet()
            .orEmpty()
        val teacherName = (profileState.value as? UiState.Success)?.data?.fullName
            ?.trim()
            ?.ifBlank { "الأستاذ" } ?: "الأستاذ"

        val toCreate = templates.filter { it.resourceTitle.trim() !in existingTitles }
        if (toCreate.isEmpty()) {
            _feedbackMessage.tryEmit("جميع هذه المذكرات النموذجية مضافة بالفعل إلى مكتبتك")
            return
        }

        viewModelScope.launch {
            var addedCount = 0
            for (tpl in toCreate) {
                val res = repository.saveLessonNote(tpl.toLessonNote())
                if (res.isSuccess) addedCount += 1
            }
            if (addedCount > 0) {
                _feedbackMessage.tryEmit("تم إضافة $addedCount مذكرات نموذجية باسم ($teacherName) إلى مكتبتك")
            } else {
                _feedbackMessage.tryEmit("تعذر إضافة المذكرات النموذجية")
            }
        }
    }

    fun deleteLessonNote(noteId: String) {
        viewModelScope.launch {
            repository.deleteLessonNote(noteId)
                .onSuccess { _feedbackMessage.tryEmit("تم حذف المذكرة") }
                .onFailure { _feedbackMessage.tryEmit("تعذر حذف المذكرة") }
        }
    }

    fun saveAssessment(assessment: AssessmentDoc, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveAssessment(assessment)
                .onSuccess {
                    _feedbackMessage.tryEmit("تم حفظ الموضوع بنجاح")
                    onSuccess()
                }
                .onFailure {
                    _feedbackMessage.tryEmit(it.message ?: "تعذر حفظ الموضوع")
                }
        }
    }

    fun deleteAssessment(assessmentId: String) {
        viewModelScope.launch {
            repository.deleteAssessment(assessmentId)
                .onSuccess { _feedbackMessage.tryEmit("تم حذف الموضوع") }
                .onFailure { _feedbackMessage.tryEmit("تعذر حذف الموضوع") }
        }
    }

    fun saveCustomExercise(exercise: CustomExercise, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveCustomExercise(exercise)
                .onSuccess {
                    _feedbackMessage.tryEmit("تم حفظ التمرين المخصص (${MathLevel.fromCode(exercise.level).shortLabel}) في بنك تمارينك")
                    onSuccess()
                }
                .onFailure {
                    _feedbackMessage.tryEmit(it.message ?: "تعذر حفظ التمرين المخصص")
                }
        }
    }

    fun deleteCustomExercise(exerciseId: String) {
        viewModelScope.launch {
            repository.deleteCustomExercise(exerciseId)
                .onSuccess { _feedbackMessage.tryEmit("تم حذف التمرين من بنك تمارينك") }
                .onFailure { _feedbackMessage.tryEmit("تعذر حذف التمرين") }
        }
    }

    fun savePedagogicalLog(
        log: PedagogicalLog,
        linkedResourceKey: String? = null,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.savePedagogicalLog(log)
                .onSuccess {
                    val currentProfile = (profileState.value as? UiState.Success)?.data
                    val resolvedKey = linkedResourceKey?.takeIf { it.isNotBlank() } ?: run {
                        if (log.activityType == LogActivityType.LESSON.code) {
                            val titleNorm = log.lessonTitle.trim()
                            AlgerianCurriculumCatalog.allResourcesForLevel(MathLevel.fromCode(log.level))
                                .firstOrNull { res ->
                                    res.title.trim().equals(titleNorm, ignoreCase = true) ||
                                        (titleNorm.length >= 6 && res.title.contains(titleNorm, ignoreCase = true))
                                }?.key
                        } else null
                    }
                    if (!resolvedKey.isNullOrBlank() && currentProfile != null && resolvedKey !in currentProfile.completedResources) {
                        repository.updateCompletedResources(currentProfile.completedResources + resolvedKey)
                        _feedbackMessage.tryEmit("تم تسجيل الحصة في دفتر النصوص وتحديث التدرج السنوي تلقائياً ✓")
                    } else {
                        _feedbackMessage.tryEmit("تم تسجيل الحصة في دفتر النصوص")
                    }
                    onSuccess()
                }
                .onFailure {
                    _feedbackMessage.tryEmit(it.message ?: "تعذر حفظ الحصة")
                }
        }
    }

    fun deletePedagogicalLog(logId: String) {
        viewModelScope.launch {
            repository.deletePedagogicalLog(logId)
                .onSuccess { _feedbackMessage.tryEmit("تم حذف الحصة من الدفتر") }
                .onFailure { _feedbackMessage.tryEmit("تعذر حذف الحصة") }
        }
    }

    fun notifyMessage(msg: String) {
        _feedbackMessage.tryEmit(msg)
    }

    private companion object {
        const val TAG = "OstoraViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}

