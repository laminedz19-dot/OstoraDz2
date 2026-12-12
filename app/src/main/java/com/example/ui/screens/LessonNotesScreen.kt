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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.R
import androidx.compose.ui.focus.onFocusChanged
import com.example.ui.components.MathSymbolToolbar
import com.example.data.AcademicTerm
import com.example.data.AlgerianCurriculumCatalog
import com.example.data.DiagnosticAndLaunchCatalog
import com.example.data.GeometryFigureParser
import com.example.data.LessonNote
import com.example.data.MathLevel
import com.example.data.NoteTemplateStyle
import com.example.data.PdfExportHelper
import com.example.data.RevisionAndTenureCatalog
import com.example.data.StarterNoteTemplate
import com.example.data.TeacherProfile
import com.example.data.WordDocxExportHelper
import com.example.data.toLessonNote
import com.example.ui.components.GeometryFigureCanvas
import com.example.ui.components.GeometrySketcherDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LessonNotesScreen(
    notes: List<LessonNote>,
    profile: TeacherProfile?,
    isProActive: Boolean,
    pendingTemplate: StarterNoteTemplate?,
    onConsumePendingTemplate: () -> Unit,
    pendingAiNote: LessonNote? = null,
    onConsumePendingAiNote: () -> Unit = {},
    onOpenAiGenerator: () -> Unit = {},
    onSaveNote: (LessonNote, () -> Unit) -> Unit,
    onImportTemplates: (List<StarterNoteTemplate>) -> Unit,
    onDeleteNote: (String) -> Unit,
    onRequirePro: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var notesSectionTab by remember { mutableIntStateOf(0) } // 0 = Notes & Templates, 1 = Launch Situations
    var selectedLevelFilter by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var editingNote by remember { mutableStateOf<LessonNote?>(null) }
    var previewingNote by remember { mutableStateOf<LessonNote?>(null) }

    val teacherName = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"
    val schoolName = profile?.schoolName?.ifBlank { "متوسطة نموذجية" } ?: "متوسطة نموذجية"

    if (pendingTemplate != null && editingNote == null) {
        editingNote = pendingTemplate.toLessonNote()
        onConsumePendingTemplate()
    }

    if (pendingAiNote != null && editingNote == null) {
        editingNote = pendingAiNote
        onConsumePendingAiNote()
    }

    if (editingNote != null) {
        LessonNoteEditorScreen(
            initialNote = editingNote!!,
            profile = profile,
            onBack = { editingNote = null },
            onSave = { updated ->
                onSaveNote(updated) { editingNote = null }
            }
        )
        return
    }

    if (previewingNote != null) {
        LessonNotePreviewScreen(
            note = previewingNote!!,
            profile = profile,
            onBack = { previewingNote = null },
            onEdit = {
                val target = previewingNote
                previewingNote = null
                editingNote = target
            },
            onSaveCopy = if (previewingNote!!.id.isBlank()) {
                {
                    onSaveNote(previewingNote!!) { previewingNote = null }
                }
            } else null,
            onExportPdf = {
                if (isProActive) {
                    PdfExportHelper.exportAndShareLessonNote(context, previewingNote!!, profile)
                        .onFailure { onMessage("تعذر تصدير ملف PDF: ${it.localizedMessage}") }
                } else {
                    onMessage("تصدير PDF الاحترافي متاح لمشتركي OstoraDz Pro")
                    onRequirePro()
                }
            },
            onExportWord = {
                if (isProActive) {
                    WordDocxExportHelper.exportAndShareLessonNoteDocx(context, previewingNote!!, profile)
                        .onFailure { onMessage("تعذر تصدير ملف Word: ${it.localizedMessage}") }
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
                            shape = SegmentedButtonDefaults.itemShape(0, 3)
                        ) {
                            Text("المذكرات", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
                        }
                        SegmentedButton(
                            selected = notesSectionTab == 1,
                            onClick = { notesSectionTab = 1 },
                            shape = SegmentedButtonDefaults.itemShape(1, 3)
                        ) {
                            Text("الوضعيات", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
                        }
                        SegmentedButton(
                            selected = notesSectionTab == 2,
                            onClick = { notesSectionTab = 2 },
                            shape = SegmentedButtonDefaults.itemShape(2, 3)
                        ) {
                            Text("ملخصات المراجعة", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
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
                        onExportPdf = {
                            if (isProActive) {
                                PdfExportHelper.exportAndShareLessonNote(context, note, profile)
                                    .onFailure { onMessage("تعذر تصدير PDF: ${it.localizedMessage}") }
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
            onClick = { editingNote = LessonNote() },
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
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onPreview) {
                        Icon(Icons.Rounded.Visibility, contentDescription = stringResource(R.string.action_preview))
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.action_edit))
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
    profile: TeacherProfile?,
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
    var durationText by remember { mutableStateOf(initialNote.durationMinutes.toString()) }
    var targetCompetency by remember { mutableStateOf(initialNote.targetCompetency) }
    var warmUpStage by remember { mutableStateOf(initialNote.warmUpStage) }
    var discoveryStage by remember { mutableStateOf(initialNote.discoveryStage) }
    var summaryStage by remember { mutableStateOf(initialNote.summaryStage) }
    var applicationStage by remember { mutableStateOf(initialNote.applicationStage) }
    var pedagogicalNotes by remember { mutableStateOf(initialNote.pedagogicalNotes) }
    var activeFieldKey by remember { mutableStateOf("discovery") }

    val activeFieldLabel = when (activeFieldKey) {
        "competency" -> "الكفاءة المستهدفة"
        "warmup" -> "التهيئة والانطلاق"
        "discovery" -> "الوضعية التعلمية"
        "summary" -> "الحوصلة / المعرفة"
        "application" -> "استثمار وتطبيق"
        else -> "ملاحظات بيداغوجية"
    }

    fun insertSymbolIntoActiveField(symbol: String) {
        when (activeFieldKey) {
            "competency" -> targetCompetency += symbol
            "warmup" -> warmUpStage += symbol
            "discovery" -> discoveryStage += symbol
            "summary" -> summaryStage += symbol
            "application" -> applicationStage += symbol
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
                                    durationMinutes = (durationText.toLongOrNull() ?: 60L).coerceIn(15L, 240L),
                                    targetCompetency = targetCompetency,
                                    warmUpStage = warmUpStage,
                                    discoveryStage = discoveryStage,
                                    summaryStage = summaryStage,
                                    applicationStage = applicationStage,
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
            OutlinedTextField(
                value = durationText,
                onValueChange = { durationText = it.filter(Char::isDigit).take(3) },
                label = { Text("المدة الزمنية (بالدقائق)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = targetCompetency,
                onValueChange = { targetCompetency = it },
                label = { Text("الكفاءة المستهدفة") },
                minLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) activeFieldKey = "competency" }
            )
            OutlinedTextField(
                value = warmUpStage,
                onValueChange = { warmUpStage = it },
                label = { Text("1) التهيئة ووضعية الانطلاق") },
                minLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) activeFieldKey = "warmup" }
            )
            OutlinedTextField(
                value = discoveryStage,
                onValueChange = { discoveryStage = it },
                label = { Text("2) الوضعية التعلمية والبناء") },
                minLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) activeFieldKey = "discovery" }
            )
            OutlinedTextField(
                value = summaryStage,
                onValueChange = { summaryStage = it },
                label = { Text("3) الحوصلة / المعرفة") },
                minLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) activeFieldKey = "summary" }
            )
            OutlinedTextField(
                value = applicationStage,
                onValueChange = { applicationStage = it },
                label = { Text("4) استثمار وتطبيق") },
                minLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) activeFieldKey = "application" }
            )
            OutlinedTextField(
                value = pedagogicalNotes,
                onValueChange = { pedagogicalNotes = it },
                label = { Text("ملاحظات بيداغوجية") },
                minLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) activeFieldKey = "notes" }
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LessonNotePreviewScreen(
    note: LessonNote,
    profile: TeacherProfile?,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onSaveCopy: (() -> Unit)? = null,
    onExportPdf: () -> Unit,
    onExportWord: () -> Unit
) {
    BackHandler(onBack = onBack)
    val teacherName = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("معاينة المذكرة البيداغوجية", maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Official Paper Card (الجيل الثاني)
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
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
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "الأستاذ(ة): $teacherName",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "المتوسطة: ${profile?.schoolName?.ifBlank { "متوسطة نموذجية" } ?: "متوسطة نموذجية"}  •  مديرية التربية: ${profile?.wilaya?.ifBlank { "الجزائر" } ?: "الجزائر"}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "السنة الدراسية: ${profile?.academicYear?.ifBlank { "2026 / 2027" } ?: "2026 / 2027"}  •  النموذج: ${NoteTemplateStyle.fromCode(note.templateStyle).arabicLabel}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    HorizontalDivider()

                    Text(
                        text = note.resourceTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${MathLevel.fromCode(note.level).arabicLabel} • ${AcademicTerm.fromCode(note.term).arabicLabel} • ${note.domain} • ${note.durationMinutes} د",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = note.sequenceTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    PreviewSection("الكفاءة المستهدفة", note.targetCompetency)
                    PreviewSection("1) التهيئة ووضعية الانطلاق", note.warmUpStage)
                    PreviewSection("2) الوضعية التعلمية والبناء", note.discoveryStage)
                    PreviewSection("3) الحوصلة / المعرفة", note.summaryStage)
                    PreviewSection("4) استثمار وتطبيق", note.applicationStage)
                    PreviewSection("ملاحظات وتوجيهات بيداغوجية", note.pedagogicalNotes)

                    HorizontalDivider()

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "إعداد وإمضاء الأستاذ(ة): $teacherName   |   ختم المدير   |   ملاحظة المفتش",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewSection(title: String, body: String) {
    if (body.isBlank()) return
    val figures = remember(body) { GeometryFigureParser.extractFigures(body) }
    val cleanBody = remember(body) { GeometryFigureParser.stripFigureTokens(body) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Surface(
            shape = RoundedCornerShape(8.dp),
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
