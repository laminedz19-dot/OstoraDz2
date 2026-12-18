package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.GradeCsvHelper
import com.example.data.MathLevel
import com.example.data.NoqtaExcelHelper
import com.example.data.NoqtaWeights
import com.example.data.StudentGrade

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoqtaWeightsDialog(
    initialWeights: NoqtaWeights,
    onDismiss: () -> Unit,
    onSave: (NoqtaWeights) -> Unit
) {
    var cw by remember { mutableDoubleStateOf(initialWeights.continuousWeight) }
    var tw by remember { mutableDoubleStateOf(initialWeights.testWeight) }
    var ew by remember { mutableDoubleStateOf(initialWeights.examWeight) }

    val preview = NoqtaWeights(cw, tw, ew)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "تخصيص معاملات حساب المعدل",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "النظام الرسمي لمرحلة التعليم المتوسط هو (1-1-2)، ويمكنك تعديله حسب الحاجة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        NoqtaWeights.OFFICIAL,
                        NoqtaWeights.EQUAL,
                        NoqtaWeights.EXAM_HEAVY,
                        NoqtaWeights.CONTINUOUS_HIGH
                    ).forEach { preset ->
                        FilterChip(
                            selected = cw == preset.continuousWeight && tw == preset.testWeight && ew == preset.examWeight,
                            onClick = {
                                cw = preset.continuousWeight
                                tw = preset.testWeight
                                ew = preset.examWeight
                            },
                            label = { Text(preset.presetLabel()) }
                        )
                    }
                }

                WeightStepperRow("معامل التقويم المستمر", cw, min = 0.0, max = 5.0) { cw = it }
                WeightStepperRow("معامل الفرض المحروس", tw, min = 0.0, max = 5.0) { tw = it }
                WeightStepperRow("معامل الاختبار الفصلي", ew, min = 0.5, max = 6.0) { ew = it }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "الصيغة: ${preview.formulaLabel()}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onSave(preview) },
                        modifier = Modifier.testTag("noqta_save_weights_btn")
                    ) {
                        Text("اعتماد المعاملات")
                    }
                }
            }
        }
    }
}

@Composable
private fun WeightStepperRow(
    label: String,
    value: Double,
    min: Double,
    max: Double,
    onChange: (Double) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = { onChange((value - 0.5).coerceAtLeast(min)) }
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "إنقاص")
            }
            Text(
                text = if (value % 1.0 == 0.0) value.toInt().toString() else String.format(java.util.Locale.US, "%.1f", value),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
            IconButton(
                onClick = { onChange((value + 0.5).coerceAtMost(max)) }
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "زيادة")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoqtaExcelImportDialog(
    defaultClass: String,
    defaultTerm: String,
    onDismiss: () -> Unit,
    onImport: (List<StudentGrade>) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    var classGroup by remember { mutableStateOf(defaultClass) }
    var level by remember { mutableStateOf(MathLevel.AM4.code) }
    var rawText by remember { mutableStateOf("") }
    var fileResult by remember { mutableStateOf<NoqtaExcelHelper.ImportResult?>(null) }

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            NoqtaExcelHelper.importFromUri(
                context = context,
                uri = uri,
                defaultClass = classGroup.ifBlank { "4م1" },
                defaultLevel = level,
                defaultTerm = defaultTerm
            ).onSuccess { res ->
                fileResult = res
                rawText = ""
            }.onFailure {
                onError(it.localizedMessage ?: "تعذر قراءة الملف المختار")
            }
        }
    }

    val parsedFromText = remember(rawText, classGroup, level, defaultTerm) {
        if (rawText.isBlank()) emptyList()
        else GradeCsvHelper.parseCsvText(rawText, classGroup.ifBlank { "4م1" }, level, defaultTerm)
    }

    val effectiveList = fileResult?.grades ?: parsedFromText

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "استيراد ملف الرقمنة (Excel / CSV)",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "يدعم «نقطة» ملفات Excel الحقيقية (.xlsx) المستخرجة من منصة الرقمنة أو ملفات CSV مع كشف تلقائي للأعمدة والأخطاء.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FilledTonalButton(
                    onClick = {
                        openDocLauncher.launch(
                            arrayOf(
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "application/vnd.ms-excel",
                                "text/*",
                                "application/csv",
                                "application/octet-stream"
                            )
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pick_excel_or_csv_btn")
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("اختيار ملف Excel (.xlsx) أو CSV")
                }

                OutlinedTextField(
                    value = classGroup,
                    onValueChange = { classGroup = it },
                    label = { Text("القسم الافتراضي (مثلاً 4م1)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MathLevel.entries.forEach { lvl ->
                        FilterChip(
                            selected = level == lvl.code,
                            onClick = { level = lvl.code },
                            label = { Text(lvl.shortLabel) }
                        )
                    }
                }

                if (fileResult != null) {
                    val res = fileResult!!
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFE6F4EE),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF0E6B4D), modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "تمت قراءة ${res.grades.size} تلميذ (${res.detectedFormat})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF09422F)
                                )
                            }
                            if (res.skippedRows > 0) {
                                Text(
                                    text = "تم تجاوز ${res.skippedRows} صف عناوين أو إجمالي.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF09422F)
                                )
                            }
                            res.warnings.forEach { w ->
                                Text(
                                    text = "• $w",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF8C5A00)
                                )
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = rawText,
                        onValueChange = { rawText = it },
                        label = { Text("أو الصق الأسماء والنقاط مباشرة") },
                        placeholder = { Text("بن علي ياسين, 15, 13.5, 16\nمرابط سارة, 12, 10, 9.5") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("csv_paste_input")
                    )
                }

                if (effectiveList.isNotEmpty() && fileResult == null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "تم التعرّف على ${effectiveList.size} تلميذ جاهز للاستيراد والحفظ السحابي.",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onImport(effectiveList) },
                        enabled = effectiveList.isNotEmpty(),
                        modifier = Modifier.testTag("confirm_excel_import_btn")
                    ) {
                        Text("استيراد (${effectiveList.size})")
                    }
                }
            }
        }
    }
}
