package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AlgerianCurriculumCatalog
import com.example.data.AssessmentDoc
import com.example.data.AssessmentType
import com.example.data.LessonNote
import com.example.data.MathLevel
import com.example.data.PedagogicalLog
import com.example.data.SchoolDay
import com.example.data.StarterNoteTemplate
import com.example.data.StudentGrade
import com.example.data.SubscriptionPlan
import com.example.data.SubscriptionStatus
import com.example.data.TeacherProfile
import com.example.data.TimetableSlot
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberGoldLight
import com.example.ui.theme.EmeraldDeep
import java.util.Calendar
import java.util.Locale

@Composable
fun DashboardScreen(
    profile: TeacherProfile?,
    isAdmin: Boolean,
    notes: List<LessonNote>,
    assessments: List<AssessmentDoc>,
    logs: List<PedagogicalLog>,
    grades: List<StudentGrade> = emptyList(),
    timetableSlots: List<TimetableSlot> = emptyList(),
    attendanceCount: Int = 0,
    isDarkTheme: Boolean = false,
    pendingTasksCount: Int = 0,
    onToggleDarkTheme: () -> Unit = {},
    onOpenReminders: () -> Unit = {},
    onOpenMisconceptions: () -> Unit = {},
    onOpenProfile: () -> Unit,
    onOpenSubscription: () -> Unit,
    onOpenAiAssistant: (Int) -> Unit = {},
    onOpenScanner: () -> Unit = {},
    onNavigateToNotes: () -> Unit,
    onNavigateToExams: () -> Unit,
    onNavigateToBem: () -> Unit = {},
    onNavigateToPedagogy: (Int) -> Unit,
    onLogSlotToDaily: (TimetableSlot) -> Unit = {},
    onStartFromTemplate: (StarterNoteTemplate) -> Unit
) {
    val totalCurriculum = AlgerianCurriculumCatalog.allResourcesCount().coerceAtLeast(1)
    val completedCount = profile?.completedResources?.size ?: 0
    val progressPercent = ((completedCount * 100) / totalCurriculum).coerceIn(0, 100)
    val tenureDone = profile?.tenureChecklist?.size ?: 0
    val tenureTotal = AlgerianCurriculumCatalog.tenureChecklistItems.size
    val subStatus = if (isAdmin) {
        SubscriptionStatus.ACTIVE
    } else {
        SubscriptionStatus.fromCode(profile?.subscriptionStatus.orEmpty())
    }
    val subPlan = SubscriptionPlan.fromCode(profile?.subscriptionPlan.orEmpty())
    val todayDay = remember {
        SchoolDay.fromCalendarDayOfWeek(Calendar.getInstance().get(Calendar.DAY_OF_WEEK))
    }
    val todaySlots = remember(timetableSlots, todayDay) {
        timetableSlots.filter { it.dayOfWeek == todayDay.index }.sortedBy { it.startTime }
    }
    val overallClassAverage = remember(grades) {
        if (grades.isEmpty()) null else grades.map { it.computeTermAverage() }.average()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("dashboard_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Editorial Hero Header Banner
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(186.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_math_studio_1795791917134),
                        contentDescription = stringResource(R.string.cd_hero_banner),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        EmeraldDeep.copy(alpha = 0.94f),
                                        EmeraldDeep.copy(alpha = 0.78f),
                                        EmeraldDeep.copy(alpha = 0.35f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_ostoradz_emblem),
                                    contentDescription = stringResource(R.string.cd_app_logo),
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "OstoraDz",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "السنة الدراسية ${profile?.academicYear?.ifBlank { "2026 / 2027" } ?: "2026 / 2027"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AmberGoldLight
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (subStatus == SubscriptionStatus.ACTIVE) {
                                        AmberGold.copy(alpha = 0.92f)
                                    } else {
                                        Color.White.copy(alpha = 0.2f)
                                    },
                                    modifier = Modifier
                                        .clickable(onClick = onOpenSubscription)
                                        .testTag("dashboard_pro_badge")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (subStatus == SubscriptionStatus.ACTIVE) {
                                                Icons.Rounded.Verified
                                            } else {
                                                Icons.Rounded.WorkspacePremium
                                            },
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = when {
                                                isAdmin -> "المشرف"
                                                subStatus == SubscriptionStatus.ACTIVE -> "PRO"
                                                subStatus == SubscriptionStatus.PENDING -> "قيد المراجعة"
                                                else -> "ترقية Pro"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color.White.copy(alpha = 0.18f),
                                    modifier = Modifier
                                        .clickable(onClick = onOpenProfile)
                                        .testTag("open_profile_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = stringResource(R.string.nav_profile),
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(R.string.nav_profile),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }

                        Column {
                            Text(
                                text = "أهلاً بك، ${profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"}",
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${profile?.schoolName?.ifBlank { "متوسطة نموذجية" } ?: "متوسطة نموذجية"} • ${profile?.wilaya?.ifBlank { "الجزائر" } ?: "الجزائر"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Quick Utility Strip: Dark Mode & Smart Reminders
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clickable(onClick = onToggleDarkTheme)
                        .testTag("dashboard_theme_toggle_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = stringResource(R.string.cd_toggle_theme),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isDarkTheme) "الوضع النهاري" else "الوضع الليلي",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .weight(1.25f)
                        .heightIn(min = 48.dp)
                        .clickable(onClick = onOpenReminders)
                        .testTag("dashboard_reminders_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = stringResource(R.string.cd_reminders),
                            tint = AmberGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (pendingTasksCount > 0) "التنبيهات والمهام ($pendingTasksCount)" else "التنبيهات والمهام",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Pedagogical KPI Bento Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                KpiMiniCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Description,
                    value = "${notes.size}",
                    label = "مذكرة محفوظة",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = onNavigateToNotes
                )
                KpiMiniCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.FactCheck,
                    value = "${assessments.size}",
                    label = "فرض واختبار",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = onNavigateToExams
                )
                KpiMiniCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Timeline,
                    value = "$progressPercent%",
                    label = "التدرج السنوي",
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    onClick = { onNavigateToPedagogy(0) }
                )
            }
        }

        // AI Pedagogical Assistant Hero CTA
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenAiAssistant(0) }
                    .testTag("dashboard_ai_cta")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    EmeraldDeep,
                                    MaterialTheme.colorScheme.primary
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = AmberGold.copy(alpha = 0.24f),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = AmberGoldLight,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "المساعد البيداغوجي الذكي",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "توليد مذكرات الجيل الثاني وفروض بالحل النموذجي باسمك",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.88f)
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.18f),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onOpenAiAssistant(0) }
                                    .testTag("dashboard_ai_note_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.EditNote,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "توليد مذكرة",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = AmberGold.copy(alpha = 0.9f),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onOpenAiAssistant(1) }
                                    .testTag("dashboard_ai_exam_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.FactCheck,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "توليد فرض/اختبار",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenScanner)
                                .testTag("dashboard_ai_scanner_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    Icons.Rounded.CameraAlt,
                                    contentDescription = null,
                                    tint = AmberGoldLight,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "ماسح الكاميرا: تصوير تمرين من الكتاب أو تصحيح ورقة تلميذ",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        // Today's Timetable & 1-Tap Daily Log Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_today_timetable")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "حصص اليوم (${todayDay.arabicLabel})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        TextButton(onClick = { onNavigateToPedagogy(3) }) {
                            Text("الجدول الكامل")
                        }
                    }
                    if (todaySlots.isEmpty()) {
                        Text(
                            text = "لا توجد حصص مسجلة ليوم ${todayDay.arabicLabel} بعد. أضف جدول توقيتك الأسبوعي للترحيل السريع إلى دفتر النصوص.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        FilledTonalButton(
                            onClick = { onNavigateToPedagogy(3) },
                            modifier = Modifier.testTag("dashboard_setup_timetable_btn")
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("ضبط جدول التوقيت")
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            todaySlots.take(3).forEach { slot ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${slot.startTime} - ${slot.endTime} • ${slot.classGroup}",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = slot.linkedNoteTitle.ifBlank {
                                                    "${MathLevel.fromCode(slot.level).shortLabel} ${if (slot.room.isNotBlank()) "• ${slot.room}" else ""}"
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        FilledTonalButton(
                                            onClick = { onLogSlotToDaily(slot) },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier.testTag("dashboard_log_slot_${slot.id}")
                                        ) {
                                            Icon(
                                                Icons.Rounded.EventAvailable,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text("ترحيل", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Pro Membership, 3-Day Trial & Activation Code Banner Card
        item {
            val effectiveStatus = if (isAdmin) SubscriptionStatus.ACTIVE else (profile?.effectiveStatus() ?: subStatus)
            val isExpired = !isAdmin && (profile?.isSubscriptionExpired() == true)
            val trialDaysLeft = profile?.trialDaysRemaining() ?: 0
            val activeDaysLeft = profile?.activeDaysRemaining()
            val isActiveTrial = !isAdmin && effectiveStatus == SubscriptionStatus.TRIAL && trialDaysLeft > 0
            val isActivePaid = !isAdmin && effectiveStatus == SubscriptionStatus.ACTIVE && !isExpired
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isAdmin || isActivePaid || isActiveTrial) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
                    }
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenSubscription)
                    .testTag("dashboard_subscription_cta")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isAdmin) EmeraldDeep else AmberGold,
                        modifier = Modifier.size(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = when {
                                    isAdmin -> Icons.Rounded.AdminPanelSettings
                                    isActivePaid -> Icons.Rounded.Verified
                                    else -> Icons.Rounded.Payments
                                },
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                isAdmin -> "إدارة اشتراكات ورموز تفعيل OstoraDz Pro"
                                isActivePaid -> {
                                    val daysTag = activeDaysLeft?.let { " • متبقي $it يوم" } ?: ""
                                    "عضوية OstoraDz Pro مفعّلة (${subPlan.arabicTitle})$daysTag"
                                }
                                isExpired -> "انتهت صلاحية الاشتراك • جدّد الآن"
                                isActiveTrial -> "فترة تجريبية مجانية (${TeacherProfile.TRIAL_DAYS} أيام) • متبقي $trialDaysLeft أيام"
                                effectiveStatus == SubscriptionStatus.PENDING -> "طلب الدفع قيد المراجعة"
                                else -> "فعّل اشتراكك برمز فوري أو عبر بريدي موب / CCP"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = when {
                                isAdmin -> "ولّد دفعات رموز التفعيل، واضبط CCP/RIP، وراجع طلبات الأساتذة"
                                isActivePaid -> "تصدير PDF و Word غير محدود للمذكرات والفروض + بطاقة التفعيل"
                                isExpired -> "انقر لإدخال رمز تجديد جديد أو إرسال وصل الدفع"
                                isActiveTrial -> "جميع مزايا Pro وتوليد الذكاء الاصطناعي وتصدير PDF مفتوحة مجاناً"
                                effectiveStatus == SubscriptionStatus.PENDING -> "انقر لمتابعة حالة وصل الدفع الخاص بك أو التفعيل برمز"
                                else -> "تفعيل فوري برمز اشتراك أو عبر بريدي موب و CCP ابتداءً من 1200 دج"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 6 Main Pedagogical Studio Tools
        item {
            SectionTitle(title = "أدوات الأستاذ البيداغوجية", subtitle = "التعليم المتوسط • 1م إلى 4م")
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ToolLaunchCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tool_lesson_maker"),
                        icon = Icons.Rounded.EditNote,
                        title = "صانع المذكرات",
                        subtitle = "مذكرات PDF وشريط رموز رياضية",
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = onNavigateToNotes
                    )
                    ToolLaunchCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tool_exam_maker"),
                        icon = Icons.Rounded.FactCheck,
                        title = "صانع الفروض",
                        subtitle = "نسخة تلميذ + تصحيح نموذجي PDF",
                        accent = MaterialTheme.colorScheme.secondary,
                        onClick = onNavigateToExams
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ToolLaunchCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tool_gradebook"),
                        icon = Icons.Rounded.Assessment,
                        title = "نقطة — تحليل النتائج",
                        subtitle = if (overallClassAverage != null) {
                            "${grades.size} تلميذ • المعدل ${String.format(Locale.US, "%.2f", overallClassAverage)}/20"
                        } else {
                            "استيراد Excel، التقديرات، وتقارير PDF"
                        },
                        accent = MaterialTheme.colorScheme.tertiary,
                        onClick = { onNavigateToPedagogy(2) }
                    )
                    ToolLaunchCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tool_timetable"),
                        icon = Icons.Rounded.CalendarMonth,
                        title = "جدول التوقيت",
                        subtitle = "${timetableSlots.size} حصة • ترحيل فوري لدفتر النصوص",
                        accent = EmeraldDeep,
                        onClick = { onNavigateToPedagogy(3) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ToolLaunchCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tool_bem_bank"),
                        icon = Icons.Rounded.School,
                        title = "حقيبة شهادة BEM",
                        subtitle = "مواضيع 2022–2025 مع الحلول PDF",
                        accent = AmberGold,
                        onClick = onNavigateToBem
                    )
                    ToolLaunchCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tool_tenure_prep"),
                        icon = Icons.Rounded.WorkspacePremium,
                        title = "قسم المقبلين على الترسيم",
                        subtitle = "جاهزية الملف: $tenureDone / $tenureTotal • PDF رسمي",
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = { onNavigateToPedagogy(5) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ToolLaunchCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tool_attendance"),
                        icon = Icons.Rounded.HowToReg,
                        title = "الغيابات والمشاركة",
                        subtitle = if (attendanceCount > 0) "$attendanceCount سجل • ترحيل للتقويم المستمر" else "متابعة الحضور وحساب التقويم المستمر",
                        accent = EmeraldDeep,
                        onClick = { onNavigateToPedagogy(4) }
                    )
                    ToolLaunchCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tool_camera_scanner"),
                        icon = Icons.Rounded.CameraAlt,
                        title = "ماسح التمارين بالكاميرا",
                        subtitle = "استخراج من الكتاب أو تصحيح ورقة تلميذ",
                        accent = AmberGold,
                        onClick = onOpenScanner
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ToolLaunchCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tool_misconceptions_bank"),
                        icon = Icons.Rounded.Psychology,
                        title = "بنك الأخطاء الشائعة",
                        subtitle = "تشخيص 1م–4م وأوراق المعالجة الفورية",
                        accent = MaterialTheme.colorScheme.secondary,
                        onClick = onOpenMisconceptions
                    )
                    ToolLaunchCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tool_statistics_lab"),
                        icon = Icons.Rounded.BarChart,
                        title = "مختبر الإحصاء التفاعلي",
                        subtitle = "أعمدة، قطاعات، مضلّع وإدراج بالتمارين",
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = { onNavigateToPedagogy(6) }
                    )
                }
            }
        }

        // Annual Progression Overview Bar
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigateToPedagogy(0) }
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "تقدّم التدرج السنوي الشامل",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "$completedCount من $totalCurriculum مورد",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { (completedCount.toFloat() / totalCurriculum.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }
        }

        // Ready-to-use Curriculum Note Templates Carousel
        item {
            SectionTitle(title = "نماذج مذكرات جاهزة للتعديل", subtitle = "ابدأ بنقرة واحدة")
            Spacer(Modifier.height(10.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(AlgerianCurriculumCatalog.starterNoteTemplates, key = { it.id }) { template ->
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .width(248.dp)
                            .clickable { onStartFromTemplate(template) }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = template.badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = template.resourceTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = template.sequenceTitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Recent Teacher Documents
        if (notes.isNotEmpty() || assessments.isNotEmpty()) {
            item {
                SectionTitle(title = "أحدث وثائقك المحفوظة", subtitle = "مزامنة سحابية فورية")
            }
            items(notes.take(3), key = { "dash_note_${it.id}" }) { note ->
                RecentDocRow(
                    icon = Icons.Rounded.MenuBook,
                    title = note.resourceTitle,
                    subtitle = "${MathLevel.fromCode(note.level).shortLabel} • ${note.domain}",
                    badge = "مذكرة",
                    onClick = onNavigateToNotes
                )
            }
            items(assessments.take(2), key = { "dash_exam_${it.id}" }) { exam ->
                RecentDocRow(
                    icon = Icons.Rounded.Badge,
                    title = exam.title,
                    subtitle = "${MathLevel.fromCode(exam.level).shortLabel} • ${exam.exercises.size} تمارين (${exam.totalPoints} ن)",
                    badge = AssessmentType.fromCode(exam.docType).arabicLabel,
                    onClick = onNavigateToExams
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun KpiMiniCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    value: String,
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ToolLaunchCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .height(136.dp)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accent.copy(alpha = 0.14f),
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RecentDocRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badge: String,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}
