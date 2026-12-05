package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AcademicTerm
import com.example.data.AlgerianCurriculumCatalog
import com.example.data.AssessmentType
import com.example.data.MathLevel
import com.example.data.NoteTemplateStyle
import com.example.data.TeacherProfile
import com.example.ui.AiGenerationState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiAssistantDialog(
    initialMode: Int = 0, // 0 = LessonNote, 1 = Assessment
    profile: TeacherProfile?,
    aiState: AiGenerationState,
    onDismiss: () -> Unit,
    onResetAiState: () -> Unit,
    onGenerateLessonNote: (MathLevel, AcademicTerm, String, String, NoteTemplateStyle) -> Unit,
    onGenerateAssessment: (MathLevel, AcademicTerm, AssessmentType, String) -> Unit
) {
    var mode by remember(initialMode) { mutableIntStateOf(initialMode) }
    var selectedLevel by remember { mutableStateOf(MathLevel.AM4) }
    var selectedTerm by remember { mutableStateOf(AcademicTerm.T1) }
    var selectedDomain by remember { mutableStateOf(AlgerianCurriculumCatalog.domains.first()) }
    var selectedStyle by remember { mutableStateOf(NoteTemplateStyle.STANDARD) }
    var selectedAssessmentType by remember { mutableStateOf(AssessmentType.TEST) }
    var topicInput by remember { mutableStateOf("") }

    val teacherName = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"
    val isLoading = aiState is AiGenerationState.Loading

    val quickSuggestions = remember(mode, selectedLevel) {
        if (mode == 0) {
            when (selectedLevel) {
                MathLevel.AM4 -> listOf(
                    "حل جملة معادلتين من الدرجة الأولى بمجهولين",
                    "المتطابقات الشهيرة والنشر والتحليل",
                    "الأشعة في معلم متعامد ومتجانس"
                )
                MathLevel.AM3 -> listOf(
                    "خاصية الدائرة المحيطة بالمثلث القائم",
                    "المستقيمات الخاصة في مثلث",
                    "حل متراجحة من الدرجة الأولى بمجهول واحد"
                )
                MathLevel.AM2 -> listOf(
                    "إنشاء منصف زاوية ومحور قطعة مستقيم",
                    "متوازي الأضلاع وخواصه المميزة",
                    "النسبة المئوية والتناسبية والمقياس"
                )
                MathLevel.AM1 -> listOf(
                    "القسمة الإقليدية وقواعد قابلية القسمة",
                    "مساحة ومحيط المستطيل والمثلث القائم والقرص",
                    "الزوايا وتصنيفها وإنشاؤها بالمنقلة"
                )
            }
        } else {
            when (selectedLevel) {
                MathLevel.AM4 -> listOf(
                    "PGCD + الجذور التربيعية + خاصية طالس",
                    "النشر والتحليل + المعادلات + النسب المثلثية",
                    "الدوال الخطية والتآلفية + جملة معادلتين + الأشعة"
                )
                MathLevel.AM3 -> listOf(
                    "الأعداد الناطقة + خاصية فيثاغورس + قوى 10",
                    "الحساب الحرفي + المساويات والمتباينات + الانسحاب"
                )
                MathLevel.AM2 -> listOf(
                    "سلسلة عمليات + الكسور + التناظر المركزي",
                    "الأعداد النسبية + المعادلات البسيطة + الزوايا"
                )
                MathLevel.AM1 -> listOf(
                    "الأعداد العشرية + التوازي والتعامد + الدائرة",
                    "الكسور + القسمة الإقليدية + المساحات والمحيطات"
                )
            }
        }
    }

    Dialog(
        onDismissRequest = {
            if (!isLoading) {
                onResetAiState()
                onDismiss()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .testTag("ai_assistant_dialog")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "المساعد البيداغوجي الذكي",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "يُدمج تلقائياً باسم الأستاذ(ة): $teacherName",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            if (!isLoading) {
                                onResetAiState()
                                onDismiss()
                            }
                        },
                        enabled = !isLoading
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "إغلاق")
                    }
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = mode == 0,
                        onClick = { mode = 0 },
                        enabled = !isLoading,
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) {
                        Text("توليد مذكرة جيل ثانٍ")
                    }
                    SegmentedButton(
                        selected = mode == 1,
                        onClick = { mode = 1 },
                        enabled = !isLoading,
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) {
                        Text("توليد فرض / اختبار")
                    }
                }

                Text("المستوى والفصل", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MathLevel.entries.forEach { lvl ->
                        FilterChip(
                            selected = selectedLevel == lvl,
                            onClick = { selectedLevel = lvl },
                            enabled = !isLoading,
                            label = { Text(lvl.shortLabel) }
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AcademicTerm.entries.forEach { t ->
                        FilterChip(
                            selected = selectedTerm == t,
                            onClick = { selectedTerm = t },
                            enabled = !isLoading,
                            label = { Text(t.arabicLabel) }
                        )
                    }
                }

                if (mode == 0) {
                    Text("الميدان ونموذج المذكرة", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AlgerianCurriculumCatalog.domains.forEach { dom ->
                            FilterChip(
                                selected = selectedDomain == dom,
                                onClick = { selectedDomain = dom },
                                enabled = !isLoading,
                                label = { Text(dom, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NoteTemplateStyle.entries.forEach { st ->
                            FilterChip(
                                selected = selectedStyle == st,
                                onClick = { selectedStyle = st },
                                enabled = !isLoading,
                                label = { Text(st.arabicLabel, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                } else {
                    Text("نوع التقييم", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AssessmentType.entries.forEach { type ->
                            FilterChip(
                                selected = selectedAssessmentType == type,
                                onClick = { selectedAssessmentType = type },
                                enabled = !isLoading,
                                label = { Text(type.arabicLabel, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = topicInput,
                    onValueChange = { topicInput = it },
                    enabled = !isLoading,
                    label = {
                        Text(
                            if (mode == 0) "عنوان الدرس أو المورد المعرفي *"
                            else "المحاور والدروس المدرجة في الفرض / الاختبار *"
                        )
                    },
                    placeholder = {
                        Text(
                            if (mode == 0) "مثال: حل جملة معادلتين من الدرجة الأولى"
                            else "مثال: PGCD، الجذور التربيعية، خاصية طالس"
                        )
                    },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_topic_input")
                )

                Text(
                    text = "اقتراحات سريعة:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    quickSuggestions.forEach { suggestion ->
                        SuggestionChip(
                            onClick = { if (!isLoading) topicInput = suggestion },
                            label = { Text(suggestion, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                if (aiState is AiGenerationState.Loading) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                            Column {
                                Text(
                                    text = "جاري صياغة الوثيقة البيداغوجية بالذكاء الاصطناعي…",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = if (aiState.streamedChars > 0) {
                                        "تم توليد ${aiState.streamedChars} حرفاً وفق منهاج الجيل الثاني"
                                    } else {
                                        "يرجى الانتظار بضع ثوانٍ…"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }

                if (aiState is AiGenerationState.Error) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = aiState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        val clean = topicInput.trim()
                        if (clean.isNotEmpty()) {
                            if (mode == 0) {
                                onGenerateLessonNote(
                                    selectedLevel,
                                    selectedTerm,
                                    selectedDomain,
                                    clean,
                                    selectedStyle
                                )
                            } else {
                                onGenerateAssessment(
                                    selectedLevel,
                                    selectedTerm,
                                    selectedAssessmentType,
                                    clean
                                )
                            }
                        }
                    },
                    enabled = !isLoading && topicInput.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("ai_generate_submit_button")
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (mode == 0) "توليد المذكرة الآن" else "توليد الموضوع والتصحيح الآن",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
