package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.Architecture
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.FilledTonalButton
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.focus.onFocusChanged
import com.example.R
import com.example.data.AcademicTerm
import com.example.data.AlgerianCurriculumCatalog
import com.example.data.AssessmentCorrectionStatus
import com.example.data.AssessmentDoc
import com.example.data.AssessmentType
import com.example.data.BemExamCatalog
import com.example.data.CustomExercise
import com.example.data.DiagnosticAndLaunchCatalog
import com.example.data.DigitalExerciseBankCatalog
import com.example.data.ExerciseBankDomain
import com.example.data.ExerciseBankSource
import com.example.data.ExerciseDifficulty
import com.example.data.ExerciseItem
import com.example.data.GeometryFigureParser
import com.example.data.MathLevel
import com.example.data.PdfExportHelper
import com.example.data.SignatureHelper
import com.example.data.TeacherProfile
import com.example.data.WordDocxExportHelper
import com.example.ui.components.GeometryFigureCanvas
import com.example.ui.components.MathText
import com.example.ui.components.GeometrySketcherDialog
import com.example.ui.components.MathSymbolToolbar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssessmentsScreen(
    assessments: List<AssessmentDoc>,
    customExercises: List<CustomExercise> = emptyList(),
    profile: TeacherProfile?,
    isProActive: Boolean,
    teacherSignatureData: String = "",
    initialSectionTab: Int = 0,
    pendingAiAssessment: AssessmentDoc? = null,
    onConsumePendingAiAssessment: () -> Unit = {},
    onOpenAiGenerator: () -> Unit = {},
    onOpenScanner: () -> Unit = {},
    onSaveAssessment: (AssessmentDoc, () -> Unit) -> Unit,
    onDeleteAssessment: (String) -> Unit,
    onSaveCustomExercise: (CustomExercise, () -> Unit) -> Unit = { _, _ -> },
    onDeleteCustomExercise: (String) -> Unit = {},
    onRequirePro: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val signatureBitmap = remember(teacherSignatureData) {
        SignatureHelper.renderSignatureBitmap(teacherSignatureData)
    }
    var sectionTab by remember(initialSectionTab) { mutableIntStateOf(initialSectionTab) }
    var selectedTypeFilter by remember { mutableStateOf<String?>(null) }
    var selectedLevelFilter by remember { mutableStateOf<String?>(null) }
    var selectedTermFilter by remember { mutableStateOf<String?>(null) }
    var onlyCorrectedFilter by remember { mutableStateOf(false) }
    var assessmentSearch by remember { mutableStateOf("") }
    var selectedBemDomain by remember { mutableStateOf("الكل") }
    var integrationSubMode by remember { mutableIntStateOf(0) }
    var integrationLevel by remember { mutableStateOf(MathLevel.AM4) }
    var seriesTerm by remember { mutableStateOf(AcademicTerm.T1) }
    var seriesType by remember { mutableStateOf(AssessmentType.HOMEWORK) }
    var customSeriesTitle by remember { mutableStateOf("") }
    var selectedHwIds by remember { mutableStateOf(setOf<String>()) }
    var editingDoc by remember { mutableStateOf<AssessmentDoc?>(null) }
    var previewingDoc by remember { mutableStateOf<AssessmentDoc?>(null) }

    // Generator & Unified Digital Exercise Bank states
    var showGeneratorSheet by remember { mutableStateOf(false) }
    var editingCustomExercise by remember { mutableStateOf<CustomExercise?>(null) }
    var customExLevelFilter by remember { mutableStateOf<MathLevel?>(null) }
    var bankDomainFilter by remember { mutableStateOf<ExerciseBankDomain?>(null) }
    var bankSourceFilter by remember { mutableStateOf(ExerciseBankSource.ALL) }
    var customExDiffFilter by remember { mutableStateOf<ExerciseDifficulty?>(null) }
    var customExSearch by remember { mutableStateOf("") }
    var selectedCustomExIds by remember { mutableStateOf(setOf<String>()) }
    val unifiedBankExercises = remember(customExercises) {
        DigitalExerciseBankCatalog.buildUnifiedList(customExercises)
    }

    if (pendingAiAssessment != null && editingDoc == null) {
        editingDoc = pendingAiAssessment
        onConsumePendingAiAssessment()
    }

    if (editingDoc != null) {
        AssessmentEditorScreen(
            initialDoc = editingDoc!!,
            customExercises = customExercises,
            onBack = { editingDoc = null },
            onSave = { updated ->
                onSaveAssessment(updated) { editingDoc = null }
            },
            onSaveToCustomBank = { item, lvl, trm ->
                onSaveCustomExercise(
                    CustomExercise(
                        level = lvl,
                        term = trm,
                        domain = "أنشطة عددية",
                        difficulty = ExerciseDifficulty.MEDIUM.code,
                        title = item.title.ifBlank { "تمرين مخصص" },
                        points = item.points.coerceIn(1L, 20L),
                        statement = item.statement,
                        solution = item.solution
                    )
                ) {}
            }
        )
        return
    }

    if (previewingDoc != null) {
        AssessmentPreviewScreen(
            doc = previewingDoc!!,
            profile = profile,
            onBack = { previewingDoc = null },
            onEdit = {
                val target = previewingDoc
                previewingDoc = null
                editingDoc = target
            },
            onExportPdf = { withSolutions ->
                if (isProActive) {
                    PdfExportHelper.exportAndShareAssessment(
                        context = context,
                        assessment = previewingDoc!!,
                        profile = profile,
                        includeSolutions = withSolutions,
                        signatureBitmap = signatureBitmap,
                        printDirectly = false
                    ).onFailure { onMessage("تعذر تصدير ملف PDF: ${it.localizedMessage}") }
                } else {
                    onMessage("تصدير المواضيع بصيغة PDF متاح لمشتركي OstoraDz Pro")
                    onRequirePro()
                }
            },
            onPrintPdf = { withSolutions ->
                if (isProActive) {
                    PdfExportHelper.exportAndShareAssessment(
                        context = context,
                        assessment = previewingDoc!!,
                        profile = profile,
                        includeSolutions = withSolutions,
                        signatureBitmap = signatureBitmap,
                        printDirectly = true
                    ).onFailure { onMessage("تعذر الطباعة المباشرة: ${it.localizedMessage}") }
                } else {
                    onMessage("الطباعة المباشرة متاحة لمشتركي OstoraDz Pro")
                    onRequirePro()
                }
            },
            onExportWord = { withSolutions ->
                if (isProActive) {
                    WordDocxExportHelper.exportAndShareAssessmentDocx(
                        context = context,
                        doc = previewingDoc!!,
                        profile = profile,
                        includeSolutions = withSolutions,
                        signatureBitmap = signatureBitmap
                    ).onFailure { onMessage("تعذر تصدير ملف Word: ${it.localizedMessage}") }
                } else {
                    onMessage("تصدير المواضيع بصيغة Word (.docx) متاح لمشتركي OstoraDz Pro")
                    onRequirePro()
                }
            }
        )
        return
    }

    val filtered = remember(assessments, selectedTypeFilter, selectedLevelFilter, selectedTermFilter, onlyCorrectedFilter, assessmentSearch) {
        val q = assessmentSearch.trim()
        assessments.filter { doc ->
            val matchType = selectedTypeFilter == null || doc.docType == selectedTypeFilter
            val matchLevel = selectedLevelFilter == null || doc.level == selectedLevelFilter
            val matchTerm = selectedTermFilter == null || doc.term == selectedTermFilter
            val matchCorrected = !onlyCorrectedFilter || doc.correctionStatus() == AssessmentCorrectionStatus.FULL
            val matchSearch = q.isBlank() ||
                doc.title.contains(q, ignoreCase = true) ||
                doc.exercises.any { it.title.contains(q, ignoreCase = true) || it.statement.contains(q, ignoreCase = true) }
            matchType && matchLevel && matchTerm && matchCorrected && matchSearch
        }
    }
    val correctedCount = remember(assessments) {
        assessments.count { it.correctionStatus() == AssessmentCorrectionStatus.FULL }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("assessments_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "الفروض والاختبارات المصححة",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "ولّد ونظّم الفروض والاختبارات مع التصحيح النموذجي وأضف تمارينك المخصصة لكل مستوى",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("assessments_section_switcher")
                    ) {
                        val tabs = listOf(
                            0 to "مواضيعي (${assessments.size})",
                            4 to "بنك التمارين (${unifiedBankExercises.size})",
                            1 to "BEM",
                            2 to "تشخيصية",
                            3 to "إدماج وسلاسل"
                        )
                        items(tabs) { (tabIdx, label) ->
                            FilterChip(
                                selected = sectionTab == tabIdx,
                                onClick = { sectionTab = tabIdx },
                                label = { Text(label, maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                                modifier = Modifier.testTag("assessments_tab_$tabIdx")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showGeneratorSheet = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1.25f)
                                .heightIn(min = 48.dp)
                                .testTag("exams_open_generator_button")
                        ) {
                            Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("مولّد مصحّح", maxLines = 1, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                        FilledTonalButton(
                            onClick = onOpenAiGenerator,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1.1f)
                                .heightIn(min = 48.dp)
                                .testTag("exams_open_ai_button")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("ذكاء اصطناعي", maxLines = 1, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                        FilledTonalButton(
                            onClick = onOpenScanner,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("exams_open_scanner_button")
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = "ماسح الكاميرا", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            if (sectionTab == 1) {
                // BEM Archive View
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(BemExamCatalog.domainFilters) { dom ->
                            FilterChip(
                                selected = selectedBemDomain == dom,
                                onClick = { selectedBemDomain = dom },
                                label = { Text(dom) }
                            )
                        }
                    }
                }

                val filteredBem = BemExamCatalog.exams.filter { entry ->
                    selectedBemDomain == "الكل" || selectedBemDomain in entry.domains
                }
                items(filteredBem, key = { it.id }) { bem ->
                    val doc = remember(bem) { bem.toAssessmentDoc() }
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { previewingDoc = doc }
                            .testTag("bem_card_${bem.year}")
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                                                imageVector = Icons.Rounded.School,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = "BEM ${bem.year}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = "20 نقطة • 2 ساعة",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "شهادة التعليم المتوسط — ${bem.sessionLabel}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = bem.highlights,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { previewingDoc = doc },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("معاينة وحل", style = MaterialTheme.typography.labelSmall)
                                }
                                FilledTonalButton(
                                    onClick = {
                                        onSaveAssessment(doc) { sectionTab = 0 }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("نسخ لمواضيعي", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            } else if (sectionTab == 2) {
                // Diagnostic Assessments (1AM–4AM)
                items(DiagnosticAndLaunchCatalog.diagnosticExams, key = { it.id }) { diag ->
                    val doc = remember(diag) { diag.toAssessmentDoc() }
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { previewingDoc = doc }
                            .testTag("diag_card_${diag.id}")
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
                                            imageVector = Icons.Rounded.Quiz,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "تقويم تشخيصي • ${diag.level.arabicLabel}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                                Text(
                                    text = "${diag.durationLabel} • 20 ن",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = diag.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "المكتسبات القبلية المستهدفة: ${diag.targetPrerequisites.joinToString(" • ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { previewingDoc = doc },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("معاينة وحل", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (isProActive) {
                                            WordDocxExportHelper.exportAndShareAssessmentDocx(
                                                context = context,
                                                doc = doc,
                                                profile = profile,
                                                includeSolutions = false,
                                                signatureBitmap = signatureBitmap
                                            ).onFailure { onMessage("تعذر تصدير ملف Word: ${it.localizedMessage}") }
                                        } else {
                                            onMessage("تصدير Word (.docx) متاح لمشتركي OstoraDz Pro")
                                            onRequirePro()
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(0.9f)
                                ) {
                                    Icon(Icons.Rounded.Article, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Word", style = MaterialTheme.typography.labelSmall)
                                }
                                FilledTonalButton(
                                    onClick = { onSaveAssessment(doc) { sectionTab = 0 } },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1.1f)
                                ) {
                                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("حفظ بمواضيعي", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            } else if (sectionTab == 3) {
                integrationAndHomeworkItems(
                    subMode = integrationSubMode,
                    onSelectSubMode = { integrationSubMode = it },
                    selectedLevel = integrationLevel,
                    onSelectLevel = { integrationLevel = it },
                    selectedSeriesTerm = seriesTerm,
                    onSelectSeriesTerm = { seriesTerm = it },
                    selectedSeriesType = seriesType,
                    onSelectSeriesType = { seriesType = it },
                    customSeriesTitle = customSeriesTitle,
                    onCustomSeriesTitleChange = { customSeriesTitle = it },
                    selectedExerciseIds = selectedHwIds,
                    onToggleExerciseId = { id ->
                        selectedHwIds = if (id in selectedHwIds) selectedHwIds - id else selectedHwIds + id
                    },
                    onSelectAllForLevel = { entries ->
                        selectedHwIds = selectedHwIds + entries.map { it.id }
                    },
                    onPreviewDoc = { doc -> previewingDoc = doc },
                    onSaveDoc = { doc -> onSaveAssessment(doc) { sectionTab = 0 } },
                    onExportIntegrationWord = { sit, includeSol ->
                        if (isProActive) {
                            WordDocxExportHelper.exportAndShareIntegrationSituationDocx(context, sit, profile, includeSol)
                                .onFailure { onMessage("تعذر تصدير ملف Word: ${it.localizedMessage}") }
                        } else {
                            onMessage("تصدير Word (.docx) متاح لمشتركي OstoraDz Pro")
                            onRequirePro()
                        }
                    }
                )
            } else if (sectionTab == 4) {
                digitalExerciseBankItems(
                    unifiedList = unifiedBankExercises,
                    selectedDomain = bankDomainFilter,
                    selectedLevel = customExLevelFilter,
                    selectedSource = bankSourceFilter,
                    selectedDifficulty = customExDiffFilter,
                    searchQuery = customExSearch,
                    selectedIdsForBuild = selectedCustomExIds,
                    onSelectDomain = { bankDomainFilter = it },
                    onSelectLevel = { customExLevelFilter = it },
                    onSelectSource = { bankSourceFilter = it },
                    onSelectDifficulty = { customExDiffFilter = it },
                    onSearchQueryChange = { customExSearch = it },
                    onToggleSelectForBuild = { id ->
                        selectedCustomExIds = if (id in selectedCustomExIds) {
                            selectedCustomExIds - id
                        } else {
                            selectedCustomExIds + id
                        }
                    },
                    onClearSelection = { selectedCustomExIds = emptySet() },
                    onBuildAssessmentFromSelected = { builtDoc ->
                        selectedCustomExIds = emptySet()
                        editingDoc = builtDoc
                    },
                    onAddCustomExercise = {
                        editingCustomExercise = CustomExercise(
                            level = (customExLevelFilter ?: MathLevel.AM4).code,
                            term = AcademicTerm.T1.code,
                            domain = bankDomainFilter?.fullLabel ?: "أنشطة عددية"
                        )
                    },
                    onEditCustomExercise = { ex -> editingCustomExercise = ex },
                    onDeleteCustomExercise = { id ->
                        selectedCustomExIds = selectedCustomExIds - "custom_$id"
                        onDeleteCustomExercise(id)
                    },
                    onCloneToCustomBank = { ex ->
                        onSaveCustomExercise(
                            CustomExercise(
                                level = ex.level.code,
                                term = ex.term.code,
                                domain = ex.domain.fullLabel,
                                difficulty = ex.difficulty.code,
                                title = ex.title,
                                points = ex.item.points.coerceIn(1L, 20L),
                                statement = ex.item.statement,
                                solution = ex.item.solution
                            )
                        ) {}
                    },
                    onNotify = onMessage
                )
            } else {
                // Summary KPI bar for organized assessments
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "${assessments.size}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text("إجمالي المواضيع", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "$correctedCount",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text("مصحّحة بالكامل", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { sectionTab = 4 }
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "${unifiedBankExercises.size}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text("بنك التمارين", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                // Search bar
                item {
                    OutlinedTextField(
                        value = assessmentSearch,
                        onValueChange = { assessmentSearch = it },
                        placeholder = { Text("ابحث بالعنوان أو نص التمرين…") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = if (assessmentSearch.isNotBlank()) {
                            {
                                IconButton(onClick = { assessmentSearch = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "مسح البحث")
                                }
                            }
                        } else null,
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("assessments_search_input")
                    )
                }

                // Level & Term & Corrected-only filters
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedLevelFilter == null,
                                    onClick = { selectedLevelFilter = null },
                                    label = { Text("كل المستويات", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                            items(MathLevel.entries) { lvl ->
                                FilterChip(
                                    selected = selectedLevelFilter == lvl.code,
                                    onClick = {
                                        selectedLevelFilter = if (selectedLevelFilter == lvl.code) null else lvl.code
                                    },
                                    label = { Text(lvl.shortLabel, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = onlyCorrectedFilter,
                                    onClick = { onlyCorrectedFilter = !onlyCorrectedFilter },
                                    label = { Text("المصحّحة فقط ✓", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedTermFilter == null,
                                    onClick = { selectedTermFilter = null },
                                    label = { Text("كل الفصول", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                            items(AcademicTerm.entries) { tr ->
                                FilterChip(
                                    selected = selectedTermFilter == tr.code,
                                    onClick = {
                                        selectedTermFilter = if (selectedTermFilter == tr.code) null else tr.code
                                    },
                                    label = { Text(tr.arabicLabel, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                            items(AssessmentType.entries) { type ->
                                FilterChip(
                                    selected = selectedTypeFilter == type.code,
                                    onClick = {
                                        selectedTypeFilter = if (selectedTypeFilter == type.code) null else type.code
                                    },
                                    label = { Text(type.arabicLabel, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }

                // Quick Create Presets Row
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(AssessmentType.entries) { type ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                modifier = Modifier.clickable {
                                    editingDoc = AssessmentDoc(
                                        title = "${type.arabicLabel} في مادة الرياضيات",
                                        docType = type.code,
                                        level = MathLevel.AM4.code,
                                        term = AcademicTerm.T1.code,
                                        durationLabel = type.defaultDuration,
                                        exercises = AlgerianCurriculumCatalog.exerciseBank
                                            .filter { it.level == MathLevel.AM4 }
                                            .take(2)
                                            .map { it.item }
                                    )
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "إنشاء ${type.arabicLabel}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }
                }

                if (filtered.isEmpty()) {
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
                                    imageVector = Icons.Rounded.FactCheck,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "لا توجد فروض أو اختبارات محفوظة بعد",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "اضغط على زر الإضافة أو استخدم المساعد الذكي أو انسخ من حقيبة BEM.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { doc ->
                        AssessmentCard(
                            doc = doc,
                            onPreview = { previewingDoc = doc },
                            onEdit = { editingDoc = doc },
                            onExportStudentPdf = {
                                if (isProActive) {
                                    PdfExportHelper.exportAndShareAssessment(
                                        context = context,
                                        assessment = doc,
                                        profile = profile,
                                        includeSolutions = false,
                                        signatureBitmap = signatureBitmap
                                    ).onFailure { onMessage("تعذر تصدير PDF: ${it.localizedMessage}") }
                                } else {
                                    onMessage("تصدير المواضيع بصيغة PDF متاح لمشتركي OstoraDz Pro")
                                    onRequirePro()
                                }
                            },
                            onExportSolutionPdf = {
                                if (isProActive) {
                                    PdfExportHelper.exportAndShareAssessment(
                                        context = context,
                                        assessment = doc,
                                        profile = profile,
                                        includeSolutions = true,
                                        signatureBitmap = signatureBitmap
                                    ).onFailure { onMessage("تعذر تصدير PDF: ${it.localizedMessage}") }
                                } else {
                                    onMessage("تصدير التصحيح النموذجي بصيغة PDF متاح لمشتركي OstoraDz Pro")
                                    onRequirePro()
                                }
                            },
                            onDuplicate = {
                                editingDoc = doc.copy(
                                    id = "",
                                    title = "${doc.title} (نسخة)"
                                )
                            },
                            onDelete = { onDeleteAssessment(doc.id) }
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                if (sectionTab == 4) {
                    editingCustomExercise = CustomExercise(
                        level = (customExLevelFilter ?: MathLevel.AM4).code,
                        term = AcademicTerm.T1.code
                    )
                } else {
                    editingDoc = AssessmentDoc(
                        title = "الفرض المحروس الأول في مادة الرياضيات",
                        docType = AssessmentType.TEST.code,
                        level = selectedLevelFilter ?: MathLevel.AM4.code,
                        term = selectedTermFilter ?: AcademicTerm.T1.code,
                        durationLabel = "1 ساعة",
                        exercises = listOf(
                            ExerciseItem(
                                title = "التمرين الأول",
                                points = 6L,
                                statement = "",
                                solution = ""
                            )
                        )
                    )
                }
            },
            containerColor = MaterialTheme.colorScheme.secondary,
            contentColor = MaterialTheme.colorScheme.onSecondary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_assessment_fab")
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = if (sectionTab == 4) "إضافة تمرين مخصص" else stringResource(R.string.cd_add_exam)
            )
        }
    }

    if (showGeneratorSheet) {
        AssessmentGeneratorSheet(
            customExercises = customExercises,
            onDismiss = { showGeneratorSheet = false },
            onGenerated = { doc ->
                showGeneratorSheet = false
                editingDoc = doc
            },
            onOpenAiGenerator = onOpenAiGenerator
        )
    }

    editingCustomExercise?.let { target ->
        CustomExerciseEditorSheet(
            initialExercise = target,
            onDismiss = { editingCustomExercise = null },
            onSave = { saved ->
                onSaveCustomExercise(saved) {
                    editingCustomExercise = null
                }
            }
        )
    }
}

@Composable
private fun AssessmentCard(
    doc: AssessmentDoc,
    onPreview: () -> Unit,
    onEdit: () -> Unit,
    onExportStudentPdf: () -> Unit,
    onExportSolutionPdf: () -> Unit,
    onDuplicate: () -> Unit = {},
    onDelete: () -> Unit
) {
    val correction = doc.correctionStatus()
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
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = AssessmentType.fromCode(doc.docType).arabicLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = MathLevel.fromCode(doc.level).shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = when (correction) {
                            AssessmentCorrectionStatus.FULL -> MaterialTheme.colorScheme.tertiaryContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                    ) {
                        Text(
                            text = correction.arabicLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = when (correction) {
                                AssessmentCorrectionStatus.FULL -> MaterialTheme.colorScheme.onTertiaryContainer
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                }
                Text(
                    text = "${doc.totalPoints} نقطة • ${doc.durationLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = doc.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${AcademicTerm.fromCode(doc.term).arabicLabel} • ${doc.exercises.size} تمارين",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "نسخ الموضوع")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onExportStudentPdf,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("التلميذ", style = MaterialTheme.typography.labelSmall)
                    }
                    FilledTonalButton(
                        onClick = onExportSolutionPdf,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("التصحيح", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AssessmentEditorScreen(
    initialDoc: AssessmentDoc,
    customExercises: List<CustomExercise> = emptyList(),
    onBack: () -> Unit,
    onSave: (AssessmentDoc) -> Unit,
    onSaveToCustomBank: (ExerciseItem, String, String) -> Unit = { _, _, _ -> }
) {
    BackHandler(onBack = onBack)

    var title by remember { mutableStateOf(initialDoc.title) }
    var docType by remember { mutableStateOf(initialDoc.docType) }
    var level by remember { mutableStateOf(initialDoc.level) }
    var term by remember { mutableStateOf(initialDoc.term) }
    var durationLabel by remember { mutableStateOf(initialDoc.durationLabel) }
    val exercises = remember {
        mutableStateListOf<ExerciseItem>().apply {
            if (initialDoc.exercises.isNotEmpty()) addAll(initialDoc.exercises)
            else add(ExerciseItem(title = "التمرين الأول", points = 6L))
        }
    }
    var showBankSheet by remember { mutableStateOf(false) }
    var activeExerciseIdx by remember { mutableIntStateOf(0) }
    var activeIsSolution by remember { mutableStateOf(false) }

    val totalPoints = exercises.sumOf { it.points.coerceIn(1L, 20L) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (initialDoc.id.isBlank()) "صانع الموضوع" else "تعديل الموضوع") },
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
                                initialDoc.copy(
                                    title = title,
                                    docType = docType,
                                    level = level,
                                    term = term,
                                    durationLabel = durationLabel,
                                    totalPoints = totalPoints.coerceIn(1L, 40L),
                                    exercises = exercises.toList()
                                )
                            )
                        },
                        enabled = title.isNotBlank() && exercises.any { it.statement.isNotBlank() },
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("save_assessment_button")
                    ) {
                        Text(stringResource(R.string.action_save))
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("نوع الموضوع", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssessmentType.entries.forEach { t ->
                            FilterChip(
                                selected = docType == t.code,
                                onClick = {
                                    docType = t.code
                                    durationLabel = t.defaultDuration
                                },
                                label = { Text(t.arabicLabel) }
                            )
                        }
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
                        AcademicTerm.entries.forEach { tr ->
                            FilterChip(
                                selected = term == tr.code,
                                onClick = { term = tr.code },
                                label = { Text(tr.arabicLabel) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("عنوان الفرض / الاختبار *") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("assessment_title_input")
                    )
                    OutlinedTextField(
                        value = durationLabel,
                        onValueChange = { durationLabel = it },
                        label = { Text("المدة (مثلاً: 1 ساعة أو 2 ساعة)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Points summary & Bank trigger
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "مجموع التنقيط: $totalPoints / 20 نقطة",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "${exercises.size} تمارين حالياً",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Button(
                                onClick = { showBankSheet = true },
                                modifier = Modifier.testTag("open_exercise_bank_button")
                            ) {
                                Icon(Icons.Rounded.LibraryAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("بنك التمارين")
                            }
                        }
                    }

                    var showGeometryDialog by remember { mutableStateOf(false) }

                    MathSymbolToolbar(
                        activeFieldLabel = if (activeIsSolution) {
                            "حل التمرين ${activeExerciseIdx + 1}"
                        } else {
                            "نص التمرين ${activeExerciseIdx + 1}"
                        },
                        onInsertSymbol = { sym ->
                            val targetIdx = activeExerciseIdx.coerceIn(0, exercises.lastIndex.coerceAtLeast(0))
                            if (targetIdx < exercises.size) {
                                val current = exercises[targetIdx]
                                exercises[targetIdx] = if (activeIsSolution) {
                                    current.copy(solution = current.solution + sym)
                                } else {
                                    current.copy(statement = current.statement + sym)
                                }
                            }
                        }
                    )

                    FilledTonalButton(
                        onClick = { showGeometryDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_exam_geometry_sketcher_btn")
                    ) {
                        Icon(Icons.Rounded.Architecture, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("إدراج شكل هندسي في التمرين ${activeExerciseIdx + 1} (يُطبع في PDF)")
                    }

                    if (showGeometryDialog) {
                        GeometrySketcherDialog(
                            onDismiss = { showGeometryDialog = false },
                            onInsertFigureToken = { token ->
                                val targetIdx = activeExerciseIdx.coerceIn(0, exercises.lastIndex.coerceAtLeast(0))
                                if (targetIdx < exercises.size) {
                                    val current = exercises[targetIdx]
                                    val prefix = if (current.statement.isBlank()) "" else "${current.statement}\n"
                                    exercises[targetIdx] = current.copy(statement = "$prefix$token")
                                }
                                showGeometryDialog = false
                            }
                        )
                    }
                }
            }

            itemsIndexed(exercises) { idx, ex ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "تمرين رقم ${idx + 1}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (exercises.size > 1) {
                                IconButton(onClick = { exercises.removeAt(idx) }) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = stringResource(R.string.action_delete),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = ex.title,
                                onValueChange = { exercises[idx] = ex.copy(title = it) },
                                label = { Text("عنوان التمرين") },
                                singleLine = true,
                                modifier = Modifier.weight(2f)
                            )
                            OutlinedTextField(
                                value = ex.points.toString(),
                                onValueChange = { raw ->
                                    val pts = raw.filter(Char::isDigit).toLongOrNull() ?: 1L
                                    exercises[idx] = ex.copy(points = pts.coerceIn(1L, 20L))
                                },
                                label = { Text("النقاط") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = ex.statement,
                            onValueChange = { exercises[idx] = ex.copy(statement = it) },
                            label = { Text("نص التمرين *") },
                            minLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged {
                                    if (it.isFocused) {
                                        activeExerciseIdx = idx
                                        activeIsSolution = false
                                    }
                                }
                        )
                        OutlinedTextField(
                            value = ex.solution,
                            onValueChange = { exercises[idx] = ex.copy(solution = it) },
                            label = { Text("التصحيح النموذجي (اختياري)") },
                            minLines = 2,
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged {
                                    if (it.isFocused) {
                                        activeExerciseIdx = idx
                                        activeIsSolution = true
                                    }
                                }
                        )
                        if (ex.statement.isNotBlank()) {
                            OutlinedButton(
                                onClick = { onSaveToCustomBank(ex, level, term) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("حفظ هذا التمرين في بنك تماريني (${MathLevel.fromCode(level).shortLabel})", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = {
                        if (exercises.size < 12) {
                            exercises.add(
                                ExerciseItem(
                                    title = "التمرين ${exercises.size + 1}",
                                    points = 4L
                                )
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("إضافة تمرين مخصص")
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showBankSheet) {
        var bankSourceTab by remember { mutableIntStateOf(if (customExercises.any { it.level == level }) 0 else 1) }
        ModalBottomSheet(onDismissRequest = { showBankSheet = false }) {
            val matchingCustom = customExercises.filter { it.level == level }
            val matchingBuiltIn = AlgerianCurriculumCatalog.exerciseBank.filter { it.level.code == level }
                .ifEmpty { AlgerianCurriculumCatalog.exerciseBank }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "بنك التمارين (${MathLevel.fromCode(level).shortLabel})",
                    style = MaterialTheme.typography.titleLarge
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = bankSourceTab == 0,
                        onClick = { bankSourceTab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) {
                        Text("تماريني (${matchingCustom.size})")
                    }
                    SegmentedButton(
                        selected = bankSourceTab == 1,
                        onClick = { bankSourceTab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) {
                        Text("بنك المنهاج (${matchingBuiltIn.size})")
                    }
                }
                Text(
                    text = "انقر على أي تمرين لإدراجه مع حله النموذجي وسلّم التنقيط",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 28.dp)
                ) {
                    if (bankSourceTab == 0) {
                        if (matchingCustom.isEmpty()) {
                            item {
                                Text(
                                    text = "لا توجد تمارين مخصصة محفوظة لهذا المستوى بعد. يمكنك حفظ أي تمرين من المحرر أو إضافته من تبويب «تماريني».",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 18.dp)
                                )
                            }
                        } else {
                            items(matchingCustom, key = { it.id }) { ce ->
                                val item = ce.toExerciseItem()
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (exercises.size == 1 && exercises[0].statement.isBlank()) {
                                                exercises[0] = item
                                            } else if (exercises.size < 12) {
                                                exercises.add(item)
                                            }
                                            showBankSheet = false
                                        }
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = ce.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = "${ce.points} ن",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = ce.statement,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        items(matchingBuiltIn, key = { it.id }) { bankEntry ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (exercises.size == 1 && exercises[0].statement.isBlank()) {
                                            exercises[0] = bankEntry.item
                                        } else if (exercises.size < 12) {
                                            exercises.add(bankEntry.item)
                                        }
                                        showBankSheet = false
                                    }
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = bankEntry.topic,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "${bankEntry.item.points} ن",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = bankEntry.item.statement,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AssessmentPreviewScreen(
    doc: AssessmentDoc,
    profile: TeacherProfile?,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onExportPdf: (Boolean) -> Unit,
    onPrintPdf: (Boolean) -> Unit = {},
    onExportWord: (Boolean) -> Unit
) {
    BackHandler(onBack = onBack)
    var showSolutions by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("معاينة الموضوع", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { onPrintPdf(showSolutions) }, modifier = Modifier.testTag("print_exam_button")) {
                        Icon(Icons.Rounded.Print, contentDescription = "طباعة الموضوع")
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.action_edit))
                    }
                    OutlinedButton(
                        onClick = { onExportWord(showSolutions) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .testTag("export_exam_docx_button")
                    ) {
                        Icon(Icons.Rounded.Article, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Word", style = MaterialTheme.typography.labelMedium)
                    }
                    Button(
                        onClick = { onExportPdf(showSolutions) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("export_exam_pdf_button")
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF", style = MaterialTheme.typography.labelMedium)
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
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = !showSolutions,
                    onClick = { showSolutions = false },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                ) {
                    Text("ورقة الموضوع")
                }
                SegmentedButton(
                    selected = showSolutions,
                    onClick = { showSolutions = true },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                ) {
                    Text("مع التصحيح النموذجي")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onExportPdf(false) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_student_pdf_button")
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("التلميذ PDF", style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = { onExportPdf(true) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_solution_pdf_button")
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("التصحيح PDF", style = MaterialTheme.typography.labelMedium)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onExportWord(false) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_student_docx_button")
                ) {
                    Icon(Icons.Rounded.Article, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("التلميذ Word", style = MaterialTheme.typography.labelMedium)
                }
                FilledTonalButton(
                    onClick = { onExportWord(true) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_solution_docx_button")
                ) {
                    Icon(Icons.Rounded.Article, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("التصحيح Word", style = MaterialTheme.typography.labelMedium)
                }
            }

            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "الجمهورية الجزائرية الديمقراطية الشعبية\nوزارة التربية الوطنية",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "المتوسطة: ${profile?.schoolName?.ifBlank { "—" } ?: "—"}  •  مديرية التربية: ${profile?.wilaya?.ifBlank { "—" } ?: "—"}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "المستوى: ${MathLevel.fromCode(doc.level).arabicLabel}  •  المدة: ${doc.durationLabel}  •  السنة: ${profile?.academicYear?.ifBlank { "2026 / 2027" } ?: "2026 / 2027"}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    Text(
                        text = "${AssessmentType.fromCode(doc.docType).arabicLabel}: ${doc.title}",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    HorizontalDivider()

                    doc.exercises.forEachIndexed { index, ex ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = ex.title.ifBlank { "التمرين ${index + 1}" },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "(${ex.points} ن)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            val figures = remember(ex.statement) { GeometryFigureParser.extractFigures(ex.statement) }
                            val cleanStatement = remember(ex.statement) { GeometryFigureParser.stripFigureTokens(ex.statement) }
                            if (cleanStatement.isNotBlank()) {
                                MathText(
                                    text = cleanStatement,
                                    style = MaterialTheme.typography.bodyMedium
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
                            if (showSolutions && ex.solution.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = "التصحيح النموذجي:",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        MathText(
                                            text = ex.solution,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                        }
                        if (index < doc.exercises.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }
}
