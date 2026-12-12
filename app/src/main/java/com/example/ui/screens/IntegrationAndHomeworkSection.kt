package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.PlaylistAddCheck
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AcademicTerm
import com.example.data.AssessmentDoc
import com.example.data.AssessmentType
import com.example.data.HomeworkExerciseEntry
import com.example.data.IntegrationAndHomeworkCatalog
import com.example.data.IntegrationSituationTemplate
import com.example.data.MathLevel

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.integrationAndHomeworkItems(
    subMode: Int, // 0 = Integration Situations, 1 = Homework Series Builder
    onSelectSubMode: (Int) -> Unit,
    selectedLevel: MathLevel,
    onSelectLevel: (MathLevel) -> Unit,
    selectedSeriesTerm: AcademicTerm,
    onSelectSeriesTerm: (AcademicTerm) -> Unit,
    selectedSeriesType: AssessmentType,
    onSelectSeriesType: (AssessmentType) -> Unit,
    customSeriesTitle: String,
    onCustomSeriesTitleChange: (String) -> Unit,
    selectedExerciseIds: Set<String>,
    onToggleExerciseId: (String) -> Unit,
    onSelectAllForLevel: (List<HomeworkExerciseEntry>) -> Unit,
    onPreviewDoc: (AssessmentDoc) -> Unit,
    onSaveDoc: (AssessmentDoc) -> Unit,
    onExportIntegrationWord: (IntegrationSituationTemplate, Boolean) -> Unit
) {
    item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("integration_homework_submode")
            ) {
                SegmentedButton(
                    selected = subMode == 0,
                    onClick = { onSelectSubMode(0) },
                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                ) {
                    Text("وضعيات إدماجية بشبكة التقويم", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                SegmentedButton(
                    selected = subMode == 1,
                    onClick = { onSelectSubMode(1) },
                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                ) {
                    Text("مولّد سلاسل منزلية", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(MathLevel.entries) { lvl ->
                    FilterChip(
                        selected = selectedLevel == lvl,
                        onClick = { onSelectLevel(lvl) },
                        label = { Text(lvl.arabicLabel) }
                    )
                }
            }
        }
    }

    if (subMode == 0) {
        val situations = IntegrationAndHomeworkCatalog.integrationSituations
            .filter { it.level == selectedLevel }
        items(situations, key = { it.id }) { sit ->
            IntegrationSituationCard(
                situation = sit,
                onPreview = { onPreviewDoc(sit.toAssessmentDoc()) },
                onSave = { onSaveDoc(sit.toAssessmentDoc()) },
                onExportWord = { includeSol -> onExportIntegrationWord(sit, includeSol) }
            )
        }
    } else {
        val levelExercises = IntegrationAndHomeworkCatalog.homeworkExerciseBank
            .filter { it.level == selectedLevel }
        val chosen = levelExercises.filter { it.id in selectedExerciseIds }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.PlaylistAddCheck,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "تجميع سلسلة تمارين منزلية (${selectedLevel.shortLabel})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        FilledTonalButton(
                            onClick = { onSelectAllForLevel(levelExercises) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("تحديد الكل (${levelExercises.size})", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    OutlinedTextField(
                        value = customSeriesTitle,
                        onValueChange = onCustomSeriesTitleChange,
                        label = { Text("عنوان السلسلة (اختياري)") },
                        placeholder = { Text("مثال: سلسلة مراجعة العطلة الشتوية — ${selectedLevel.shortLabel}") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(AssessmentType.HOMEWORK, AssessmentType.SUPPORT_SERIES).forEach { type ->
                            FilterChip(
                                selected = selectedSeriesType == type,
                                onClick = { onSelectSeriesType(type) },
                                label = { Text(type.arabicLabel, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                        AcademicTerm.entries.forEach { t ->
                            FilterChip(
                                selected = selectedSeriesTerm == t,
                                onClick = { onSelectSeriesTerm(t) },
                                label = { Text(t.arabicLabel, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val built = IntegrationAndHomeworkCatalog.buildHomeworkSeries(
                                level = selectedLevel,
                                term = selectedSeriesTerm,
                                seriesTitle = customSeriesTitle,
                                selectedEntries = chosen,
                                docType = selectedSeriesType
                            )
                            onPreviewDoc(built)
                        },
                        enabled = chosen.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("build_homework_series_btn")
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (chosen.isEmpty()) "اختر تمارين من البنك أدناه لتجميع السلسلة"
                            else "معاينة وتصدير السلسلة (${chosen.size} تمارين • ${chosen.sumOf { it.item.points }} ن)",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        items(levelExercises, key = { it.id }) { entry ->
            val checked = entry.id in selectedExerciseIds
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (checked) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExerciseId(entry.id) }
                    .testTag("hw_bank_card_${entry.id}")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { onToggleExerciseId(entry.id) }
                    )
                    Spacer(Modifier.width(6.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "${entry.domain} • ${entry.difficulty.arabicLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = "${entry.item.points} ن",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = entry.item.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = entry.item.statement.replace(Regex("\\[FIG:[^\\]]*]"), "[شكل هندسي مرفق]"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IntegrationSituationCard(
    situation: IntegrationSituationTemplate,
    onPreview: () -> Unit,
    onSave: () -> Unit,
    onExportWord: (Boolean) -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPreview)
            .testTag("integration_card_${situation.id}")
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
                            imageVector = Icons.Rounded.FactCheck,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "وضعية إدماجية • ${situation.level.shortLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Text(
                    text = "شبكة تقويم (8 ن)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = situation.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "المقطع: ${situation.sequenceTitle}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = situation.contextStatement.replace(Regex("\\[FIG:[^\\]]*]"), "[شكل هندسي / تمثيل بياني]"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            // Compact 4-criteria rubric preview box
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
                        text = "معايير شبكة التقويم الرسمية:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    situation.rubric.forEach { crit ->
                        Text(
                            text = "• ${crit.criterionName} (${crit.points}): ${crit.indicator}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                    onClick = onPreview,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("معاينة", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = { onExportWord(true) },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1.1f)
                ) {
                    Icon(Icons.Rounded.Article, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Word بالشبكة", style = MaterialTheme.typography.labelSmall)
                }
                FilledTonalButton(
                    onClick = onSave,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("حفظ", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
