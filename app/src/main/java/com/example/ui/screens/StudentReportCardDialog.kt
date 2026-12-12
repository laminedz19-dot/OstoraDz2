package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AcademicTerm
import com.example.data.AttendanceRecord
import com.example.data.GradeCsvHelper
import com.example.data.MathLevel
import com.example.data.StudentGrade
import com.example.data.TeacherProfile
import com.example.data.WordDocxExportHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StudentReportCardDialog(
    grade: StudentGrade,
    attendance: AttendanceRecord?,
    profile: TeacherProfile?,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val avg = grade.computeTermAverage()
    val termLabel = AcademicTerm.fromCode(grade.term).arabicLabel
    val levelLabel = MathLevel.fromCode(grade.level).arabicLabel
    val teacherName = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"
    val schoolName = profile?.schoolName?.ifBlank { "المتوسطة" } ?: "المتوسطة"

    var mode by remember { mutableIntStateOf(0) } // 0 = Follow-up Card, 1 = Parent Summons
    var noteText by remember {
        mutableStateOf(
            grade.observation.ifBlank { GradeCsvHelper.generateAutoObservation(avg, grade.continuousEval) }
        )
    }
    val defaultDate = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var appointmentDate by remember { mutableStateOf("$defaultDate — الساعة 10:00 صباحاً") }
    var summonsReason by remember {
        mutableStateOf(
            if (avg < 10.0) {
                "مناقشة تراجع نتائج التلميذ(ة) في مادة الرياضيات (المعدل ${String.format(Locale.US, "%.2f", avg)}/20) وبرمجة خطة دعم ومعالجة بيداغوجية."
            } else {
                "متابعة المستوى الدراسي والمواظبة في مادة الرياضيات وتنسيق المرافقة التربوية."
            }
        )
    }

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
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = grade.studentName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "القسم ${grade.classGroup} • $levelLabel • $termLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "إغلاق")
                    }
                }

                // Academic & Attendance summary pill
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "المعدل الفصلي: ${String.format(Locale.US, "%.2f", avg)} / 20",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "تقويم: ${grade.continuousEval}  •  فرض: ${grade.testScore}  •  اختبار: ${grade.examScore}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (attendance != null) {
                            Text(
                                text = "الغيابات: ${attendance.absencesCount}  •  التأخرات: ${attendance.latesCount}  •  المشاركة: ${attendance.participationPoints}/20",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = mode == 0,
                        onClick = { mode = 0 },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) {
                        Text("بطاقة المتابعة الفردية")
                    }
                    SegmentedButton(
                        selected = mode == 1,
                        onClick = { mode = 1 },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) {
                        Text("استدعاء ولي الأمر")
                    }
                }

                if (mode == 0) {
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text("ملاحظة أستاذ الرياضيات لولي الأمر") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                WordDocxExportHelper.exportAndShareStudentReportCardDocx(
                                    context = context,
                                    grade = grade,
                                    attendance = attendance,
                                    teacherNote = noteText,
                                    profile = profile
                                ).onFailure { onMessage("تعذر تصدير البطاقة: ${it.localizedMessage}") }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_student_card_word_btn")
                        ) {
                            Icon(Icons.Rounded.Article, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("بطاقة Word")
                        }
                        FilledTonalButton(
                            onClick = {
                                val msg = buildString {
                                    appendLine("📘 بطاقة متابعة التلميذ(ة) — مادة الرياضيات")
                                    appendLine("المؤسسة: $schoolName | الأستاذ(ة): $teacherName")
                                    appendLine("التلميذ(ة): ${grade.studentName} (${grade.classGroup} - $termLabel)")
                                    appendLine("• التقويم المستمر: ${grade.continuousEval}/20")
                                    appendLine("• الفرض المحروس: ${grade.testScore}/20")
                                    appendLine("• الاختبار الفصلي: ${grade.examScore}/20")
                                    appendLine("★ المعدل الفصلي: ${String.format(Locale.US, "%.2f", avg)}/20")
                                    if (attendance != null) {
                                        appendLine("• الغيابات: ${attendance.absencesCount} | التأخرات: ${attendance.latesCount}")
                                    }
                                    appendLine("📝 الملاحظة التربوية: $noteText")
                                }
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "بطاقة متابعة ${grade.studentName}")
                                    putExtra(Intent.EXTRA_TEXT, msg)
                                }
                                context.startActivity(
                                    Intent.createChooser(intent, "مشاركة بطاقة المتابعة (واتساب / رسالة)")
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("share_student_card_text_btn")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("مشاركة واتساب")
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = appointmentDate,
                        onValueChange = { appointmentDate = it },
                        label = { Text("تاريخ وساعة المقابلة") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = summonsReason,
                        onValueChange = { summonsReason = it },
                        label = { Text("موضوع الاستدعاء وسبب المقابلة") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                WordDocxExportHelper.exportAndShareParentSummonsDocx(
                                    context = context,
                                    studentName = grade.studentName,
                                    classGroup = grade.classGroup,
                                    reason = summonsReason,
                                    appointmentDate = appointmentDate,
                                    profile = profile
                                ).onFailure { onMessage("تعذر تصدير الاستدعاء: ${it.localizedMessage}") }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_parent_summons_word_btn")
                        ) {
                            Icon(Icons.Rounded.MailOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("استدعاء Word")
                        }
                        OutlinedButton(
                            onClick = {
                                val msg = buildString {
                                    appendLine("📩 استدعاء ولي أمر التلميذ(ة)")
                                    appendLine("المؤسسة: $schoolName")
                                    appendLine("السيد(ة) ولي أمر التلميذ(ة): ${grade.studentName} (القسم ${grade.classGroup})")
                                    appendLine("ندعوكم للحضور يوم: $appointmentDate لمقابلة أستاذ مادة الرياضيات ($teacherName).")
                                    appendLine("الموضوع: $summonsReason")
                                }
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "استدعاء ولي أمر ${grade.studentName}")
                                    putExtra(Intent.EXTRA_TEXT, msg)
                                }
                                context.startActivity(
                                    Intent.createChooser(intent, "إرسال الاستدعاء لولي الأمر")
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("إرسال نصّي")
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            }
        }
    }
}
