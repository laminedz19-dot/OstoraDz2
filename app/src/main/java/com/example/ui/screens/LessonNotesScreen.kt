package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import androidx.compose.ui.focus.onFocusChanged
import com.example.ui.components.MathSymbolToolbar
import com.example.data.AcademicTerm
import com.example.data.AlgerianCurriculumCatalog
import com.example.data.AssessmentDoc
import com.example.data.AssessmentType
import com.example.data.DiagnosticAndLaunchCatalog
import com.example.data.ExerciseItem
import com.example.data.GeometryFigureParser
import com.example.data.LessonNote
import com.example.data.MathLevel
import com.example.data.MisconceptionsAndStatsCatalog
import com.example.data.NoteTemplateStyle
import com.example.data.PdfExportHelper
import com.example.data.RevisionAndTenureCatalog
import com.example.data.SignatureHelper
import com.example.data.StarterNoteTemplate
import com.example.data.TeacherProfile
import com.example.data.WordDocxExportHelper
import com.example.data.toLessonNote
import com.example.ui.AiGenerationState
import com.example.ui.components.GeometryFigureCanvas
import com.example.ui.components.MathText
import com.example.ui.components.GeometrySketcherDialog
import com.example.ui.components.LessonStageTimerBar
import com.example.ui.components.SignaturePreviewCanvas

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LessonNotesScreen(
    notes: List<LessonNote>,
    profile: TeacherProfile?,
    isProActive: Boolean,
    teacherSignatureData: String = "",
    initialSectionTab: Int = 0,
    pendingTemplate: StarterNoteTemplate?,
    onConsumePendingTemplate: () -> Unit,
    pendingAiNote: LessonNote? = null,
    onConsumePendingAiNote: () -> Unit = {},
    onOpenAiGenerator: () -> Unit = {},
    difficultiesAiState: AiGenerationState = AiGenerationState.Idle,
    onResetDifficultiesAiState: () -> Unit = {},
    onSuggestDifficulties: (MathLevel, AcademicTerm, String, String, String, (String) -> Unit) -> Unit = { _, _, _, _, _, _ -> },
    onSaveNote: (LessonNote, () -> Unit) -> Unit,
    onImportTemplates: (List<StarterNoteTemplate>) -> Unit,
    onDeleteNote: (String) -> Unit,
    onCreateRemedialAssessment: (AssessmentDoc) -> Unit = {},
    onConvertToAssessment: (AssessmentDoc) -> Unit = {},
    onRequirePro: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val signatureBitmap = remember(teacherSignatureData) {
        SignatureHelper.renderSignatureBitmap(teacherSignatureData)
    }
    var singlePageA4 by remember { mutableStateOf(false) }
    var notesSectionTab by remember(initialSectionTab) { mutableIntStateOf(initialSectionTab) } // 0 = Notes, 1 = Launch, 2 = Revisions, 3 = Misconceptions
    var expandedMisconceptionId by remember { mutableStateOf<String?>(null) }
    var selectedLevelFilter by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var editingNote by remember { mutableStateOf<LessonNote?>(null) }
    var previewingNote by remember { mutableStateOf<LessonNote?>(null) }

    val teacherName = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"
    val schoolName = profile?.schoolName?.ifBlank { "متوسطة نموذجية" } ?: "متوسطة نموذجية"

    val buildDuplicatedNote: (LessonNote) -> LessonNote = { src ->
        val nextNum = suggestNextNoteNumber(notes, src.level, src.domain)
        src.copy(
            id = "",
            userId = "",
            noteNumber = nextNum,
            resourceTitle = if (src.resourceTitle.isBlank()) "" else "${src.resourceTitle} (نسخة)",
            createdAt = null,
            updatedAt = null
        )
    }

    if (pendingTemplate != null && editingNote == null) {
        val raw = pendingTemplate.toLessonNote()
        editingNote = if (raw.noteNumber.isBlank()) {
            raw.copy(noteNumber = suggestNextNoteNumber(notes, raw.level, raw.domain))
        } else raw
        onConsumePendingTemplate()
    }

    if (pendingAiNote != null && editingNote == null) {
        editingNote = if (pendingAiNote.noteNumber.isBlank()) {
            pendingAiNote.copy(noteNumber = suggestNextNoteNumber(notes, pendingAiNote.level, pendingAiNote.domain))
        } else pendingAiNote
        onConsumePendingAiNote()
    }

    if (editingNote != null) {
        LessonNoteEditorScreen(
            initialNote = editingNote!!,
            allNotes = notes,
            profile = profile,
            difficultiesAiState = difficultiesAiState,
            onSuggestDifficulties = onSuggestDifficulties,
            onBack = {
                onResetDifficultiesAiState()
                editingNote = null
            },
            onSave = { updated ->
                onResetDifficultiesAiState()
                onSaveNote(updated) { editingNote = null }
            }
        )
        return
    }

    if (previewingNote != null) {
        LessonNotePreviewScreen(
            note = previewingNote!!,
            profile = profile,
            teacherSignatureData = teacherSignatureData,
            singlePageA4 = singlePageA4,
            onToggleSinglePageA4 = { singlePageA4 = it },
            onBack = { previewingNote = null },
            onEdit = {
                val target = previewingNote
                previewingNote = null
                editingNote = target
            },
            onDuplicate = {
                val dup = buildDuplicatedNote(previewingNote!!)
                previewingNote = null
                editingNote = dup
            },
            onConvertToHomework = {
                val doc = convertLessonNoteToAssessment(previewingNote!!)
                previewingNote = null
                onConvertToAssessment(doc)
            },
            onSaveCopy = if (previewingNote!!.id.isBlank()) {
                {
                    onSaveNote(previewingNote!!) { previewingNote = null }
                }
            } else null,
            onExportPdf = {
                if (isProActive) {
                    PdfExportHelper.exportAndShareLessonNote(
                        context = context,
                        note = previewingNote!!,
                        profile = profile,
                        singlePageA4 = singlePageA4,
                        signatureBitmap = signatureBitmap,
                        printDirectly = false
                    ).onFailure { onMessage("تعذر تصدير ملف PDF: ${it.localizedMessage}") }
                } else {
                    onMessage("تصدير PDF الاحترافي متاح لمشتركي OstoraDz Pro")
                    onRequirePro()
                }
            },
            onPrintPdf = {
                if (isProActive) {
                    PdfExportHelper.exportAndShareLessonNote(
                        context = context,
                        note = previewingNote!!,
                        profile = profile,
                        singlePageA4 = singlePageA4,
                        signatureBitmap = signatureBitmap,
                        printDirectly = true
                    ).onFailure { onMessage("تعذر الطباعة المباشرة: ${it.localizedMessage}") }
                } else {
                    onMessage("الطباعة المباشرة متاحة لمشتركي OstoraDz Pro")
                    onRequirePro()
                }
            },
            onExportWord = {
                if (isProActive) {
                    WordDocxExportHelper.exportAndShareLessonNoteDocx(
                        context = context,
                        note = previewingNote!!,
                        profile = profile,
                        signatureBitmap = signatureBitmap
                    ).onFailure { onMessage("تعذر تصدير ملف Word: ${it.localizedMessage}") }
                } else {
                    onMessage("تصدير Word (.docx) الاحترافي متاح لمشتركي OstoraDz Pro")
                    onRequirePro()
                }
            }
        )
        return
    }

    val filteredTemplates = remember(selectedLevelFilter, searchQuery) {
        AlgerianCurriculumCatalog.starterNoteTemplates.filter { tpl ->
            val matchesLevel = selectedLevelFilter == null || tpl.level.code == selectedLevelFilter
            val matchesSearch = searchQuery.isBlank() ||
                tpl.resourceTitle.contains(searchQuery, ignoreCase = true) ||
                tpl.sequenceTitle.contains(searchQuery, ignoreCase = true) ||
                tpl.domain.contains(searchQuery, ignoreCase = true)
            matchesLevel && matchesSearch
        }
    }

    val filteredLaunchSituations = remember(selectedLevelFilter, searchQuery) {
        DiagnosticAndLaunchCatalog.launchSituations.filter { sit ->
            val matchesLevel = selectedLevelFilter == null || sit.level.code == selectedLevelFilter
            val matchesSearch = searchQuery.isBlank() ||
                sit.title.contains(searchQuery, ignoreCase = true) ||
                sit.sequenceTitle.contains(searchQuery, ignoreCase = true) ||
                sit.problemStatement.contains(searchQuery, ignoreCase = true)
            matchesLevel && matchesSearch
        }
    }

    val filteredRevisionSheets = remember(selectedLevelFilter, searchQuery) {
        RevisionAndTenureCatalog.revisionSheets.filter { sheet ->
            val matchesLevel = selectedLevelFilter == null || sheet.level.code == selectedLevelFilter
            val matchesSearch = searchQuery.isBlank() ||
                sheet.title.contains(searchQuery, ignoreCase = true) ||
                sheet.domain.contains(searchQuery, ignoreCase = true) ||
                sheet.keyRules.any { it.contains(searchQuery, ignoreCase = true) }
            matchesLevel && matchesSearch
        }
    }

    val filteredMisconceptions = remember(selectedLevelFilter, searchQuery) {
        MisconceptionsAndStatsCatalog.misconceptions.filter { item ->
            val matchesLevel = selectedLevelFilter == null || item.level.code == selectedLevelFilter
            val matchesSearch = searchQuery.isBlank() ||
                item.errorTitle.contains(searchQuery, ignoreCase = true) ||
                item.sequenceTitle.contains(searchQuery, ignoreCase = true) ||
                item.pedagogicalDiagnosis.contains(searchQuery, ignoreCase = true) ||
                item.remediationActivity.contains(searchQuery, ignoreCase = true)
            matchesLevel && matchesSearch
        }
    }

    val filteredNotes = remember(notes, selectedLevelFilter, searchQuery) {
        notes.filter { note ->
            val matchesLevel = selectedLevelFilter == null || note.level == selectedLevelFilter
            val matchesSearch = searchQuery.isBlank() ||
                note.resourceTitle.contains(searchQuery, ignoreCase = true) ||
                note.sequenceTitle.contains(searchQuery, ignoreCase = true) ||
                note.domain.contains(searchQuery, ignoreCase = true)
            matchesLevel && matchesSearch
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("lesson_notes_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "صانع المذكرات البيداغوجية",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "مذكرات الجيل الثاني الرسمية مع إدماج تلقائي لاسم الأستاذ والمؤسسة في كل مذكرة وملف PDF",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("notes_teacher_identity_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "الأستاذ(ة) المسجّل: $teacherName  •  $schoolName",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Button(
                        onClick = onOpenAiGenerator,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("notes_open_ai_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("توليد مذكرة جيل ثانٍ بالذكاء الاصطناعي", fontWeight = FontWeight.Bold)
                    }

                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("notes_section_switcher")
                    ) {
                        SegmentedButton(
                            selected = notesSectionTab == 0,
                            onClick = { notesSectionTab = 0 },
                            shape = SegmentedButtonDefaults.itemShape(0, 4)
                        ) {
                            Text("المذكرات", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
                        }
                        SegmentedButton(
                            selected = notesSectionTab == 1,
                            onClick = { notesSectionTab = 1 },
                            shape = SegmentedButtonDefaults.itemShape(1, 4)
                        ) {
                            Text("الوضعيات", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
                        }
                        SegmentedButton(
                            selected = notesSectionTab == 2,
                            onClick = { notesSectionTab = 2 },
                            shape = SegmentedButtonDefaults.itemShape(2, 4)
                        ) {
                            Text("ملخصات", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
                        }
                        SegmentedButton(
                            selected = notesSectionTab == 3,
                            onClick = { notesSectionTab = 3 },
                            shape = SegmentedButtonDefaults.itemShape(3, 4),
                            modifier = Modifier.testTag("notes_tab_misconceptions")
                        ) {
                            Text("أخطاء شائعة", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            when (notesSectionTab) {
                                1 -> "ابحث في الوضعيات الانطلاقية..."
                                2 -> "ابحث في ملخصات المراجعة والقوانين..."
                                3 -> "ابحث في بنك الأخطاء الشائعة ومعالجتها..."
                                else -> "ابحث بالمورد المعرفي أو المقطع..."
                            }
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("notes_search_input")
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedLevelFilter == null,
                            onClick = { selectedLevelFilter = null },
                            label = { Text("جميع المستويات") }
                        )
                    }
                    items(MathLevel.entries) { level ->
                        FilterChip(
                            selected = selectedLevelFilter == level.code,
                            onClick = {
                                selectedLevelFilter = if (selectedLevelFilter == level.code) null else level.code
                            },
                            label = { Text(level.shortLabel) }
                        )
                    }
                }
            }

            if (notesSectionTab == 1) {
                items(filteredLaunchSituations, key = { it.id }) { sit ->
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("launch_card_${sit.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Flag,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "${sit.level.shortLabel} • ${sit.term.arabicLabel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                                Text(
                                    text = sit.domain,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = sit.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = sit.sequenceTitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = sit.problemStatement,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "التعليمات:\n${sit.tasks}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { previewingNote = sit.toLessonNote() },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("معاينة", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (isProActive) {
                                            WordDocxExportHelper.exportAndShareLaunchSituationDocx(context, sit, profile)
                                                .onFailure { onMessage("تعذر تصدير ملف Word: ${it.localizedMessage}") }
                                        } else {
                                            onMessage("تصدير Word (.docx) متاح لمشتركي OstoraDz Pro")
                                            onRequirePro()
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("launch_word_${sit.id}")
                                ) {
                                    Icon(Icons.Rounded.Article, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Word", style = MaterialTheme.typography.labelSmall)
                                }
                                FilledTonalButton(
                                    onClick = { editingNote = sit.toLessonNote() },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1.2f)
                                ) {
                                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("تحويل لمذكرة", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            } else if (notesSectionTab == 2) {
                items(filteredRevisionSheets, key = { it.id }) { sheet ->
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("revision_card_${sheet.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "ملخص مراجعة • ${sheet.level.arabicLabel}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Text(
                                    text = sheet.domain,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = sheet.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "أهم القوانين والخواص:",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    sheet.keyRules.forEach { rule ->
                                        Text(text = "• $rule", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "أخطاء شائعة يجب تجنبها:",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                    sheet.commonMistakes.forEach { err ->
                                        Text(
                                            text = "⚠ $err",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { previewingNote = sheet.toLessonNote() },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("معاينة و PDF", style = MaterialTheme.typography.labelSmall)
                                }
                                FilledTonalButton(
                                    onClick = {
                                        if (isProActive) {
                                            WordDocxExportHelper.exportAndShareRevisionSheetDocx(context, sheet, profile)
                                                .onFailure { onMessage("تعذر تصدير ملخص Word: ${it.localizedMessage}") }
                                        } else {
                                            onMessage("تصدير Word (.docx) متاح لمشتركي OstoraDz Pro")
                                            onRequirePro()
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("revision_word_${sheet.id}")
                                ) {
                                    Icon(Icons.Rounded.Article, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("تصدير Word", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            } else if (notesSectionTab == 3) {
                misconceptionsBankItems(
                    context = context,
                    filtered = filteredMisconceptions,
                    expandedId = expandedMisconceptionId,
                    onToggleExpand = { id ->
                        expandedMisconceptionId = if (expandedMisconceptionId == id) null else id
                    },
                    onCreateRemedialAssessment = onCreateRemedialAssessment,
                    onMessage = onMessage
                )
            } else {
            // Curated Best 2nd-Generation Algerian Pedagogical Notes Library
            if (filteredTemplates.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "أفضل المذكرات النموذجية (${filteredTemplates.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        FilledTonalButton(
                            onClick = { onImportTemplates(filteredTemplates) },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("import_best_notes_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LibraryAdd,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "حفظ الكل باسمي",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(filteredTemplates, key = { it.id }) { tpl ->
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                ),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                modifier = Modifier
                                    .width(268.dp)
                                    .clickable { previewingNote = tpl.toLessonNote() }
                                    .testTag("template_card_${tpl.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                text = tpl.badge,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        Text(
                                            text = "${tpl.durationMinutes} د",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = tpl.resourceTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = tpl.sequenceTitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "إعداد الأستاذ(ة): $teacherName",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(onClick = { previewingNote = tpl.toLessonNote() }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Visibility,
                                                contentDescription = stringResource(R.string.action_preview),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        IconButton(onClick = { editingNote = tpl.toLessonNote() }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = stringResource(R.string.action_edit)
                                            )
                                        }
                                        FilledTonalButton(
                                            onClick = { onSaveNote(tpl.toLessonNote()) {} },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.BookmarkAdd,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text("إضافة باسمي", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = onOpenAiGenerator,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("notes_open_ai_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("توليد مذكرة جيل ثانٍ بالذكاء الاصطناعي", fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (filteredNotes.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Description,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "لا توجد مذكرات محفوظة بعد",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "اختر أحد القوالب الجاهزة أعلاه أو أنشئ مذكرة جديدة من الصفر.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(filteredNotes, key = { it.id }) { note ->
                    LessonNoteCard(
                        note = note,
                        teacherName = teacherName,
                        onPreview = { previewingNote = note },
                        onEdit = { editingNote = note },
                        onDuplicate = { editingNote = buildDuplicatedNote(note) },
                        onExportPdf = {
                            if (isProActive) {
                                PdfExportHelper.exportAndShareLessonNote(
                                    context = context,
                                    note = note,
                                    profile = profile,
                                    singlePageA4 = singlePageA4,
                                    signatureBitmap = signatureBitmap
                                ).onFailure { onMessage("تعذر تصدير PDF: ${it.localizedMessage}") }
                            } else {
                                onMessage("تصدير PDF الاحترافي متاح لمشتركي OstoraDz Pro")
                                onRequirePro()
                            }
                        },
                        onDelete = { onDeleteNote(note.id) }
                    )
                }
            }
            }
        }

        FloatingActionButton(
            onClick = {
                val lvl = selectedLevelFilter ?: MathLevel.AM4.code
                val nextNum = suggestNextNoteNumber(notes, lvl, "أنشطة عددية")
                val defaultEvals = LessonNote.defaultStageEvaluations("الدرس الجديد", "أنشطة عددية")
                editingNote = LessonNote(
                    level = lvl,
                    noteNumber = nextNum,
                    warmUpEval = defaultEvals.warmUp,
                    discoveryEval = defaultEvals.discovery,
                    summaryEval = defaultEvals.summary,
                    applicationEval = defaultEvals.application
                )
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_lesson_note_fab")
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.cd_add_note)
            )
        }
    }
}

@Composable
private fun LessonNoteCard(
    note: LessonNote,
    teacherName: String,
    onPreview: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onExportPdf: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPreview)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = MathLevel.fromCode(note.level).shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = AcademicTerm.fromCode(note.term).arabicLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (note.noteNumber.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Text(
                                text = "رقم ${note.noteNumber}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "${note.durationMinutes} دقيقة",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = note.resourceTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${note.sequenceTitle} • ${note.domain}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "إعداد الأستاذ(ة): $teacherName",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = onPreview) {
                        Icon(Icons.Rounded.Visibility, contentDescription = stringResource(R.string.action_preview))
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.action_edit))
                    }
                    IconButton(onClick = onDuplicate) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "تكرار المذكرة")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
                OutlinedButton(
                    onClick = onExportPdf,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PictureAsPdf,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_export_pdf))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun LessonNoteEditorScreen(
    initialNote: LessonNote,
    allNotes: List<LessonNote> = emptyList(),
    profile: TeacherProfile?,
    difficultiesAiState: AiGenerationState = AiGenerationState.Idle,
    onSuggestDifficulties: (MathLevel, AcademicTerm, String, String, String, (String) -> Unit) -> Unit = { _, _, _, _, _, _ -> },
    onBack: () -> Unit,
    onSave: (LessonNote) -> Unit
) {
    BackHandler(onBack = onBack)

    var level by remember { mutableStateOf(initialNote.level) }
    var term by remember { mutableStateOf(initialNote.term) }
    var domain by remember { mutableStateOf(initialNote.domain) }
    var templateStyle by remember { mutableStateOf(initialNote.templateStyle) }
    var sequenceTitle by remember { mutableStateOf(initialNote.sequenceTitle) }
    var resourceTitle by remember { mutableStateOf(initialNote.resourceTitle) }
    var noteNumber by remember { mutableStateOf(initialNote.noteNumber) }
    var durationText by remember { mutableStateOf(initialNote.durationMinutes.toString()) }
    var targetCompetency by remember { mutableStateOf(initialNote.targetCompetency) }
    var warmUpStage by remember { mutableStateOf(initialNote.warmUpStage) }
    var warmUpEval by remember { mutableStateOf(initialNote.resolvedWarmUpEval()) }
    var discoveryStage by remember { mutableStateOf(initialNote.discoveryStage) }
    var discoveryEval by remember { mutableStateOf(initialNote.resolvedDiscoveryEval()) }
    var summaryStage by remember { mutableStateOf(initialNote.summaryStage) }
    var summaryEval by remember { mutableStateOf(initialNote.resolvedSummaryEval()) }
    var applicationStage by remember { mutableStateOf(initialNote.applicationStage) }
    var applicationEval by remember { mutableStateOf(initialNote.resolvedApplicationEval()) }
    var expectedDifficulties by remember { mutableStateOf(initialNote.expectedDifficulties) }
    var teachingTools by remember { mutableStateOf(initialNote.resolvedTeachingTools()) }
    var pedagogicalNotes by remember { mutableStateOf(initialNote.resolvedPedagogicalNotesWithoutTools()) }
    var activeFieldKey by remember { mutableStateOf("discovery") }

    val activeFieldLabel = when (activeFieldKey) {
        "competency" -> "الكفاءة المستهدفة"
        "difficulties" -> "الصعوبات المتوقعة"
        "tools" -> "الوسائل"
        "warmup" -> "التهيئة والانطلاق"
        "warmup_eval" -> "تقويم التهيئة"
        "discovery" -> "الوضعية التعلمية"
        "discovery_eval" -> "تقويم الوضعية التعلمية"
        "summary" -> "الحوصلة / المعرفة"
        "summary_eval" -> "تقويم الحوصلة"
        "application" -> "استثمار وتطبيق"
        "application_eval" -> "تقويم الاستثمار"
        else -> "التوجيهات البيداغوجية"
    }

    fun insertSymbolIntoActiveField(symbol: String) {
        when (activeFieldKey) {
            "competency" -> targetCompetency += symbol
            "difficulties" -> expectedDifficulties += symbol
            "tools" -> teachingTools += symbol
            "warmup" -> warmUpStage += symbol
            "warmup_eval" -> warmUpEval += symbol
            "discovery" -> discoveryStage += symbol
            "discovery_eval" -> discoveryEval += symbol
            "summary" -> summaryStage += symbol
            "summary_eval" -> summaryEval += symbol
            "application" -> applicationStage += symbol
            "application_eval" -> applicationEval += symbol
            else -> pedagogicalNotes += symbol
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(if (initialNote.id.isBlank()) "إنشاء مذكرة بيداغوجية" else "تعديل المذكرة")
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                actions = {
                    Button(
                        onClick = {
                            onSave(
                                initialNote.copy(
                                    level = level,
                                    term = term,
                                    domain = domain,
                                    templateStyle = templateStyle,
                                    sequenceTitle = sequenceTitle,
                                    resourceTitle = resourceTitle,
                                    noteNumber = noteNumber,
                                    durationMinutes = (durationText.toLongOrNull() ?: 60L).coerceIn(15L, 240L),
                                    targetCompetency = targetCompetency,
                                    warmUpStage = warmUpStage,
                                    warmUpEval = warmUpEval,
                                    discoveryStage = discoveryStage,
                                    discoveryEval = discoveryEval,
                                    summaryStage = summaryStage,
                                    summaryEval = summaryEval,
                                    applicationStage = applicationStage,
                                    applicationEval = applicationEval,
                                    expectedDifficulties = expectedDifficulties,
                                    teachingTools = teachingTools,
                                    pedagogicalNotes = pedagogicalNotes
                                )
                            )
                        },
                        enabled = sequenceTitle.isNotBlank() && resourceTitle.isNotBlank(),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("save_lesson_note_button")
                    ) {
                        Text(stringResource(R.string.action_save))
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "الترويسة الرسمية المدمجة في المذكرة:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "الأستاذ(ة): ${profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"}  •  ${profile?.schoolName?.ifBlank { "متوسطة نموذجية" } ?: "متوسطة نموذجية"} (${profile?.wilaya?.ifBlank { "الجزائر" } ?: "الجزائر"})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            var showGeometryDialog by remember { mutableStateOf(false) }

            MathSymbolToolbar(
                activeFieldLabel = activeFieldLabel,
                onInsertSymbol = ::insertSymbolIntoActiveField
            )

            FilledTonalButton(
                onClick = { showGeometryDialog = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("open_note_geometry_sketcher_btn")
            ) {
                Text("إدراج شكل هندسي في ($activeFieldLabel)")
            }

            if (showGeometryDialog) {
                GeometrySketcherDialog(
                    onDismiss = { showGeometryDialog = false },
                    onInsertFigureToken = { token ->
                        insertSymbolIntoActiveField("\n$token\n")
                        showGeometryDialog = false
                    }
                )
            }

            Text("المستوى والفصل", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MathLevel.entries.forEach { lvl ->
                    FilterChip(
                        selected = level == lvl.code,
                        onClick = { level = lvl.code },
                        label = { Text(lvl.shortLabel) }
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AcademicTerm.entries.forEach { t ->
                    FilterChip(
                        selected = term == t.code,
                        onClick = { term = t.code },
                        label = { Text(t.arabicLabel) }
                    )
                }
            }

            Text("الميدان ونموذج التصميم", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AlgerianCurriculumCatalog.domains.forEach { dom ->
                    FilterChip(
                        selected = domain == dom,
                        onClick = { domain = dom },
                        label = { Text(dom) }
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NoteTemplateStyle.entries.forEach { st ->
                    FilterChip(
                        selected = templateStyle == st.code,
                        onClick = { templateStyle = st.code },
                        label = { Text(st.arabicLabel) }
                    )
                }
            }

            OutlinedTextField(
                value = sequenceTitle,
                onValueChange = { sequenceTitle = it },
                label = { Text("المقطع التعليمي *") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("note_sequence_input")
            )
            OutlinedTextField(
                value = resourceTitle,
                onValueChange = { resourceTitle = it },
                label = { Text("المورد المعرفي *") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("note_resource_input")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = noteNumber,
                    onValueChange = { noteNumber = it.take(24) },
                    label = { Text("رقم المذكرة") },
                    placeholder = { Text("مثال: 05") },
                    trailingIcon = {
                        IconButton(onClick = { noteNumber = suggestNextNoteNumber(allNotes, level, domain) }) {
                            Icon(Icons.Rounded.AutoFixHigh, contentDescription = "ترقيم تلقائي")
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.weight(1.25f)
                )
                OutlinedTextField(
                    value = durationText,
                    onValueChange = { durationText = it.filter(Char::isDigit).take(3) },
                    label = { Text("المدة (د)") },
                    singleLine = true,
                    modifier = Modifier.weight(0.75f)
                )
            }
            OutlinedTextField(
                value = targetCompetency,
                onValueChange = { targetCompetency = it },
                label = { Text("الكفاءة المستهدفة") },
                minLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) activeFieldKey = "competency" }
            )

            // Expected Difficulties directly under الكفاءة المستهدفة
            val isSearchingDifficulties = difficultiesAiState is AiGenerationState.Loading
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "الصعوبات المتوقعة (المنهاج • دليل الأستاذ • الوثيقة المرافقة)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "يبحث الذكاء الاصطناعي في المنهاج الرسمي ودليل الأستاذ والوثيقة المرافقة لاستخراج العوائق الديداكتيكية والأخطاء الشائعة لهذا الدرس وسبل معالجتها.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilledTonalButton(
                        onClick = {
                            onSuggestDifficulties(
                                MathLevel.fromCode(level),
                                AcademicTerm.fromCode(term),
                                domain,
                                sequenceTitle,
                                resourceTitle
                            ) { generatedText ->
                                expectedDifficulties = generatedText
                            }
                        },
                        enabled = !isSearchingDifficulties && (resourceTitle.isNotBlank() || sequenceTitle.isNotBlank()),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_suggest_difficulties_button")
                    ) {
                        if (isSearchingDifficulties) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            val streamed = (difficultiesAiState as? AiGenerationState.Loading)?.streamedChars ?: 0
                            Text(
                                if (streamed > 0) "جاري البحث في المراجع الوزارية ($streamed حرف)..."
                                else "جاري البحث في المنهاج والدليل والوثيقة المرافقة..."
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("استخراج الصعوبات المتوقعة بالذكاء الاصطناعي")
                        }
                    }
                    if (difficultiesAiState is AiGenerationState.Error) {
                        Text(
                            text = difficultiesAiState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (resourceTitle.isBlank() && sequenceTitle.isBlank()) {
                        Text(
                            text = "أدخل عنوان المقطع أو المورد المعرفي أعلاه لتفعيل البحث الذكي.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        OutlinedTextField(
                            value = expectedDifficulties,
                            onValueChange = { expectedDifficulties = it },
                            label = { Text("الصعوبات المتوقعة وسبل معالجتها") },
                            placeholder = { Text("تُملأ تلقائياً من المنهاج والدليل أو يدوياً...") },
                            minLines = 3,
                            modifier = Modifier
                                .weight(1.25f)
                                .onFocusChanged { if (it.isFocused) activeFieldKey = "difficulties" }
                                .testTag("note_expected_difficulties_input")
                        )
                        OutlinedTextField(
                            value = teachingTools,
                            onValueChange = { teachingTools = it },
                            label = { Text("الوسائل") },
                            placeholder = { Text("السبورة، الكتاب المدرسي، الأدوات الهندسية...") },
                            minLines = 3,
                            modifier = Modifier
                                .weight(0.95f)
                                .onFocusChanged { if (it.isFocused) activeFieldKey = "tools" }
                                .testTag("note_teaching_tools_input")
                        )
                    }
                }
            }

            FilledTonalButton(
                onClick = {
                    val evalBundle = LessonNote.defaultStageEvaluations(
                        topic = resourceTitle.ifBlank { sequenceTitle },
                        domain = domain
                    )
                    if (warmUpEval.isBlank()) warmUpEval = evalBundle.warmUp
                    if (discoveryEval.isBlank()) discoveryEval = evalBundle.discovery
                    if (summaryEval.isBlank()) summaryEval = evalBundle.summary
                    if (applicationEval.isBlank()) applicationEval = evalBundle.application
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("fill_stage_evals_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Quiz,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("تعبئة أسئلة التقويم للمراحل الأربع تلقائياً")
            }

            OutlinedTextField(
                value = warmUpStage,
                onValueChange = { warmUpStage = it },
                label = { Text("1) التهيئة ووضعية الانطلاق — سير الدرس") },
                minLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) activeFieldKey = "warmup" }
            )
            OutlinedTextField(
                value = warmUpEval,
                onValueChange = { warmUpEval = it },
                label = { Text("تقويم المرحلة 1 (أسئلة تقويمية)") },
                placeholder = { Text("مثال: ما هو قاسم مشترك للعددين 12 و 18؟") },
                minLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) activeFieldKey = "warmup_eval" }
            )

            OutlinedTextField(
                value = discoveryStage,
                onValueChange = { discoveryStage = it },
                label = { Text("2) الوضعية التعلمية والبناء — سير الدرس") },
                minLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) activeFieldKey = "discovery" }
            )
            OutlinedTextField(
                value = discoveryEval,
                onValueChange = { discoveryEval = it },
                label = { Text("تقويم المرحلة 2 (أسئلة تقويمية)") },
                placeholder = { Text("أسئلة تقويمية تكوينية لمرافقة بناء المفهوم...") },
                minLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) activeFieldKey = "discovery_eval" }
            )

            OutlinedTextField(
                value = summaryStage,
                onValueChange = { summaryStage = it },
                label = { Text("3) الحوصلة / المعرفة — سير الدرس") },
                minLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) activeFieldKey = "summary" }
            )
            OutlinedTextField(
                value = summaryEval,
                onValueChange = { summaryEval = it },
                label = { Text("تقويم المرحلة 3 (أسئلة تقويمية)") },
                placeholder = { Text("أسئلة سريعة للتأكد من استيعاب القاعدة والخاصية...") },
                minLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) activeFieldKey = "summary_eval" }
            )

            OutlinedTextField(
                value = applicationStage,
                onValueChange = { applicationStage = it },
                label = { Text("4) استثمار وتطبيق — سير الدرس") },
                minLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) activeFieldKey = "application" }
            )
            OutlinedTextField(
                value = applicationEval,
                onValueChange = { applicationEval = it },
                label = { Text("تقويم المرحلة 4 (أسئلة تقويمية)") },
                placeholder = { Text("أسئلة التقويم الختامي ومعايير التحقق من الكفاءة...") },
                minLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) activeFieldKey = "application_eval" }
            )

            OutlinedTextField(
                value = pedagogicalNotes,
                onValueChange = { pedagogicalNotes = it },
                label = { Text("المكتسبات القبلية والتوجيهات البيداغوجية") },
                minLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) activeFieldKey = "notes" }
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun LessonNotePreviewScreen(
    note: LessonNote,
    profile: TeacherProfile?,
    teacherSignatureData: String = "",
    singlePageA4: Boolean = false,
    onToggleSinglePageA4: (Boolean) -> Unit = {},
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit = {},
    onConvertToHomework: () -> Unit = {},
    onSaveCopy: (() -> Unit)? = null,
    onExportPdf: () -> Unit,
    onPrintPdf: () -> Unit = {},
    onExportWord: () -> Unit
) {
    BackHandler(onBack = onBack)
    val teacherName = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("معاينة المذكرة", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                actions = {
                    if (onSaveCopy != null) {
                        IconButton(
                            onClick = onSaveCopy,
                            modifier = Modifier.testTag("save_preview_template_button")
                        ) {
                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = stringResource(R.string.action_save))
                        }
                    }
                    IconButton(
                        onClick = onPrintPdf,
                        modifier = Modifier.testTag("print_note_button")
                    ) {
                        Icon(Icons.Rounded.Print, contentDescription = "طباعة المذكرة")
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.action_edit))
                    }
                    OutlinedButton(
                        onClick = onExportWord,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .testTag("export_note_docx_button")
                    ) {
                        Icon(Icons.Rounded.Article, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Word", style = MaterialTheme.typography.labelMedium)
                    }
                    Button(
                        onClick = onExportPdf,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("export_note_pdf_button")
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF", style = MaterialTheme.typography.labelMedium)
                    }
                }
            )
        }
    ) { innerPadding ->
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            val durations = remember(note.durationMinutes) { note.ministerialStageDurationsMinutes() }
            val wilaya = profile?.wilaya?.ifBlank { "الجزائر" } ?: "الجزائر"
            val school = profile?.schoolName?.ifBlank { "متوسطة نموذجية" } ?: "متوسطة نموذجية"
            val year = profile?.academicYear?.ifBlank { "2026 / 2027" } ?: "2026 / 2027"

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LessonStageTimerBar(stageDurationsMinutes = durations)

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = singlePageA4,
                        onClick = { onToggleSinglePageA4(!singlePageA4) },
                        label = {
                            Text(
                                text = "وضع صفحة واحدة A4 (للتفتيش)",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        modifier = Modifier.testTag("single_page_a4_chip")
                    )
                    FilledTonalButton(
                        onClick = onDuplicate,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("duplicate_note_button")
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("تكرار", style = MaterialTheme.typography.labelSmall)
                    }
                    FilledTonalButton(
                        onClick = onConvertToHomework,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("convert_note_homework_button")
                    ) {
                        Icon(Icons.Rounded.Quiz, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("تحويل لواجب/تمارين", style = MaterialTheme.typography.labelSmall)
                    }
                }

                // Official Algerian Lesson Note Card (الجيل الثاني)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "الجمهورية الجزائرية الديمقراطية الشعبية\nوزارة التربية الوطنية",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "المذكرة رقم ${note.noteNumber.ifBlank { "......" }} في مادة الرياضيات",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }

                        // Identity Grid
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                MinisterialMetaRow(
                                    rightLabel = "مديرية التربية: $wilaya",
                                    leftLabel = "المؤسسة: $school"
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                MinisterialMetaRow(
                                    rightLabel = "الأستاذ(ة): $teacherName",
                                    leftLabel = "السنة الدراسية: $year"
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                MinisterialMetaRow(
                                    rightLabel = "الميدان: ${note.domain}",
                                    leftLabel = "${MathLevel.fromCode(note.level).arabicLabel} • ${AcademicTerm.fromCode(note.term).arabicLabel}"
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                MinisterialMetaRow(
                                    rightLabel = "المقطع: ${note.sequenceTitle}",
                                    leftLabel = "المدة: ${note.durationMinutes} د • ${NoteTemplateStyle.fromCode(note.templateStyle).arabicLabel}"
                                )
                            }
                        }

                        // Resource Title & Target Competency
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "المورد المعرفي: ${note.resourceTitle}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (note.targetCompetency.isNotBlank()) {
                                    Text(
                                        text = "الكفاءة المستهدفة: ${note.targetCompetency}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        // Expected Difficulties (Right) & Teaching Tools (Left - يسار الصعوبات المتوقعة) directly under الكفاءة المستهدفة
                        val resolvedTools = note.resolvedTeachingTools()
                        if (note.expectedDifficulties.isNotBlank() || resolvedTools.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(IntrinsicSize.Min)
                                        ) {
                                            Text(
                                                text = "الصعوبات المتوقعة (المنهاج والدليل والوثيقة المرافقة)",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier
                                                    .weight(0.60f)
                                                    .padding(horizontal = 6.dp, vertical = 6.dp)
                                            )
                                            VerticalDivider(
                                                modifier = Modifier.fillMaxHeight(),
                                                color = MaterialTheme.colorScheme.outlineVariant
                                            )
                                            Text(
                                                text = "الوسائل",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier
                                                    .weight(0.40f)
                                                    .padding(horizontal = 6.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(IntrinsicSize.Min)
                                    ) {
                                        Text(
                                            text = note.expectedDifficulties.ifBlank { "—" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (note.expectedDifficulties.isNotBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .weight(0.60f)
                                                .fillMaxHeight()
                                                .padding(8.dp)
                                        )
                                        VerticalDivider(
                                            modifier = Modifier.fillMaxHeight(),
                                            color = MaterialTheme.colorScheme.outlineVariant
                                        )
                                        Text(
                                            text = resolvedTools.ifBlank { "—" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (resolvedTools.isNotBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .weight(0.40f)
                                                .fillMaxHeight()
                                                .padding(8.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // 3-Column RTL Pedagogical Grid: Right = المراحل والمدة, Middle = سير الدرس, Left = التقويم
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(IntrinsicSize.Min)
                                    ) {
                                        Text(
                                            text = "المراحل والمدة",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier
                                                .weight(0.24f)
                                                .padding(horizontal = 4.dp, vertical = 7.dp)
                                        )
                                        VerticalDivider(
                                            modifier = Modifier.fillMaxHeight(),
                                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.35f)
                                        )
                                        Text(
                                            text = "سير الدرس",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier
                                                .weight(0.46f)
                                                .padding(horizontal = 4.dp, vertical = 7.dp)
                                        )
                                        VerticalDivider(
                                            modifier = Modifier.fillMaxHeight(),
                                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.35f)
                                        )
                                        Text(
                                            text = "التقويم",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier
                                                .weight(0.30f)
                                                .padding(horizontal = 4.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                                MinisterialStageRow("1) التهيئة ووضعية الانطلاق", "${durations[0]} د", note.warmUpStage, note.resolvedWarmUpEval())
                                MinisterialStageRow("2) الوضعية التعلمية والبناء", "${durations[1]} د", note.discoveryStage, note.resolvedDiscoveryEval())
                                MinisterialStageRow("3) الحوصلة وإرساء المورد", "${durations[2]} د", note.summaryStage, note.resolvedSummaryEval())
                                MinisterialStageRow("4) الاستثمار والتقويم", "${durations[3]} د", note.applicationStage, note.resolvedApplicationEval())
                            }
                        }

                        PreviewSection("المكتسبات القبلية والتوجيهات البيداغوجية", note.resolvedPedagogicalNotesWithoutTools())

                        HorizontalDivider()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "الأستاذ(ة): $teacherName",
                                "تأشيرة المدير(ة)",
                                "ملاحظة المفتش(ة)"
                            ).forEachIndexed { idx, visa ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = visa,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            textAlign = TextAlign.Center
                                        )
                                        if (idx == 0 && teacherSignatureData.isNotBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = Color(0xFFFAFDFB),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(34.dp)
                                            ) {
                                                SignaturePreviewCanvas(
                                                    serializedSignature = teacherSignatureData,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MinisterialMetaRow(rightLabel: String, leftLabel: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = rightLabel,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = leftLabel,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun MinisterialStageRow(
    stageTitle: String,
    durationLabel: String,
    body: String,
    evaluationQuestions: String = ""
) {
    if (body.isBlank() && evaluationQuestions.isBlank()) return
    val figures = remember(body) { GeometryFigureParser.extractFigures(body) }
    val cleanBody = remember(body) { GeometryFigureParser.stripFigureTokens(body) }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
    ) {
        // Rightmost column (RTL): المراحل والمدة
        Column(
            modifier = Modifier
                .weight(0.24f)
                .fillMaxHeight()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = stageTitle,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = durationLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        VerticalDivider(
            modifier = Modifier.fillMaxHeight(),
            color = MaterialTheme.colorScheme.outlineVariant
        )
        // Middle column (RTL): سير الدرس
        Column(
            modifier = Modifier
                .weight(0.46f)
                .fillMaxHeight()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (cleanBody.isNotBlank()) {
                MathText(
                    text = cleanBody,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            figures.forEach { fig ->
                GeometryFigureCanvas(
                    spec = fig,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                )
            }
        }
        VerticalDivider(
            modifier = Modifier.fillMaxHeight(),
            color = MaterialTheme.colorScheme.outlineVariant
        )
        // Leftmost column (RTL - يسار سير الدرس): التقويم
        Column(
            modifier = Modifier
                .weight(0.30f)
                .fillMaxHeight()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = evaluationQuestions.ifBlank { "—" },
                style = MaterialTheme.typography.bodySmall,
                color = if (evaluationQuestions.isNotBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PreviewSection(title: String, body: String) {
    if (body.isBlank()) return
    val figures = remember(body) { GeometryFigureParser.extractFigures(body) }
    val cleanBody = remember(body) { GeometryFigureParser.stripFigureTokens(body) }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.primary
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            if (cleanBody.isNotBlank()) {
                Text(
                    text = cleanBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            figures.forEach { fig ->
                GeometryFigureCanvas(
                    spec = fig,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(185.dp)
                )
            }
        }
    }
}

private fun suggestNextNoteNumber(
    notes: List<LessonNote>,
    levelCode: String,
    domain: String
): String {
    val matching = notes.filter { it.level == levelCode && it.domain == domain }
        .ifEmpty { notes.filter { it.level == levelCode } }
    val maxNum = matching.mapNotNull { n ->
        Regex("\\d+").find(n.noteNumber)?.value?.toIntOrNull()
    }.maxOrNull() ?: matching.size
    return String.format(java.util.Locale.US, "%02d", maxNum + 1)
}

private fun convertLessonNoteToAssessment(note: LessonNote): AssessmentDoc {
    val exercises = mutableListOf<ExerciseItem>()
    val resolvedWarmEval = note.resolvedWarmUpEval()
    val resolvedDiscEval = note.resolvedDiscoveryEval()
    val resolvedSumEval = note.resolvedSummaryEval()
    val resolvedAppEval = note.resolvedApplicationEval()
    if (note.applicationStage.isNotBlank()) {
        exercises += ExerciseItem(
            title = "التمرين الأول (استثمار وتطبيق)",
            points = 8L,
            statement = note.applicationStage.trim(),
            solution = resolvedAppEval.ifBlank { note.summaryStage }.trim()
        )
    }
    if (note.discoveryStage.isNotBlank()) {
        exercises += ExerciseItem(
            title = "التمرين الثاني (وضعية تطبيقية)",
            points = 7L,
            statement = note.discoveryStage.trim(),
            solution = resolvedDiscEval.ifBlank { note.summaryStage }.trim()
        )
    }
    val extraEval = listOfNotNull(
        resolvedWarmEval.takeIf { it.isNotBlank() },
        resolvedSumEval.takeIf { it.isNotBlank() },
        resolvedAppEval.takeIf { it.isNotBlank() && note.applicationStage.isBlank() }
    ).joinToString("\n• ")
    if (extraEval.isNotBlank()) {
        exercises += ExerciseItem(
            title = "التمرين الثالث (أسئلة تقويمية ومعالجة)",
            points = 5L,
            statement = "• $extraEval",
            solution = note.expectedDifficulties.ifBlank { note.summaryStage }.trim()
        )
    }
    if (exercises.isEmpty()) {
        exercises += ExerciseItem(
            title = "التمرين الأول",
            points = 20L,
            statement = "تطبيق حول درس: ${note.resourceTitle.ifBlank { note.sequenceTitle }}",
            solution = note.summaryStage.trim()
        )
    }
    val totalPts = exercises.sumOf { it.points }.coerceIn(1L, 20L)
    return AssessmentDoc(
        title = "واجب منزلي: ${note.resourceTitle.ifBlank { note.sequenceTitle }}",
        docType = AssessmentType.HOMEWORK.code,
        level = note.level,
        term = note.term,
        durationLabel = "واجب منزلي / 1 ساعة",
        totalPoints = totalPts,
        exercises = exercises
    )
}

