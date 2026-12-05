package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SupportAgent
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ActivationCode
import com.example.data.PaymentConfig
import com.example.data.PaymentMethod
import com.example.data.PaymentRequestStatus
import com.example.data.SubscriptionPlan
import com.example.data.SubscriptionRequest
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldPrimary

@Composable
fun AdminSubscriptionPanel(
    paymentConfig: PaymentConfig,
    requests: List<SubscriptionRequest>,
    activationCodes: List<ActivationCode>,
    onSavePaymentConfig: (String, String, String, String, () -> Unit) -> Unit,
    onReviewRequest: (SubscriptionRequest, Boolean, String) -> Unit,
    onCreateActivationCode: (SubscriptionPlan, String, (String) -> Unit) -> Unit,
    onDeleteActivationCode: (String) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    var adminTab by rememberSaveable { mutableIntStateOf(0) } // 0=Codes, 1=Requests, 2=Config
    val pendingCount = requests.count { it.status == PaymentRequestStatus.PENDING.code }
    val activeCodesCount = activationCodes.count { !it.redeemed }

    var selectedCodePlan by remember { mutableStateOf(SubscriptionPlan.ANNUAL) }
    var codeNote by remember { mutableStateOf("") }
    var isGeneratingCode by remember { mutableStateOf(false) }

    var accountHolder by remember(paymentConfig) { mutableStateOf(paymentConfig.accountHolder) }
    var ccpAccount by remember(paymentConfig) { mutableStateOf(paymentConfig.ccpAccount) }
    var baridiMobRip by remember(paymentConfig) { mutableStateOf(paymentConfig.baridiMobRip) }
    var supportContact by remember(paymentConfig) { mutableStateOf(paymentConfig.supportContact) }

    Column(modifier = Modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            SegmentedButton(
                selected = adminTab == 0,
                onClick = { adminTab = 0 },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
                modifier = Modifier.testTag("admin_subtab_codes")
            ) {
                Text(
                    text = "رموز ($activeCodesCount)",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            SegmentedButton(
                selected = adminTab == 1,
                onClick = { adminTab = 1 },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
                modifier = Modifier.testTag("admin_subtab_requests")
            ) {
                Text(
                    text = if (pendingCount > 0) "طلبات ($pendingCount)" else "طلبات الدفع",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            SegmentedButton(
                selected = adminTab == 2,
                onClick = { adminTab = 2 },
                shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
                modifier = Modifier.testTag("admin_subtab_config")
            ) {
                Text(
                    text = "CCP / RIP",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("admin_subscription_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (adminTab) {
                0 -> {
                    // Instant Activation Code Generator Card
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.ConfirmationNumber,
                                        contentDescription = null,
                                        tint = AmberGold
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "توليد رمز تفعيل فوري (Code Pro)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "أنشئ رمزاً فريداً للاستعمال مرة واحدة وأرسله للأستاذ عبر واتساب أو تيليغرام لتفعيل اشتراكه تلقائياً.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SubscriptionPlan.paidPlans.forEach { plan ->
                                        FilterChip(
                                            selected = selectedCodePlan == plan,
                                            onClick = { selectedCodePlan = plan },
                                            label = {
                                                Text(
                                                    text = when (plan) {
                                                        SubscriptionPlan.ANNUAL -> "سنوي"
                                                        SubscriptionPlan.TERM -> "فصلي"
                                                        SubscriptionPlan.TENURE_PRO -> "ترسيم"
                                                        else -> plan.arabicTitle
                                                    },
                                                    maxLines = 1
                                                )
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("admin_code_plan_${plan.code.lowercase()}")
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = codeNote,
                                    onValueChange = { codeNote = it.take(120) },
                                    label = { Text("ملاحظة أو اسم الأستاذ المستفيد (اختياري)") },
                                    placeholder = { Text("مثلاً: الأستاذ بن علي - ولاية سطيف") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_code_note_input")
                                )

                                Button(
                                    onClick = {
                                        isGeneratingCode = true
                                        onCreateActivationCode(selectedCodePlan, codeNote) { generated ->
                                            isGeneratingCode = false
                                            codeNote = ""
                                            copyAdminText(context, "رمز التفعيل", generated)
                                        }
                                    },
                                    enabled = !isGeneratingCode,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = EmeraldPrimary,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 50.dp)
                                        .testTag("admin_generate_code_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("توليد ونسخ رمز تفعيل (${selectedCodePlan.arabicTitle})")
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "سجل رموز التفعيل (${activationCodes.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (activationCodes.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "لم يتم توليد أي رمز تفعيل بعد. اضغط على الزر أعلاه لإنشاء أول رمز.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        }
                    } else {
                        items(activationCodes, key = { it.code.ifBlank { it.id } }) { item ->
                            AdminActivationCodeCard(
                                item = item,
                                onCopy = {
                                    copyAdminText(context, "رمز التفعيل", item.code)
                                    onNotify("تم نسخ الرمز ${item.code}")
                                },
                                onShare = {
                                    shareActivationCode(context, item)
                                },
                                onDelete = { onDeleteActivationCode(item.code.ifBlank { item.id }) }
                            )
                        }
                    }
                }

                1 -> {
                    item {
                        Text(
                            text = "طلبات تفعيل الاشتراك الواردة (${requests.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (requests.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "لا توجد طلبات دفع مسجلة حتى الآن.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        }
                    } else {
                        items(requests, key = { it.id }) { req ->
                            AdminRequestCard(
                                request = req,
                                onApprove = { note -> onReviewRequest(req, true, note) },
                                onReject = { note -> onReviewRequest(req, false, note) }
                            )
                        }
                    }
                }

                else -> {
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "إعدادات حسابات الاستقبال (CCP / BaridiMob)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "تظهر هذه البيانات مباشرة لجميع الأساتذة داخل صفحة الدفع والتسجيل.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                OutlinedTextField(
                                    value = accountHolder,
                                    onValueChange = { accountHolder = it.take(120) },
                                    label = { Text("اسم صاحب الحساب") },
                                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_holder_input")
                                )

                                OutlinedTextField(
                                    value = baridiMobRip,
                                    onValueChange = { baridiMobRip = it.take(40) },
                                    label = { Text("رقم RIP (بريدي موب)") },
                                    leadingIcon = { Icon(Icons.Rounded.CreditCard, contentDescription = null) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_rip_input")
                                )

                                OutlinedTextField(
                                    value = ccpAccount,
                                    onValueChange = { ccpAccount = it.take(40) },
                                    label = { Text("رقم الحساب البريدي الجاري (CCP + Clé)") },
                                    leadingIcon = { Icon(Icons.Rounded.AccountBalance, contentDescription = null) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_ccp_input")
                                )

                                OutlinedTextField(
                                    value = supportContact,
                                    onValueChange = { supportContact = it.take(100) },
                                    label = { Text("بريد أو رقم الدعم الفني") },
                                    leadingIcon = { Icon(Icons.Rounded.SupportAgent, contentDescription = null) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_support_input")
                                )

                                Button(
                                    onClick = {
                                        onSavePaymentConfig(accountHolder, ccpAccount, baridiMobRip, supportContact) {}
                                    },
                                    enabled = accountHolder.isNotBlank() && (ccpAccount.isNotBlank() || baridiMobRip.isNotBlank()),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 50.dp)
                                        .testTag("admin_save_config_button")
                                ) {
                                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("حفظ وتحديث بيانات الدفع")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminActivationCodeCard(
    item: ActivationCode,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val plan = SubscriptionPlan.fromCode(item.planId)
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.code,
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = if (item.redeemed) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                    Text(
                        text = plan.arabicTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (item.redeemed) {
                        MaterialTheme.colorScheme.surfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    }
                ) {
                    Text(
                        text = if (item.redeemed) "مُستخدم" else "متاح للتفعيل",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (item.redeemed) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (item.note.isNotBlank()) {
                Text(
                    text = "ملاحظة: ${item.note}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (item.redeemed) {
                Text(
                    text = "تم تفعيله من طرف: ${item.redeemedByName.ifBlank { "أستاذ" }} (${item.redeemedByEmail})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onCopy,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("copy_code_${item.code}")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("نسخ")
                        }
                        Button(
                            onClick = onShare,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("share_code_${item.code}")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("إرسال للأستاذ")
                        }
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_code_${item.code}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "حذف الرمز",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminRequestCard(
    request: SubscriptionRequest,
    onApprove: (String) -> Unit,
    onReject: (String) -> Unit
) {
    val reqStatus = PaymentRequestStatus.fromCode(request.status)
    val plan = SubscriptionPlan.fromCode(request.planId)
    val method = PaymentMethod.fromCode(request.paymentMethod)
    var adminNote by remember(request.id, request.adminNote) { mutableStateOf(request.adminNote) }

    val badgeContainer = when (reqStatus) {
        PaymentRequestStatus.APPROVED -> MaterialTheme.colorScheme.primaryContainer
        PaymentRequestStatus.PENDING -> MaterialTheme.colorScheme.secondaryContainer
        PaymentRequestStatus.REJECTED -> MaterialTheme.colorScheme.errorContainer
    }
    val badgeContent = when (reqStatus) {
        PaymentRequestStatus.APPROVED -> MaterialTheme.colorScheme.onPrimaryContainer
        PaymentRequestStatus.PENDING -> MaterialTheme.colorScheme.onSecondaryContainer
        PaymentRequestStatus.REJECTED -> MaterialTheme.colorScheme.onErrorContainer
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = request.teacherName.ifBlank { "أستاذ" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = request.teacherEmail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeContainer
                ) {
                    Text(
                        text = reqStatus.arabicLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeContent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = "الباقة: ${plan.arabicTitle} • ${request.amountDzd} دج",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "طريقة الدفع: ${method.arabicLabel}",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = "مرجع الوصل: ${request.receiptRef} • المحوّل: ${request.payerName}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium
            )
            if (request.note.isNotBlank()) {
                Text(
                    text = "ملاحظة الأستاذ: ${request.note}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (reqStatus == PaymentRequestStatus.PENDING) {
                OutlinedTextField(
                    value = adminNote,
                    onValueChange = { adminNote = it.take(200) },
                    label = { Text("ملاحظة المراجعة (اختياري)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onApprove(adminNote) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("admin_approve_button")
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("تفعيل الاشتراك")
                    }
                    OutlinedButton(
                        onClick = { onReject(adminNote) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("admin_reject_button")
                    ) {
                        Icon(Icons.Rounded.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("رفض")
                    }
                }
            }
        }
    }
}

private fun copyAdminText(context: Context, label: String, value: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, value))
}

private fun shareActivationCode(context: Context, item: ActivationCode) {
    val plan = SubscriptionPlan.fromCode(item.planId)
    val text = buildString {
        appendLine("مرحباً أستاذ، إليك رمز التفعيل الفوري لاشتراك OstoraDz Pro:")
        appendLine("الباقة: ${plan.arabicTitle}")
        appendLine("رمز التفعيل: ${item.code}")
        append("افتح تطبيق OstoraDz ← صفحة الاشتراك ← أدخل الرمز لتفعيل حسابك فوراً.")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "إرسال رمز التفعيل"))
}
