package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Architecture
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AcademicTerm
import com.example.data.AlgerianCurriculumCatalog
import com.example.data.AssessmentDoc
import com.example.data.AssessmentType
import com.example.data.CustomExercise
import com.example.data.ExerciseDifficulty
import com.example.data.GeometryFigureParser
import com.example.data.MathLevel
import com.example.ui.components.GeometryFigureCanvas
import com.example.ui.components.GeometrySketcherDialog
import com.example.ui.components.MathSymbolToolbar
import com.example.ui.components.MathText

fun LazyListScope.customExercisesBankItems(
    customExercises: List<CustomExercise>,
    selectedLevel: MathLevel?,
    selectedDomain: String?,
    selectedDifficulty: ExerciseDifficulty?,
    searchQuery: String,
    selectedIdsForBuild: Set<String>,
    onSelectLevel: (MathLevel?) -> Unit,
    onSelectDomain: (String?) -> Unit,
    onSelectDifficulty: (ExerciseDifficulty?) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleSelectForBuild: (String) -> Unit,
    onClearSelection: () -> Unit,
    onBuildAssessmentFromSelected: (AssessmentDoc) -> Unit,
    onAddExercise: () -> Unit,
    onEditExercise: (CustomExercise) -> Unit,
    onDeleteExercise: (String) -> Unit
) {
    val countByLevel = MathLevel.entries.associateWith { lvl ->
        customExercises.count { it.level == lvl.code }
    }
    val filtered = customExercises.filter { ex ->
        val matchesLevel = selectedLevel == null || ex.level == selectedLevel.code
        val matchesDomain = selectedDomain == null || ex.domain == selectedDomain
        val matchesDiff = selectedDifficulty == null || ex.difficulty == selectedDifficulty.code
        val q = searchQuery.trim()
        val matchesSearch = q.isBlank() ||
            ex.title.contains(q, ignoreCase = true) ||
            ex.statement.contains(q, ignoreCase = true) ||
            ex.domain.contains(q, ignoreCase = true)
        matchesLevel && matchesDomain && matchesDiff && matchesSearch
    }
    val selectedList = customExercises.filter { it.id in selectedIdsForBuild }
    val selectedPointsSum = selectedList.sumOf { it.points.coerceIn(1L, 20L) }

    item {
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "بنك تماريني المخصصة (${customExercises.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "أضف تمارينك المصححة لكل مستوى وأعد توظيفها في الفروض والاختبارات بنقرة واحدة",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    Button(
                        onClick = onAddExercise,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("add_custom_exercise_btn")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("إضافة تمرين")
                    }
                }

                // Level pills with counts
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedLevel == null,
                            onClick = { onSelectLevel(null) },
                            label = { Text("الكل (${customExercises.size})") },
                            modifier = Modifier.testTag("custom_ex_filter_level_all")
                        )
                    }
                    items(MathLevel.entries) { lvl ->
                        FilterChip(
                            selected = selectedLevel == lvl,
                            onClick = { onSelectLevel(if (selectedLevel == lvl) null else lvl) },
                            label = { Text("${lvl.shortLabel} (${countByLevel[lvl] ?: 0})") },
                            modifier = Modifier.testTag("custom_ex_filter_level_${lvl.code}")
                        )
                    }
                }
            }
        }
    }

    item {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("ابحث في تمارينك بالعنوان أو الميدان أو النص…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = if (searchQuery.isNotBlank()) {
                {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "مسح البحث")
                    }
                }
            } else null,
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("custom_ex_search_input")
        )
    }

    item {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val domains = remember { AlgerianCurriculumCatalog.domains + listOf("وضعية إدماجية") }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = selectedDomain == null,
                        onClick = { onSelectDomain(null) },
                        label = { Text("كل الميادين", style = MaterialTheme.typography.labelSmall) }
                    )
                }
                items(domains) { dom ->
                    FilterChip(
                        selected = selectedDomain == dom,
                        onClick = { onSelectDomain(if (selectedDomain == dom) null else dom) },
                        label = { Text(dom, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = selectedDifficulty == null,
                        onClick = { onSelectDifficulty(null) },
                        label = { Text("كل الصعوبات", style = MaterialTheme.typography.labelSmall) }
                    )
                }
                items(ExerciseDifficulty.entries) { diff ->
                    FilterChip(
                        selected = selectedDifficulty == diff,
                        onClick = { onSelectDifficulty(if (selectedDifficulty == diff) null else diff) },
                        label = { Text(diff.arabicLabel, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }
    }

    // Active multi-select builder bar
    item {
        AnimatedVisibility(visible = selectedList.isNotEmpty()) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_ex_selection_bar")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "تم تحديد ${selectedList.size} تمارين • مجموع التنقيط: $selectedPointsSum ن",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        IconButton(onClick = onClearSelection) {
                            Icon(Icons.Rounded.Close, contentDescription = "إلغاء التحديد")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val targetLevel = selectedLevel
                                    ?: MathLevel.fromCode(selectedList.first().level)
                                val targetTerm = AcademicTerm.fromCode(selectedList.first().term)
                                onBuildAssessmentFromSelected(
                                    AssessmentDoc(
                                        title = "فرض محروس مخصص (${targetLevel.shortLabel})",
                                        docType = AssessmentType.TEST.code,
                                        level = targetLevel.code,
                                        term = targetTerm.code,
                                        durationLabel = "1 ساعة",
                                        totalPoints = selectedPointsSum.coerceIn(1L, 40L),
                                        exercises = selectedList.take(12).mapIndexed { i, ex ->
                                            ex.toExerciseItem().copy(
                                                title = ex.title.ifBlank { "التمرين ${i + 1}" }
                                            )
                                        }
                                    )
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("build_test_from_custom_btn")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("إنشاء فرض/اختبار من المحدد")
                        }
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
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LibraryBooks,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = if (customExercises.isEmpty()) {
                            "بنك تمارينك المخصصة فارغ حالياً"
                        } else {
                            "لا توجد تمارين مطابقة للبحث أو التصفية"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "أضف تمارين مخصصة مع التصحيح النموذجي لكل مستوى (1م إلى 4م) لتوليد فروضك واختباراتك بسرعة واحترافية.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onAddExercise,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("إضافة أول تمرين مخصص")
                    }
                }
            }
        }
    } else {
        items(filtered, key = { it.id }) { ex ->
            val isSelected = ex.id in selectedIdsForBuild
            CustomExerciseCard(
                exercise = ex,
                isSelected = isSelected,
                onToggleSelect = { onToggleSelectForBuild(ex.id) },
                onEdit = { onEditExercise(ex) },
                onDelete = { onDeleteExercise(ex.id) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomExerciseCard(
    exercise: CustomExercise,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val diff = ExerciseDifficulty.fromCode(exercise.difficulty)
    val level = MathLevel.fromCode(exercise.level)
    val term = AcademicTerm.fromCode(exercise.term)
    var expandedSolution by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = if (isSelected) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary)
        } else null,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleSelect)
            .testTag("custom_ex_card_${exercise.id}")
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
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = if (isSelected) "محدد" else "تحديد التمرين",
                        tint = if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = exercise.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${exercise.domain} • ${term.arabicLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "${exercise.points} ن",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                ) {
                    Text(
                        text = level.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = diff.arabicLabel,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
                if (exercise.solution.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = "مع الحل النموذجي",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }
            }

            val figures = remember(exercise.statement) { GeometryFigureParser.extractFigures(exercise.statement) }
            val cleanStatement = remember(exercise.statement) { GeometryFigureParser.stripFigureTokens(exercise.statement) }
            if (cleanStatement.isNotBlank()) {
                MathText(
                    text = cleanStatement,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
            figures.take(1).forEach { fig ->
                GeometryFigureCanvas(
                    spec = fig,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                )
            }

            if (expandedSolution && exercise.solution.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "التصحيح النموذجي:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(4.dp))
                        MathText(
                            text = exercise.solution,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (exercise.solution.isNotBlank()) {
                    OutlinedButton(
                        onClick = { expandedSolution = !expandedSolution },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = if (expandedSolution) "إخفاء الحل" else "عرض الحل",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                } else {
                    Text(
                        text = "بدون حل مرفق",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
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
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomExerciseEditorSheet(
    initialExercise: CustomExercise,
    onDismiss: () -> Unit,
    onSave: (CustomExercise) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var level by remember { mutableStateOf(MathLevel.fromCode(initialExercise.level)) }
    var term by remember { mutableStateOf(AcademicTerm.fromCode(initialExercise.term)) }
    var domain by remember { mutableStateOf(initialExercise.domain.ifBlank { "أنشطة عددية" }) }
    var difficulty by remember { mutableStateOf(ExerciseDifficulty.fromCode(initialExercise.difficulty)) }
    var title by remember { mutableStateOf(initialExercise.title) }
    var pointsText by remember { mutableStateOf(initialExercise.points.coerceIn(1L, 20L).toString()) }
    var statement by remember { mutableStateOf(initialExercise.statement) }
    var solution by remember { mutableStateOf(initialExercise.solution) }
    var activeIsSolution by remember { mutableStateOf(false) }
    var showGeometryDialog by remember { mutableStateOf(false) }

    val domains = remember { AlgerianCurriculumCatalog.domains + listOf("وضعية إدماجية") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initialExercise.id.isBlank()) "إضافة تمرين مخصص جديد" else "تعديل التمرين المخصص",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Text("المستوى الدراسي", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MathLevel.entries.forEach { lvl ->
                    FilterChip(
                        selected = level == lvl,
                        onClick = { level = lvl },
                        label = { Text(lvl.shortLabel) }
                    )
                }
            }

            Text("الفصل ومستوى الصعوبة", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AcademicTerm.entries.forEach { tr ->
                    FilterChip(
                        selected = term == tr,
                        onClick = { term = tr },
                        label = { Text(tr.arabicLabel) }
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExerciseDifficulty.entries.forEach { d ->
                    FilterChip(
                        selected = difficulty == d,
                        onClick = { difficulty = d },
                        label = { Text(d.arabicLabel) }
                    )
                }
            }

            Text("الميدان", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                domains.forEach { dom ->
                    FilterChip(
                        selected = domain == dom,
                        onClick = { domain = dom },
                        label = { Text(dom, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = { Text("عنوان التمرين *") },
                    placeholder = { Text("مثال: حساب PGCD والكسور") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(2.2f)
                        .testTag("custom_ex_title_input")
                )
                OutlinedTextField(
                    value = pointsText,
                    onValueChange = { raw -> pointsText = raw.filter(Char::isDigit).take(2) },
                    label = { Text("النقاط") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(0.9f)
                        .testTag("custom_ex_points_input")
                )
            }

            MathSymbolToolbar(
                activeFieldLabel = if (activeIsSolution) "التصحيح النموذجي" else "نص التمرين",
                onInsertSymbol = { sym ->
                    if (activeIsSolution) {
                        solution += sym
                    } else {
                        statement += sym
                    }
                }
            )

            OutlinedTextField(
                value = statement,
                onValueChange = { statement = it.take(4000) },
                label = { Text("نص التمرين *") },
                minLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) activeIsSolution = false }
                    .testTag("custom_ex_statement_input")
            )

            FilledTonalButton(
                onClick = { showGeometryDialog = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.Architecture, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("إدراج شكل هندسي في نص التمرين")
            }

            OutlinedTextField(
                value = solution,
                onValueChange = { solution = it.take(4000) },
                label = { Text("التصحيح النموذجي وسلّم التنقيط") },
                minLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) activeIsSolution = true }
                    .testTag("custom_ex_solution_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        val pts = (pointsText.toLongOrNull() ?: 4L).coerceIn(1L, 20L)
                        onSave(
                            initialExercise.copy(
                                level = level.code,
                                term = term.code,
                                domain = domain,
                                difficulty = difficulty.code,
                                title = title.trim(),
                                points = pts,
                                statement = statement.trim(),
                                solution = solution.trim()
                            )
                        )
                    },
                    enabled = title.isNotBlank() && statement.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.4f)
                        .heightIn(min = 48.dp)
                        .testTag("save_custom_exercise_btn")
                ) {
                    Text("حفظ في بنك تماريني")
                }
            }
        }
    }

    if (showGeometryDialog) {
        GeometrySketcherDialog(
            onDismiss = { showGeometryDialog = false },
            onInsertFigureToken = { token ->
                val prefix = if (statement.isBlank()) "" else "$statement\n"
                statement = "$prefix$token"
                showGeometryDialog = false
            }
        )
    }
}
