package com.example.ui.screens

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AssessmentDoc
import com.example.data.AttendanceRecord
import com.example.data.MathStepSolver
import com.example.data.RevisionAndTenureCatalog
import com.example.data.StudentGrade
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun ClassroomToolkitTab(
    attendanceRecords: List<AttendanceRecord>,
    grades: List<StudentGrade>,
    onAwardParticipation: (AttendanceRecord) -> Unit,
    onCreateAssessmentWithChart: (AssessmentDoc) -> Unit = {},
    onMessage: (String) -> Unit
) {
    var toolMode by remember { mutableIntStateOf(0) } // 0 = Seating & Picker, 1 = Timer, 2 = Math Solver, 3 = Statistics Lab

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("classroom_toolkit_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("toolkit_mode_switcher")
            ) {
                SegmentedButton(
                    selected = toolMode == 0,
                    onClick = { toolMode = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 4)
                ) {
                    Text("القرعة", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
                }
                SegmentedButton(
                    selected = toolMode == 1,
                    onClick = { toolMode = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 4)
                ) {
                    Text("المؤقّت", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
                }
                SegmentedButton(
                    selected = toolMode == 2,
                    onClick = { toolMode = 2 },
                    shape = SegmentedButtonDefaults.itemShape(2, 4)
                ) {
                    Text("الحاسبة", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
                }
                SegmentedButton(
                    selected = toolMode == 3,
                    onClick = { toolMode = 3 },
                    shape = SegmentedButtonDefaults.itemShape(3, 4)
                ) {
                    Text("الإحصاء", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        when (toolMode) {
            0 -> item {
                SeatingAndBoardPickerSection(
                    attendanceRecords = attendanceRecords,
                    grades = grades,
                    onAwardParticipation = onAwardParticipation,
                    onMessage = onMessage
                )
            }
            1 -> item {
                ClassroomTimerSection(onMessage = onMessage)
            }
            2 -> item {
                MathStepSolverSection()
            }
            else -> item {
                StatisticsLabSection(
                    onCreateAssessmentWithChart = onCreateAssessmentWithChart,
                    onMessage = onMessage
                )
            }
        }
    }
}

@Composable
private fun SeatingAndBoardPickerSection(
    attendanceRecords: List<AttendanceRecord>,
    grades: List<StudentGrade>,
    onAwardParticipation: (AttendanceRecord) -> Unit,
    onMessage: (String) -> Unit
) {
    val allClasses = remember(attendanceRecords, grades) {
        (attendanceRecords.map { it.classGroup } + grades.map { it.classGroup })
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }
    var selectedClass by remember(allClasses) { mutableStateOf(allClasses.firstOrNull().orEmpty()) }

    val baseStudents = remember(selectedClass, attendanceRecords, grades) {
        if (selectedClass.isBlank()) emptyList()
        else {
            val fromAtt = attendanceRecords.filter { it.classGroup == selectedClass }.map { it.studentName }
            val fromGrades = grades.filter { it.classGroup == selectedClass }.map { it.studentName }
            (fromAtt + fromGrades).distinct()
        }
    }

    var seatOrder by remember(selectedClass, baseStudents) { mutableStateOf(baseStudents) }
    var calledStudents by remember(selectedClass) { mutableStateOf(setOf<String>()) }
    var pickedStudent by remember(selectedClass) { mutableStateOf<String?>(null) }
    var swapIndexA by remember(selectedClass) { mutableStateOf<Int?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (allClasses.isEmpty()) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Casino,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = "أضف تلاميذ في دفتر التنقيط أو الغيابات أولاً",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "بمجرد وجود تلاميذ في أي فوج، سيظهر هنا مخطط طاولات القسم وقرعة السبورة الذكية تلقائياً.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
            return
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(allClasses) { cls ->
                FilterChip(
                    selected = selectedClass == cls,
                    onClick = { selectedClass = cls },
                    label = { Text("القسم $cls") }
                )
            }
        }

        // Smart Board Picker Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Casino, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "قرعة السبورة الذكية (دون تكرار)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "${calledStudents.size} / ${seatOrder.size}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (pickedStudent != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "التلميذ(ة) المختار للسبورة:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = pickedStudent!!,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            val matchedAtt = attendanceRecords.firstOrNull {
                                it.classGroup == selectedClass && it.studentName.equals(pickedStudent, ignoreCase = true)
                            }
                            if (matchedAtt != null) {
                                FilledTonalButton(
                                    onClick = {
                                        onAwardParticipation(
                                            matchedAtt.copy(
                                                participationPoints = (matchedAtt.participationPoints + 1L).coerceAtMost(20L)
                                            )
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("award_board_point_btn")
                                ) {
                                    Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("منح +1 نقطة مشاركة (${matchedAtt.participationPoints}/20)")
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val remaining = seatOrder.filter { it !in calledStudents }
                            val pool = if (remaining.isEmpty()) {
                                calledStudents = emptySet()
                                seatOrder
                            } else remaining
                            val chosen = pool.randomOrNull()
                            if (chosen != null) {
                                pickedStudent = chosen
                                calledStudents = calledStudents + chosen
                            }
                        },
                        enabled = seatOrder.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1.4f)
                            .testTag("pick_random_student_btn")
                    ) {
                        Icon(Icons.Rounded.Casino, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("اختيار تلميذ للسبورة", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            calledStudents = emptySet()
                            pickedStudent = null
                            onMessage("تم تصفير قائمة الدور للقسم $selectedClass")
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(0.8f)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("تصفير", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        // Classroom Desk Seating Chart
        Card(
            shape = RoundedCornerShape(20.dp),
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "مخطط جلوس القسم ($selectedClass)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (swapIndexA != null) "اختر مقعداً آخر لتبديل المكان" else "اضغط على مقعدين لتبديل أماكن التلاميذ",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            seatOrder = seatOrder.shuffled()
                            swapIndexA = null
                        },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("توزيع عشوائي", style = MaterialTheme.typography.labelSmall)
                    }
                }

                // Board Banner
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "السبّورة ومكتب الأستاذ",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }

                // Paired desks (2 seats per desk, 2 desks per row where space allows -> pairs per row)
                val rows = seatOrder.chunked(2)
                rows.forEachIndexed { rowIdx, pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEachIndexed { colIdx, student ->
                            val globalIdx = rowIdx * 2 + colIdx
                            val isSelectedSwap = swapIndexA == globalIdx
                            val isPicked = pickedStudent == student
                            val isCalled = student in calledStudents

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = when {
                                    isPicked -> MaterialTheme.colorScheme.primaryContainer
                                    isSelectedSwap -> MaterialTheme.colorScheme.tertiaryContainer
                                    isCalled -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .then(
                                        if (isSelectedSwap || isPicked) {
                                            Modifier.border(
                                                1.5.dp,
                                                MaterialTheme.colorScheme.primary,
                                                RoundedCornerShape(12.dp)
                                            )
                                        } else Modifier
                                    )
                                    .clickable {
                                        val first = swapIndexA
                                        if (first == null) {
                                            swapIndexA = globalIdx
                                        } else if (first == globalIdx) {
                                            swapIndexA = null
                                        } else {
                                            val mutable = seatOrder.toMutableList()
                                            val tmp = mutable[first]
                                            mutable[first] = mutable[globalIdx]
                                            mutable[globalIdx] = tmp
                                            seatOrder = mutable
                                            swapIndexA = null
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "طاولة ${rowIdx + 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = student,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (isSelectedSwap) {
                                        Icon(
                                            Icons.Rounded.SwapHoriz,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    } else if (isCalled) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClassroomTimerSection(onMessage: (String) -> Unit) {
    var totalSeconds by remember { mutableIntStateOf(10 * 60) }
    var remainingSeconds by remember { mutableIntStateOf(10 * 60) }
    var isRunning by remember { mutableStateOf(false) }

    LaunchedEffect(isRunning) {
        while (isRunning && remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds -= 1
            if (remainingSeconds == 0) {
                isRunning = false
                onMessage("انتهى الوقت المخصص للنشاط!")
                runCatching {
                    val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85)
                    tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 500)
                }
            }
        }
    }

    val presets = listOf(
        "5 د (تهيئة)" to 5 * 60,
        "10 د (نشاط)" to 10 * 60,
        "15 د (تمرين)" to 15 * 60,
        "45 د (فرض)" to 45 * 60,
        "60 د (حصة)" to 60 * 60
    )

    val progress = if (totalSeconds > 0) remainingSeconds.toFloat() / totalSeconds.toFloat() else 0f
    val minutes = remainingSeconds / 60
    val seconds = remainingSeconds % 60
    val primaryColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Timer, contentDescription = null, tint = primaryColor)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "مؤقّت الحصة والتمارين داخل القسم",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(190.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeW = 14.dp.toPx()
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = strokeW)
                    )
                    drawArc(
                        color = primaryColor,
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = String.format(Locale.US, "%02d:%02d", minutes, seconds),
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Bold,
                        color = primaryColor
                    )
                    Text(
                        text = if (isRunning) "جارٍ العد التنازلي..." else if (remainingSeconds == 0) "انتهى الوقت!" else "متوقف",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                presets.forEach { (label, secs) ->
                    FilterChip(
                        selected = totalSeconds == secs,
                        onClick = {
                            isRunning = false
                            totalSeconds = secs
                            remainingSeconds = secs
                        },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        if (remainingSeconds == 0) remainingSeconds = totalSeconds
                        isRunning = !isRunning
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("timer_play_pause_btn")
                ) {
                    Icon(
                        imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (isRunning) "إيقاف مؤقت" else "ابدأ المؤقّت", fontWeight = FontWeight.Bold)
                }
                FilledTonalButton(
                    onClick = {
                        remainingSeconds += 60
                        if (remainingSeconds > totalSeconds) totalSeconds = remainingSeconds
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(0.7f)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("1 د")
                }
                OutlinedButton(
                    onClick = {
                        isRunning = false
                        remainingSeconds = totalSeconds
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(0.8f)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("إعادة", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MathStepSolverSection() {
    var solverMode by remember { mutableIntStateOf(0) } // 0=PGCD, 1=Sqrt, 2=Linear Eq, 3=Affine, 4=Formulas
    var pgcdA by remember { mutableStateOf("168") }
    var pgcdB by remember { mutableStateOf("120") }
    var sqrtN by remember { mutableStateOf("75") }
    var eqA by remember { mutableStateOf("5") }
    var eqB by remember { mutableStateOf("-3") }
    var eqC by remember { mutableStateOf("2") }
    var eqD by remember { mutableStateOf("9") }
    var afX1 by remember { mutableStateOf("1") }
    var afY1 by remember { mutableStateOf("1") }
    var afX2 by remember { mutableStateOf("3") }
    var afY2 by remember { mutableStateOf("5") }

    val modes = listOf("PGCD إقليدس", "تبسيط √n", "معادلة ax+b=cx+d", "دالة تآلفية", "قوانين 1م–4م")

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            modes.forEachIndexed { idx, label ->
                FilterChip(
                    selected = solverMode == idx,
                    onClick = { solverMode = idx },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        if (solverMode == 4) {
            RevisionAndTenureCatalog.quickFormulas.forEach { card ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = card.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        card.formulas.forEach { f ->
                            Text(text = "• $f", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            return
        }

        val result = when (solverMode) {
            0 -> MathStepSolver.solvePgcdEuclidean(
                pgcdA.toLongOrNull() ?: 0L,
                pgcdB.toLongOrNull() ?: 0L
            )
            1 -> MathStepSolver.simplifySquareRoot(sqrtN.toLongOrNull() ?: -1L)
            2 -> MathStepSolver.solveLinearEquation(
                eqA.replace(',', '.').toDoubleOrNull() ?: 0.0,
                eqB.replace(',', '.').toDoubleOrNull() ?: 0.0,
                eqC.replace(',', '.').toDoubleOrNull() ?: 0.0,
                eqD.replace(',', '.').toDoubleOrNull() ?: 0.0
            )
            else -> MathStepSolver.solveAffineFunction(
                afX1.replace(',', '.').toDoubleOrNull() ?: 0.0,
                afY1.replace(',', '.').toDoubleOrNull() ?: 0.0,
                afX2.replace(',', '.').toDoubleOrNull() ?: 1.0,
                afY2.replace(',', '.').toDoubleOrNull() ?: 1.0
            )
        }

        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Calculate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "حاسبة التصحيح السريع بالخطوات",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                when (solverMode) {
                    0 -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = pgcdA,
                            onValueChange = { pgcdA = it.filter(Char::isDigit).take(8) },
                            label = { Text("العدد الأول (a)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = pgcdB,
                            onValueChange = { pgcdB = it.filter(Char::isDigit).take(8) },
                            label = { Text("العدد الثاني (b)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    1 -> OutlinedTextField(
                        value = sqrtN,
                        onValueChange = { sqrtN = it.filter(Char::isDigit).take(8) },
                        label = { Text("العدد تحت الجذر (n)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    2 -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("الصيغة: a·x + b = c·x + d", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(value = eqA, onValueChange = { eqA = it.take(7) }, label = { Text("a") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = eqB, onValueChange = { eqB = it.take(7) }, label = { Text("b") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = eqC, onValueChange = { eqC = it.take(7) }, label = { Text("c") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = eqD, onValueChange = { eqD = it.take(7) }, label = { Text("d") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                    }
                    else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("الدالة المارة بالنقطتين A(x1; y1) و B(x2; y2)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(value = afX1, onValueChange = { afX1 = it.take(6) }, label = { Text("x1") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = afY1, onValueChange = { afY1 = it.take(6) }, label = { Text("y1") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = afX2, onValueChange = { afX2 = it.take(6) }, label = { Text("x2") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = afY2, onValueChange = { afY2 = it.take(6) }, label = { Text("y2") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = result.finalAnswer,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (result.steps.isNotEmpty()) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                            result.steps.forEachIndexed { idx, step ->
                                Text(
                                    text = "${idx + 1}) $step",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
