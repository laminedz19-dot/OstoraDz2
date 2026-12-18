package com.example.ui.components

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun LessonStageTimerBar(
    stageDurationsMinutes: List<Long>,
    modifier: Modifier = Modifier
) {
    val safeDurations = remember(stageDurationsMinutes) {
        if (stageDurationsMinutes.size >= 4) stageDurationsMinutes.take(4)
        else listOf(10L, 20L, 15L, 15L)
    }
    val stageNames = remember {
        listOf(
            "1) التهيئة ووضعية الانطلاق",
            "2) الوضعية التعلمية والبناء",
            "3) الحوصلة وإرساء المورد",
            "4) الاستثمار والتقويم"
        )
    }

    var expanded by remember { mutableStateOf(false) }
    var stageIndex by remember { mutableIntStateOf(0) }
    var remainingSeconds by remember(safeDurations, stageIndex) {
        mutableIntStateOf((safeDurations[stageIndex] * 60L).toInt().coerceAtLeast(60))
    }
    var isRunning by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    val totalStageSeconds = (safeDurations[stageIndex] * 60L).toInt().coerceAtLeast(1)

    LaunchedEffect(isRunning, stageIndex) {
        while (isRunning) {
            delay(1000L)
            if (remainingSeconds > 1) {
                remainingSeconds -= 1
            } else {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                runCatching {
                    val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 65)
                    tg.startTone(ToneGenerator.TONE_PROP_BEEP, 220)
                }
                if (stageIndex < 3) {
                    stageIndex += 1
                    remainingSeconds = (safeDurations[stageIndex] * 60L).toInt().coerceAtLeast(60)
                } else {
                    remainingSeconds = 0
                    isRunning = false
                }
            }
        }
    }

    val mins = remainingSeconds / 60
    val secs = remainingSeconds % 60
    val timeLabel = String.format(Locale.US, "%02d:%02d", mins, secs)
    val progress = ((totalStageSeconds - remainingSeconds).toFloat() / totalStageSeconds.toFloat()).coerceIn(0f, 1f)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("lesson_stage_timer_card")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "مؤقت الحصة الذكي (${stageNames[stageIndex]})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = if (isRunning) "قيد التشغيل • المتبقي $timeLabel" else "المتبقي $timeLabel (${safeDurations[stageIndex]} د)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "طي المؤقت" else "توسيع المؤقت"
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = timeLabel,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    if (stageIndex > 0) {
                                        stageIndex -= 1
                                        remainingSeconds = (safeDurations[stageIndex] * 60L).toInt().coerceAtLeast(60)
                                    }
                                },
                                enabled = stageIndex > 0
                            ) {
                                Icon(Icons.Rounded.SkipPrevious, contentDescription = "المرحلة السابقة")
                            }
                            FilledTonalIconButton(
                                onClick = { isRunning = !isRunning },
                                modifier = Modifier.testTag("lesson_timer_play_pause")
                            ) {
                                Icon(
                                    imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isRunning) "إيقاف مؤقت" else "تشغيل المؤقت"
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (stageIndex < 3) {
                                        stageIndex += 1
                                        remainingSeconds = (safeDurations[stageIndex] * 60L).toInt().coerceAtLeast(60)
                                    }
                                },
                                enabled = stageIndex < 3
                            ) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = "المرحلة التالية")
                            }
                            IconButton(
                                onClick = {
                                    isRunning = false
                                    remainingSeconds = (safeDurations[stageIndex] * 60L).toInt().coerceAtLeast(60)
                                }
                            ) {
                                Icon(Icons.Rounded.RestartAlt, contentDescription = "إعادة ضبط المرحلة")
                            }
                        }
                    }
                }
            }
        }
    }
}
