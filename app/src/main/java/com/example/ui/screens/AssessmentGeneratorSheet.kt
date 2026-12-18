package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AcademicTerm
import com.example.data.AssessmentDoc
import com.example.data.AssessmentGeneratorHelper
import com.example.data.AssessmentType
import com.example.data.CustomExercise
import com.example.data.ExerciseDifficulty
import com.example.data.MathLevel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AssessmentGeneratorSheet(
    customExercises: List<CustomExercise>,
    onDismiss: () -> Unit,
    onGenerated: (AssessmentDoc) -> Unit,
    onOpenAiGenerator: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var level by remember { mutableStateOf(MathLevel.AM4) }
    var term by remember { mutableStateOf(AcademicTerm.T1) }
    var docType by remember { mutableStateOf(AssessmentType.TEST) }
    var exerciseCount by remember { mutableIntStateOf(3) }
    var includeIntegration by remember { mutableStateOf(true) }
    var includeCustom by remember { mutableStateOf(true) }
    var includeBank by remember { mutableStateOf(true) }
    var preferredDiff by remember { mutableStateOf<ExerciseDifficulty?>(null) }
    var titleOverride by remember { mutableStateOf("") }
    var shuffleSeed by remember { mutableIntStateOf(0) }

    val customCountForLevel = remember(customExercises, level) {
        customExercises.count { it.level == level.code }
    }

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
                text = "مولّد الفروض والاختبارات المصححة",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "يجمّع التمارين مع الحل النموذجي ويوازن سلّم التنقيط تلقائياً إلى 20 نقطة.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text("المستوى الدراسي", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MathLevel.entries.forEach { lvl ->
                    FilterChip(
                        selected = level == lvl,
                        onClick = { level = lvl },
                        label = { Text(lvl.shortLabel) },
                        modifier = Modifier.testTag("gen_level_${lvl.code}")
                    )
                }
            }

            Text("الفصل الدراسي ونوع الموضوع", style = MaterialTheme.typography.labelLarge)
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
                AssessmentType.entries.forEach { type ->
                    FilterChip(
                        selected = docType == type,
                        onClick = {
                            docType = type
                            includeIntegration = (type == AssessmentType.EXAM || type == AssessmentType.TEST)
                            exerciseCount = if (type == AssessmentType.EXAM) 4 else 3
                        },
                        label = { Text(type.arabicLabel) }
                    )
                }
            }

            Text("عدد التمارين (شاملة الوضعية عند التفعيل)", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(2, 3, 4, 5).forEach { count ->
                    FilterChip(
                        selected = exerciseCount == count,
                        onClick = { exerciseCount = count },
                        label = { Text("$count تمارين") }
                    )
                }
            }

            Text("أولوية الصعوبة", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = preferredDiff == null,
                    onClick = { preferredDiff = null },
                    label = { Text("متوازن") }
                )
                ExerciseDifficulty.entries.forEach { diff ->
                    FilterChip(
                        selected = preferredDiff == diff,
                        onClick = { preferredDiff = diff },
                        label = { Text(diff.arabicLabel) }
                    )
                }
            }

            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("دمج تماريني المخصصة", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "متوفر $customCountForLevel تمرين مخصص لهذا المستوى",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = includeCustom, onCheckedChange = { includeCustom = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("الاستعانة ببنك المنهاج الجاهز", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(checked = includeBank, onCheckedChange = { includeBank = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("تضمين وضعية إدماجية مع شبكة التقويم", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(checked = includeIntegration, onCheckedChange = { includeIntegration = it })
                    }
                }
            }

            OutlinedTextField(
                value = titleOverride,
                onValueChange = { titleOverride = it.take(160) },
                label = { Text("عنوان مخصص (اختياري)") },
                placeholder = { Text("مثال: الفرض المحروس الثاني — الجذور وطالس") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = { shuffleSeed += 1 },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 50.dp)
                        .testTag("gen_shuffle_btn")
                ) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = "تنويع التمارين", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("تشكيلة أخرى")
                }
                Button(
                    onClick = {
                        val doc = AssessmentGeneratorHelper.generateCorrectedAssessment(
                            config = AssessmentGeneratorHelper.GenerationConfig(
                                level = level,
                                term = term,
                                docType = docType,
                                exerciseCount = exerciseCount,
                                includeIntegrationSituation = includeIntegration,
                                includeCustomExercises = includeCustom,
                                includeBuiltInBank = includeBank,
                                preferredDifficulty = preferredDiff,
                                titleOverride = titleOverride
                            ),
                            customExercises = customExercises,
                            seed = shuffleSeed
                        )
                        onGenerated(doc)
                    },
                    enabled = includeCustom || includeBank,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("gen_build_corrected_btn")
                ) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("توليد موضوع مصحّح")
                }
            }

            FilledTonalButton(
                onClick = {
                    onDismiss()
                    onOpenAiGenerator()
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(bottom = 20.dp)
                    .testTag("gen_delegate_ai_btn")
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("أو توليد أسئلة جديدة كلياً بالذكاء الاصطناعي")
            }
        }
    }
}
