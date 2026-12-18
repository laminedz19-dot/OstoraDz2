package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Architecture
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AcademicTerm
import com.example.data.AssessmentDoc
import com.example.data.AssessmentType
import com.example.data.CustomExercise
import com.example.data.DigitalExerciseBankCatalog
import com.example.data.ExerciseBankDomain
import com.example.data.ExerciseBankSource
import com.example.data.ExerciseDifficulty
import com.example.data.GeometryFigureParser
import com.example.data.MathLevel
import com.example.data.UnifiedBankExercise
import com.example.ui.components.GeometryFigureCanvas
import com.example.ui.components.MathText

fun LazyListScope.digitalExerciseBankItems(
    unifiedList: List<UnifiedBankExercise>,
    selectedDomain: ExerciseBankDomain?,
    selectedLevel: MathLevel?,
    selectedSource: ExerciseBankSource,
    selectedDifficulty: ExerciseDifficulty?,
    searchQuery: String,
    selectedIdsForBuild: Set<String>,
    onSelectDomain: (ExerciseBankDomain?) -> Unit,
    onSelectLevel: (MathLevel?) -> Unit,
    onSelectSource: (ExerciseBankSource) -> Unit,
    onSelectDifficulty: (ExerciseDifficulty?) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleSelectForBuild: (String) -> Unit,
    onClearSelection: () -> Unit,
    onBuildAssessmentFromSelected: (AssessmentDoc) -> Unit,
    onAddCustomExercise: () -> Unit,
    onEditCustomExercise: (CustomExercise) -> Unit,
    onDeleteCustomExercise: (String) -> Unit,
    onCloneToCustomBank: (UnifiedBankExercise) -> Unit,
    onNotify: (String) -> Unit
) {
    val countByDomain = ExerciseBankDomain.entries.associateWith { dom ->
        unifiedList.count { it.domain == dom }
    }
    val filtered = DigitalExerciseBankCatalog.filterExercises(
        all = unifiedList,
        selectedDomain = selectedDomain,
        selectedLevel = selectedLevel,
        selectedSource = selectedSource,
        selectedDifficulty = selectedDifficulty,
        searchQuery = searchQuery
    )
    val selectedExercises = unifiedList.filter { it.id in selectedIdsForBuild }
    val selectedPointsSum = selectedExercises.sumOf { it.item.points.coerceIn(1L, 20L) }

    // Hero header & Quick Search
    item {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("digital_bank_header_card")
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
                            text = "بنك التمارين الرقمي (${unifiedList.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "مصنّف حسب الميدان: أعداد • هندسة • دوال ومعطيات",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    Button(
                        onClick = onAddCustomExercise,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("add_custom_exercise_btn")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("تمرين جديد")
                    }
                }

                // Quick search box
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("بحث سريع: PGCD، طالس، جذور، دالة…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "بحث") },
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
                        .testTag("digital_bank_search_input")
                )

                // Quick keyword chips
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(DigitalExerciseBankCatalog.quickSearchKeywords) { kw ->
                        SuggestionChip(
                            onClick = {
                                onSearchQueryChange(if (searchQuery.equals(kw, ignoreCase = true)) "" else kw)
                            },
                            label = { Text(kw, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("bank_kw_$kw")
                        )
                    }
                }
            }
        }
    }

    // 3 Domain Category Cards (Numbers / Geometry / Functions & Data)
    item {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("digital_bank_domain_cards"),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DomainCategoryCard(
                domain = ExerciseBankDomain.NUMBERS,
                count = countByDomain[ExerciseBankDomain.NUMBERS] ?: 0,
                icon = Icons.Rounded.Calculate,
                selected = selectedDomain == ExerciseBankDomain.NUMBERS,
                onClick = {
                    onSelectDomain(
                        if (selectedDomain == ExerciseBankDomain.NUMBERS) null else ExerciseBankDomain.NUMBERS
                    )
                },
                modifier = Modifier.weight(1f)
            )
            DomainCategoryCard(
                domain = ExerciseBankDomain.GEOMETRY,
                count = countByDomain[ExerciseBankDomain.GEOMETRY] ?: 0,
                icon = Icons.Rounded.Architecture,
                selected = selectedDomain == ExerciseBankDomain.GEOMETRY,
                onClick = {
                    onSelectDomain(
                        if (selectedDomain == ExerciseBankDomain.GEOMETRY) null else ExerciseBankDomain.GEOMETRY
                    )
                },
                modifier = Modifier.weight(1f)
            )
            DomainCategoryCard(
                domain = ExerciseBankDomain.FUNCTIONS,
                count = countByDomain[ExerciseBankDomain.FUNCTIONS] ?: 0,
                icon = Icons.Rounded.ShowChart,
                selected = selectedDomain == ExerciseBankDomain.FUNCTIONS,
                onClick = {
                    onSelectDomain(
                        if (selectedDomain == ExerciseBankDomain.FUNCTIONS) null else ExerciseBankDomain.FUNCTIONS
                    )
                },
                modifier = Modifier.weight(1f)
            )
        }
    }

    // Filters: Source, Level, Difficulty
    item {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ExerciseBankSource.entries) { src ->
                    FilterChip(
                        selected = selectedSource == src,
                        onClick = { onSelectSource(src) },
                        label = { Text(src.arabicLabel, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("bank_source_${src.name}")
                    )
                }
                item {
                    FilterChip(
                        selected = selectedLevel == null,
                        onClick = { onSelectLevel(null) },
                        label = { Text("كل المستويات", style = MaterialTheme.typography.labelSmall) }
                    )
                }
                items(MathLevel.entries) { lvl ->
                    FilterChip(
                        selected = selectedLevel == lvl,
                        onClick = { onSelectLevel(if (selectedLevel == lvl) null else lvl) },
                        label = { Text(lvl.shortLabel, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("bank_level_${lvl.code}")
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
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
                            onClick = {
                                onSelectDifficulty(if (selectedDifficulty == diff) null else diff)
                            },
                            label = { Text(diff.arabicLabel, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${filtered.size} نتيجة",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }

    // Active multi-select test builder bar
    item {
        AnimatedVisibility(visible = selectedExercises.isNotEmpty()) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bank_selection_bar")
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
                            text = "تم تحديد ${selectedExercises.size} تمارين • المجموع: $selectedPointsSum ن",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        IconButton(onClick = onClearSelection) {
                            Icon(Icons.Rounded.Close, contentDescription = "إلغاء التحديد")
                        }
                    }
                    Button(
                        onClick = {
                            val targetLevel = selectedLevel ?: selectedExercises.first().level
                            val targetTerm = selectedExercises.first().term
                            onBuildAssessmentFromSelected(
                                AssessmentDoc(
                                    title = "سلسلة / فرض مصحّح (${targetLevel.shortLabel})",
                                    docType = AssessmentType.TEST.code,
                                    level = targetLevel.code,
                                    term = targetTerm.code,
                                    durationLabel = "1 ساعة",
                                    totalPoints = selectedPointsSum.coerceIn(1L, 40L),
                                    exercises = selectedExercises.take(12).mapIndexed { i, ex ->
                                        ex.item.copy(title = "التمرين ${i + 1}: ${ex.title}")
                                    }
                                )
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("build_test_from_bank_btn")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("تجميع المحدد في فرض أو اختبار مصحّح")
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
                        imageVector = Icons.Rounded.MenuBook,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = "لا توجد تمارين مطابقة للبحث الحالي",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "جرّب كلمة مفتاحية أخرى أو بدّل الميدان والمستوى، أو أضف تمريناً مخصصاً جديداً.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = {
                            onSelectDomain(null)
                            onSelectLevel(null)
                            onSelectSource(ExerciseBankSource.ALL)
                            onSelectDifficulty(null)
                            onSearchQueryChange("")
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("إعادة ضبط البحث والتصفية")
                    }
                }
            }
        }
    } else {
        items(filtered, key = { it.id }) { ex ->
            val isSelected = ex.id in selectedIdsForBuild
            UnifiedBankExerciseCard(
                exercise = ex,
                isSelected = isSelected,
                onToggleSelect = { onToggleSelectForBuild(ex.id) },
                onEditCustom = { ex.customSource?.let(onEditCustomExercise) },
                onDeleteCustom = { ex.customSource?.let { onDeleteCustomExercise(it.id) } },
                onCloneToCustom = { onCloneToCustomBank(ex) },
                onNotify = onNotify
            )
        }
    }
}

@Composable
private fun DomainCategoryCard(
    domain: ExerciseBankDomain,
    count: Int,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        tonalElevation = if (selected) 4.dp else 1.dp,
        modifier = modifier
            .heightIn(min = 84.dp)
            .clickable(onClick = onClick)
            .testTag("bank_domain_card_${domain.code}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = domain.fullLabel,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = domain.shortLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$count تمرين",
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnifiedBankExerciseCard(
    exercise: UnifiedBankExercise,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onEditCustom: () -> Unit,
    onDeleteCustom: () -> Unit,
    onCloneToCustom: () -> Unit,
    onNotify: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var showSolution by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.48f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleSelect)
            .testTag("bank_ex_card_${exercise.id}")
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
                            text = "${exercise.domain.fullLabel} • ${exercise.topicTag}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "${exercise.item.points} ن",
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
                        text = exercise.level.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (exercise.isCustom) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Text(
                        text = if (exercise.isCustom) "مخصص" else "بنك المنهاج",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (exercise.isCustom) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = exercise.difficulty.arabicLabel,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
                if (exercise.item.solution.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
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
                                text = "مصحّح",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }
            }

            val figures = remember(exercise.item.statement) {
                GeometryFigureParser.extractFigures(exercise.item.statement)
            }
            val cleanStatement = remember(exercise.item.statement) {
                GeometryFigureParser.stripFigureTokens(exercise.item.statement)
            }
            if (cleanStatement.isNotBlank()) {
                MathText(
                    text = cleanStatement,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = if (showSolution) Int.MAX_VALUE else 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
            figures.take(1).forEach { fig ->
                GeometryFigureCanvas(
                    spec = fig,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(145.dp)
                )
            }

            AnimatedVisibility(visible = showSolution && exercise.item.solution.isNotBlank()) {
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
                            text = exercise.item.solution,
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
                if (exercise.item.solution.isNotBlank()) {
                    OutlinedButton(
                        onClick = { showSolution = !showSolution },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = if (showSolution) "إخفاء الحل" else "الحل النموذجي",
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
                    IconButton(
                        onClick = {
                            val textToCopy = buildString {
                                appendLine("${exercise.title} (${exercise.item.points} ن)")
                                appendLine(cleanStatement)
                                if (showSolution && exercise.item.solution.isNotBlank()) {
                                    appendLine("\nالتصحيح النموذجي:")
                                    append(exercise.item.solution)
                                }
                            }.trim()
                            clipboard.setText(AnnotatedString(textToCopy))
                            onNotify("تم نسخ التمرين إلى الحافظة")
                        }
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "نسخ التمرين")
                    }
                    if (exercise.isCustom) {
                        IconButton(onClick = onEditCustom) {
                            Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.action_edit))
                        }
                        IconButton(onClick = onDeleteCustom) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    } else {
                        IconButton(onClick = onCloneToCustom) {
                            Icon(
                                Icons.Rounded.BookmarkAdd,
                                contentDescription = "حفظ نسخة في تماريني المخصصة",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}
