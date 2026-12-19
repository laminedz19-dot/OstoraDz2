package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ActivationCode
import com.example.data.QrCodeHelper
import com.example.data.SubscriptionPlan
import com.example.ui.theme.EmeraldPrimary
import com.example.data.AppTimestamp
import java.text.SimpleDateFormat
import java.util.Locale

internal data class ManageTeacherTarget(
    val uid: String,
    val name: String,
    val email: String,
    val currentPlan: SubscriptionPlan
)

@Composable
internal fun AdminKpiTile(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun BatchGeneratedPreviewCard(
    codes: List<String>,
    plan: SubscriptionPlan,
    durationDays: Int,
    onCopyAll: () -> Unit,
    onShareAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val durationText = if (durationDays <= 0) "دائم (مدى الحياة)" else "$durationDays يوم"
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_batch_preview_card")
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
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = EmeraldPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "تم توليد ${codes.size} رمز • ${plan.arabicTitle} ($durationText)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("admin_batch_dismiss_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "إخفاء المعاينة")
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    codes.forEach { code ->
                        Text(
                            text = code,
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onCopyAll,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("admin_batch_copy_button")
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("نسخ الكل")
                }
                Button(
                    onClick = onShareAll,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = Color.White),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("admin_batch_share_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("مشاركة الدفعة")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AdminManageTeacherSubDialog(
    target: ManageTeacherTarget,
    onDismiss: () -> Unit,
    onConfirmUpdate: (active: Boolean, plan: SubscriptionPlan, durationDays: Int) -> Unit
) {
    var selectedPlan by remember(target) {
        mutableStateOf(
            if (target.currentPlan in SubscriptionPlan.paidPlans) target.currentPlan else SubscriptionPlan.ANNUAL
        )
    }
    var selectedDays by remember(target) {
        mutableIntStateOf(selectedPlan.durationDays.coerceAtLeast(30))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "إدارة اشتراك الأستاذ",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${target.name.ifBlank { "أستاذ" }} (${target.email})",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )

                Text(
                    text = "اختر الباقة:",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SubscriptionPlan.paidPlans.forEach { plan ->
                        FilterChip(
                            selected = selectedPlan == plan,
                            onClick = {
                                selectedPlan = plan
                                selectedDays = plan.durationDays
                            },
                            label = { Text(plan.arabicTitle) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                Text(
                    text = "مدة الصلاحية الجديدة من اليوم:",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        30 to "30 يوم",
                        120 to "120 يوم",
                        365 to "365 يوم",
                        0 to "دائم"
                    ).forEach { (days, label) ->
                        FilterChip(
                            selected = selectedDays == days,
                            onClick = { selectedDays = days },
                            label = { Text(label) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                OutlinedButton(
                    onClick = { onConfirmUpdate(false, SubscriptionPlan.NONE, 0) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("admin_revoke_teacher_sub_button")
                ) {
                    Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("إلغاء تفعيل اشتراك الأستاذ")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmUpdate(true, selectedPlan, selectedDays) },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = Color.White),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("admin_confirm_teacher_sub_button")
            ) {
                Text("حفظ وتمديد الاشتراك")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("إغلاق")
            }
        }
    )
}

@Composable
internal fun AdminQrCodeDialog(
    item: ActivationCode,
    onDismiss: () -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val plan = SubscriptionPlan.fromCode(item.planId)
    val durationLabel = if (item.durationDays <= 0L) "مدى الحياة" else "${item.durationDays} يوم"
    val qrBitmap = remember(item.code) { QrCodeHelper.generateQrBitmap(item.code, sizePx = 560) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = "بطاقة QR لرمز التفعيل", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (qrBitmap != null) {
                    Box(
                        modifier = Modifier
                            .background(Color.White, RoundedCornerShape(14.dp))
                            .padding(12.dp)
                    ) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "رمز QR للتفعيل",
                            modifier = Modifier.size(210.dp)
                        )
                    }
                }
                Text(
                    text = item.code,
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${plan.arabicTitle} • $durationLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val bmp = qrBitmap ?: return@Button
                    val caption = "رمز تفعيل OstoraDz Pro (${plan.arabicTitle} - $durationLabel)\nالرمز: ${item.code}\nافتح صفحة الاشتراك واختر أيقونة QR لاستخراج الرمز تلقائياً."
                    QrCodeHelper.shareQrBitmap(context, bmp, caption, "OstoraDz_${item.code}")
                        .onFailure { onNotify("تعذر مشاركة صورة QR: ${it.localizedMessage}") }
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = Color.White),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("مشاركة صورة QR")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("إغلاق")
            }
        }
    )
}

@Composable
internal fun AdminReceiptImageDialog(
    bitmap: Bitmap,
    receiptRef: String,
    teacherName: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("صورة وصل الدفع • $receiptRef", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "المرسل: $teacherName",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "صورة وصل الدفع كاملة",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("إغلاق")
            }
        }
    )
}

internal fun formatAdminDate(timestamp: AppTimestamp?): String {
    val date = timestamp?.toDate() ?: return ""
    return SimpleDateFormat("dd/MM/yyyy", Locale.US).format(date)
}

internal fun copyAdminText(context: Context, label: String, value: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, value))
}

internal fun shareActivationCode(context: Context, item: ActivationCode) {
    val plan = SubscriptionPlan.fromCode(item.planId)
    val durationLabel = if (item.durationDays <= 0L) "مدى الحياة" else "${item.durationDays} يوم"
    val text = buildString {
        appendLine("مرحباً أستاذ، إليك رمز التفعيل الفوري لاشتراك OstoraDz Pro:")
        appendLine("الباقة: ${plan.arabicTitle} ($durationLabel)")
        appendLine("رمز التفعيل: ${item.code}")
        append("افتح تطبيق OstoraDz ← صفحة الاشتراك ← أدخل الرمز لتفعيل حسابك فوراً.")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "إرسال رمز التفعيل"))
}

internal fun shareActivationBatch(
    context: Context,
    codes: List<String>,
    plan: SubscriptionPlan,
    durationDays: Int
) {
    val durationLabel = if (durationDays <= 0) "مدى الحياة" else "$durationDays يوم"
    val text = buildString {
        appendLine("رموز تفعيل OstoraDz Pro (${plan.arabicTitle} - $durationLabel):")
        codes.forEachIndexed { index, code ->
            appendLine("${index + 1}. $code")
        }
        append("كل رمز صالح للاستعمال مرة واحدة من صفحة الاشتراك داخل التطبيق.")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "مشاركة دفعة رموز التفعيل"))
}
