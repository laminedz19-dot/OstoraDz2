package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Security
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WorkspacePremium
import com.example.security.BiometricLockHelper
import com.example.ui.components.SignaturePadDialog
import com.example.ui.components.SignaturePreviewCanvas
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AlgerianCurriculumCatalog
import com.example.data.AppThemeMode
import com.example.data.MathLevel
import com.example.data.SubscriptionPlan
import com.example.data.SubscriptionStatus
import com.example.data.TeacherProfile
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberGoldLight
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    profile: TeacherProfile?,
    isAdmin: Boolean,
    userEmail: String?,
    userPhone: String? = null,
    connectedProviders: List<String> = emptyList(),
    accountCreatedTimestamp: Long? = null,
    notesCount: Int,
    assessmentsCount: Int,
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    pendingTasksCount: Int = 0,
    teacherSignatureData: String = "",
    biometricLockEnabled: Boolean = false,
    onThemeModeChange: (AppThemeMode) -> Unit = {},
    onBiometricLockChange: (Boolean) -> Unit = {},
    onOpenReminders: () -> Unit = {},
    onOpenSubscription: () -> Unit,
    onSaveSignature: (String) -> Unit = {},
    onSave: (String, String, String, String, List<String>) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val canUseBiometric = remember(context) { BiometricLockHelper.canAuthenticate(context) }
    var fullName by remember(profile) { mutableStateOf(profile?.fullName.orEmpty()) }
    var wilaya by remember(profile) { mutableStateOf(profile?.wilaya ?: "الجزائر وسط") }
    var schoolName by remember(profile) { mutableStateOf(profile?.schoolName.orEmpty()) }
    var academicYear by remember(profile) { mutableStateOf(profile?.academicYear ?: "2026 / 2027") }
    var selectedLevels by remember(profile) {
        mutableStateOf(
            profile?.taughtLevels?.ifEmpty { listOf("1AM", "2AM", "3AM", "4AM") }
                ?: listOf("1AM", "2AM", "3AM", "4AM")
        )
    }
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var showSignaturePad by remember { mutableStateOf(false) }

    val totalResources = AlgerianCurriculumCatalog.allResourcesCount().coerceAtLeast(1)
    val completedResources = profile?.completedResources?.size ?: 0
    val progressPercent = ((completedResources * 100) / totalResources).coerceIn(0, 100)
    val primaryContact = userEmail?.takeIf { it.isNotBlank() } ?: userPhone?.takeIf { it.isNotBlank() }
    val joinedDateLabel = remember(accountCreatedTimestamp, profile?.createdAt) {
        val millis = accountCreatedTimestamp?.takeIf { it > 0L } ?: profile?.createdAt?.toDate()?.time
        if (millis != null) {
            SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(millis))
        } else {
            "—"
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("profile_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Dedicated "حسابي" Top Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.AccountCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.nav_profile),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(EmeraldPrimary)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "متصل • جلسة نشطة",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        // Teacher Identity Hero Card
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(EmeraldDeep, EmeraldPrimary)
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_ostoradz_emblem),
                                contentDescription = stringResource(R.string.cd_app_logo),
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = fullName.ifBlank { "أستاذ الرياضيات" },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!primaryContact.isNullOrBlank()) {
                                    Text(
                                        text = primaryContact,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AmberGoldLight,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${schoolName.ifBlank { "متوسطة نموذجية" }} • ${wilaya.ifBlank { "الجزائر" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ProfileStatPill(
                                modifier = Modifier.weight(1f),
                                value = "$notesCount",
                                label = "مذكرة"
                            )
                            ProfileStatPill(
                                modifier = Modifier.weight(1f),
                                value = "$assessmentsCount",
                                label = "فرض واختبار"
                            )
                            ProfileStatPill(
                                modifier = Modifier.weight(1f),
                                value = "$progressPercent%",
                                label = "التدرج"
                            )
                        }
                    }
                }
            }
        }

        // My Account Credentials & Persistent Session Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("my_account_details_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "معلومات حسابي وطريقة الدخول",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    AccountDetailRow(
                        icon = Icons.Rounded.Email,
                        label = "الحساب الإلكتروني",
                        value = userEmail?.takeIf { it.isNotBlank() } ?: "غير متوفر"
                    )
                    if (!userPhone.isNullOrBlank()) {
                        AccountDetailRow(
                            icon = Icons.Rounded.Phone,
                            label = "رقم الهاتف",
                            value = userPhone
                        )
                    }
                    AccountDetailRow(
                        icon = Icons.Rounded.VerifiedUser,
                        label = "طريقة التسجيل والدخول",
                        value = connectedProviders.ifEmpty { listOf("حساب Google") }.joinToString(" • ")
                    )
                    AccountDetailRow(
                        icon = Icons.Rounded.EventAvailable,
                        label = "تاريخ إنشاء الحساب",
                        value = joinedDateLabel
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "حسابك محفوظ ونشط تلقائياً — تبقى داخل التطبيق إلى غاية الضغط على تسجيل الخروج.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }

        // Subscription & Payment Management Card
        item {
            val subStatus = if (isAdmin) {
                SubscriptionStatus.ACTIVE
            } else {
                profile?.effectiveStatus() ?: SubscriptionStatus.TRIAL
            }
            val isExpired = !isAdmin && (profile?.isSubscriptionExpired() == true)
            val subPlan = SubscriptionPlan.fromCode(profile?.subscriptionPlan.orEmpty())
            val trialDaysLeft = profile?.trialDaysRemaining() ?: 0
            val activeDaysLeft = profile?.activeDaysRemaining()
            val isActiveTrial = !isAdmin && subStatus == SubscriptionStatus.TRIAL && trialDaysLeft > 0
            val isActivePaid = !isAdmin && subStatus == SubscriptionStatus.ACTIVE && !isExpired

            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_subscription_card")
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
                            Icon(
                                imageVector = when {
                                    isAdmin -> Icons.Rounded.AdminPanelSettings
                                    isActivePaid -> Icons.Rounded.Verified
                                    else -> Icons.Rounded.WorkspacePremium
                                },
                                contentDescription = null,
                                tint = AmberGold,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "حالة الاشتراك والدفع",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isAdmin || isActivePaid || isActiveTrial) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            }
                        ) {
                            Text(
                                text = when {
                                    isAdmin -> "مشرف المنصة"
                                    isActivePaid -> activeDaysLeft?.let { "مفعّل ($it يوم)" } ?: subStatus.arabicLabel
                                    isExpired -> "منتهي الصلاحية"
                                    isActiveTrial -> "تجريبية ($trialDaysLeft أيام)"
                                    else -> subStatus.arabicLabel
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isAdmin || isActivePaid || isActiveTrial) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = when {
                            isAdmin -> "يمكنك توليد دفعات رموز التفعيل، إدارتها، ومراجعة طلبات الدفع وضبط CCP / BaridiMob."
                            isActivePaid -> "باقتك النشطة: ${subPlan.arabicTitle} — جميع المزايا وتصدير PDF و Word مفعّلة."
                            isExpired -> "انتهت صلاحية باقتك السابقة. فعّل رمزاً جديداً أو جدّد الاشتراك عبر بريدي موب و CCP."
                            isActiveTrial -> "أنت في الفترة التجريبية المجانية (متبقي $trialDaysLeft أيام) — جميع مزايا Pro مفتوحة لك."
                            subStatus == SubscriptionStatus.PENDING -> "تم إرسال وصل الدفع وجارٍ مراجعته من طرف الإدارة."
                            else -> "فعّل OstoraDz Pro فوراً برمز اشتراك أو عبر بريدي موب و CCP لفتح التصدير الرسمي."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = onOpenSubscription,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isActivePaid) {
                                EmeraldPrimary
                            } else {
                                AmberGold
                            },
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("profile_open_subscription_button")
                    ) {
                        Icon(
                            imageVector = if (isAdmin) Icons.Rounded.AdminPanelSettings else Icons.Rounded.Payments,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when {
                                isAdmin -> "فتح لوحة الرموز وإدارة التفعيل"
                                isActivePaid -> "بطاقة التفعيل والترقية"
                                else -> "التفعيل برمز أو عبر بريدي موب / CCP"
                            }
                        )
                    }
                }
            }
        }

        // Theme Mode (Dark/Light/System) & Smart Reminders Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_theme_reminders_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.DarkMode,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.theme_section_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemeMode.entries.forEach { mode ->
                            val selected = themeMode == mode
                            FilterChip(
                                selected = selected,
                                onClick = { onThemeModeChange(mode) },
                                label = {
                                    Text(
                                        when (mode) {
                                            AppThemeMode.SYSTEM -> stringResource(R.string.theme_mode_system)
                                            AppThemeMode.LIGHT -> stringResource(R.string.theme_mode_light)
                                            AppThemeMode.DARK -> stringResource(R.string.theme_mode_dark)
                                        }
                                    )
                                },
                                leadingIcon = if (selected) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null) }
                                } else null,
                                modifier = Modifier.testTag("profile_theme_chip_${mode.code}")
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenReminders,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("profile_open_reminders_btn")
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (pendingTasksCount > 0) {
                                "إعداد التنبيهات والمهام ($pendingTasksCount مهام نشطة)"
                            } else {
                                "إعداد التنبيهات وتذكيرات الحصص"
                            }
                        )
                    }
                }
            }
        }

        // Biometric / Fingerprint Lock Security Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_biometric_lock_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Fingerprint,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "حماية التطبيق بالبصمة",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (canUseBiometric) {
                                "يطلب البصمة أو رمز الجهاز عند فتح التطبيق لحماية مذكراتك ودفتر التنقيط."
                            } else {
                                "فعّل بصمة أو رمز قفل في إعدادات الهاتف لتشغيل هذه الحماية."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = biometricLockEnabled && canUseBiometric,
                        onCheckedChange = { enabled -> onBiometricLockChange(enabled) },
                        enabled = canUseBiometric,
                        modifier = Modifier.testTag("profile_biometric_lock_switch")
                    )
                }
            }
        }

        // Live PDF Document Header Preview
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_header_preview")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "معاينة فورية لترويسة المذكرات والفروض (PDF)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "الجمهورية الجزائرية الديمقراطية الشعبية — وزارة التربية الوطنية",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                            Text(
                                text = "مديرية التربية لولاية: ${wilaya.ifBlank { "—" }}   |   المتوسطة: ${schoolName.ifBlank { "—" }}",
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "الأستاذ(ة): ${fullName.ifBlank { "—" }}   |   السنة الدراسية: ${academicYear.ifBlank { "2026 / 2027" }}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                            if (teacherSignatureData.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFFFAFDFB),
                                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth(0.65f)
                                        .height(52.dp)
                                ) {
                                    SignaturePreviewCanvas(
                                        serializedSignature = teacherSignatureData,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Digital Teacher Signature Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_signature_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Draw,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "التوقيع الإلكتروني الرسمي للأستاذ(ة)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "يُدمج تلقائياً في خانة إمضاء الأستاذ بالمذكرات والتصحيح النموذجي (PDF و Word).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFFAFDFB),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(86.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (teacherSignatureData.isNotBlank()) {
                                SignaturePreviewCanvas(
                                    serializedSignature = teacherSignatureData,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    text = "لم يُسجّل أي توقيع إلكتروني بعد",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showSignaturePad = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("open_signature_pad_btn")
                        ) {
                            Icon(Icons.Rounded.Draw, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (teacherSignatureData.isBlank()) "رسم التوقيع" else "تعديل التوقيع")
                        }
                        if (teacherSignatureData.isNotBlank()) {
                            OutlinedButton(
                                onClick = { onSaveSignature("") },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("clear_signature_btn")
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "مسح التوقيع", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("مسح")
                            }
                        }
                    }
                }
            }
        }

        // Editable Pedagogical Identity Form
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.profile_title),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = stringResource(R.string.profile_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it.take(100) },
                        label = { Text("${stringResource(R.string.profile_full_name)} *") },
                        placeholder = { Text("مثلاً: الأستاذ محمد أمين بن علي") },
                        leadingIcon = { Icon(Icons.Rounded.Badge, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_name_input")
                    )

                    OutlinedTextField(
                        value = schoolName,
                        onValueChange = { schoolName = it.take(120) },
                        label = { Text(stringResource(R.string.profile_school)) },
                        placeholder = { Text("مثلاً: متوسطة الشهيد العربي بن مهيدي") },
                        leadingIcon = { Icon(Icons.Rounded.School, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_school_input")
                    )

                    OutlinedTextField(
                        value = wilaya,
                        onValueChange = { wilaya = it.take(80) },
                        label = { Text(stringResource(R.string.profile_wilaya)) },
                        placeholder = { Text("مثلاً: الجزائر شرق، وهران، قسنطينة...") },
                        leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_wilaya_input")
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "اختيار سريع للولاية:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(AlgerianCurriculumCatalog.algerianWilayas) { w ->
                                SuggestionChip(
                                    onClick = { wilaya = w },
                                    label = { Text(w, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = academicYear,
                        onValueChange = { academicYear = it.take(30) },
                        label = { Text(stringResource(R.string.profile_year)) },
                        leadingIcon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_year_input")
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalance,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "المستويات المسندة للأستاذ",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MathLevel.entries.forEach { level ->
                                val isSelected = level.code in selectedLevels
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        selectedLevels = if (isSelected) {
                                            selectedLevels - level.code
                                        } else {
                                            selectedLevels + level.code
                                        }
                                    },
                                    label = { Text(level.shortLabel) },
                                    leadingIcon = if (isSelected) {
                                        { Icon(Icons.Rounded.Check, contentDescription = null) }
                                    } else null
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            onSave(fullName, wilaya, schoolName, academicYear, selectedLevels)
                        },
                        enabled = fullName.isNotBlank(),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .testTag("save_profile_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Save,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "حفظ بيانات الأستاذ وتحديث الوثائق",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                }
            }
        }

        // Account Sign Out Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "إدارة الجلسة وتسجيل الخروج",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "ستبقى داخل التطبيق عند كل فتح جديد إلى غاية الضغط على زر تسجيل الخروج أدناه.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { showSignOutConfirm = true },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_sign_out))
                    }
                }
            }
        }
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            icon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("تأكيد تسجيل الخروج") },
            text = {
                Text(
                    "هل تريد تسجيل الخروج من حسابك؟ ستعود إلى شاشة التسجيل وتسجيل الدخول، وتبقى جميع مذكراتك وبياناتك محفوظة سحابياً بأمان."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutConfirm = false
                        onSignOut()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_sign_out_button")
                ) {
                    Text(stringResource(R.string.action_sign_out))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSignOutConfirm = false },
                    modifier = Modifier.testTag("cancel_sign_out_button")
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showSignaturePad) {
        SignaturePadDialog(
            initialSerialized = teacherSignatureData,
            onDismiss = { showSignaturePad = false },
            onSaveSignature = { encoded ->
                showSignaturePad = false
                onSaveSignature(encoded)
            }
        )
    }
}

@Composable
private fun AccountDetailRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ProfileStatPill(
    modifier: Modifier = Modifier,
    value: String,
    label: String
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.14f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f)
            )
        }
    }
}
