package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.draw.clip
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
import com.example.data.PaymentConfig
import com.example.data.PaymentMethod
import com.example.data.PaymentRequestStatus
import com.example.data.QrCodeHelper
import com.example.data.SubscriptionPlan
import com.example.data.SubscriptionRequest
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldPrimary

private enum class CodeFilter(val label: String) {
    ALL("الكل"),
    AVAILABLE("متاحة"),
    REDEEMED("مُفعّلة"),
    DISABLED("موقوفة")
}

private enum class RequestFilter(val label: String) {
    ALL("الكل"),
    PENDING("قيد المراجعة"),
    APPROVED("مقبولة"),
    REJECTED("مرفوضة")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminSubscriptionPanel(
    paymentConfig: PaymentConfig,
    requests: List<SubscriptionRequest>,
    activationCodes: List<ActivationCode>,
    onSavePaymentConfig: (String, String, String, String, () -> Unit) -> Unit,
    onReviewRequest: (SubscriptionRequest, Boolean, String) -> Unit,
    onCreateActivationCodeBatch: (SubscriptionPlan, Int, Int, String, (List<String>) -> Unit) -> Unit,
    onToggleCodeDisabled: (String, Boolean) -> Unit,
    onAdminUpdateTeacherSub: (String, Boolean, SubscriptionPlan, Int) -> Unit,
    onDeleteActivationCode: (String) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    var adminTab by rememberSaveable { mutableIntStateOf(0) } // 0=Codes, 1=Requests, 2=Config

    val availableCodes = remember(activationCodes) {
        activationCodes.filter { !it.redeemed && !it.disabled }
    }
    val redeemedCodesCount = remember(activationCodes) { activationCodes.count { it.redeemed } }
    val pendingCount = remember(requests) {
        requests.count { it.status == PaymentRequestStatus.PENDING.code }
    }
    val estimatedRevenueDzd = remember(activationCodes, requests) {
        val fromCodes = activationCodes
            .filter { it.redeemed }
            .sumOf { SubscriptionPlan.fromCode(it.planId).priceDzd }
        val fromRequests = requests
            .filter { it.status == PaymentRequestStatus.APPROVED.code }
            .sumOf { it.amountDzd }
        fromCodes + fromRequests
    }

    // Batch generator state
    var selectedCodePlan by remember { mutableStateOf(SubscriptionPlan.ANNUAL) }
    var selectedDurationOption by remember { mutableIntStateOf(-1) } // -1 = plan default
    var selectedBatchCount by remember { mutableIntStateOf(1) }
    var codeNote by remember { mutableStateOf("") }
    var isGeneratingCode by remember { mutableStateOf(false) }
    var latestBatchCodes by remember { mutableStateOf<List<String>>(emptyList()) }
    var latestBatchPlan by remember { mutableStateOf(SubscriptionPlan.ANNUAL) }
    var latestBatchDuration by remember { mutableIntStateOf(365) }

    // Search & filters
    var codeSearchQuery by rememberSaveable { mutableStateOf("") }
    var codeFilter by rememberSaveable { mutableStateOf(CodeFilter.ALL) }
    var requestSearchQuery by rememberSaveable { mutableStateOf("") }
    var requestFilter by rememberSaveable { mutableStateOf(RequestFilter.ALL) }

    // Manage teacher modal
    var manageTarget by remember { mutableStateOf<ManageTeacherTarget?>(null) }
    var qrPreviewItem by remember { mutableStateOf<ActivationCode?>(null) }

    // Payment config fields
    var accountHolder by remember(paymentConfig) { mutableStateOf(paymentConfig.accountHolder) }
    var ccpAccount by remember(paymentConfig) { mutableStateOf(paymentConfig.ccpAccount) }
    var baridiMobRip by remember(paymentConfig) { mutableStateOf(paymentConfig.baridiMobRip) }
    var supportContact by remember(paymentConfig) { mutableStateOf(paymentConfig.supportContact) }

    val filteredCodes = remember(activationCodes, codeSearchQuery, codeFilter) {
        val q = codeSearchQuery.trim().lowercase()
        activationCodes.filter { item ->
            val matchesFilter = when (codeFilter) {
                CodeFilter.ALL -> true
                CodeFilter.AVAILABLE -> !item.redeemed && !item.disabled
                CodeFilter.REDEEMED -> item.redeemed
                CodeFilter.DISABLED -> !item.redeemed && item.disabled
            }
            val matchesQuery = q.isEmpty() ||
                item.code.lowercase().contains(q) ||
                item.note.lowercase().contains(q) ||
                item.redeemedByName.lowercase().contains(q) ||
                item.redeemedByEmail.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    val filteredRequests = remember(requests, requestSearchQuery, requestFilter) {
        val q = requestSearchQuery.trim().lowercase()
        requests.filter { req ->
            val matchesFilter = when (requestFilter) {
                RequestFilter.ALL -> true
                RequestFilter.PENDING -> req.status == PaymentRequestStatus.PENDING.code
                RequestFilter.APPROVED -> req.status == PaymentRequestStatus.APPROVED.code
                RequestFilter.REJECTED -> req.status == PaymentRequestStatus.REJECTED.code
            }
            val matchesQuery = q.isEmpty() ||
                req.teacherName.lowercase().contains(q) ||
                req.teacherEmail.lowercase().contains(q) ||
                req.receiptRef.lowercase().contains(q) ||
                req.payerName.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    manageTarget?.let { target ->
        AdminManageTeacherSubDialog(
            target = target,
            onDismiss = { manageTarget = null },
            onConfirmUpdate = { active, plan, durationDays ->
                onAdminUpdateTeacherSub(target.uid, active, plan, durationDays)
                manageTarget = null
            }
        )
    }

    qrPreviewItem?.let { item ->
        AdminQrCodeDialog(
            item = item,
            onDismiss = { qrPreviewItem = null },
            onNotify = onNotify
        )
    }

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
                Text("رموز (${availableCodes.size})", maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                Text("CCP / RIP", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("admin_subscription_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // KPI Summary Strip
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AdminKpiTile(
                            title = "رموز متاحة",
                            value = availableCodes.size.toString(),
                            accent = EmeraldPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        AdminKpiTile(
                            title = "مُفعّلة بالرموز",
                            value = redeemedCodesCount.toString(),
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AdminKpiTile(
                            title = "طلبات معلّقة",
                            value = pendingCount.toString(),
                            accent = if (pendingCount > 0) AmberGold else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        AdminKpiTile(
                            title = "تقدير المداخيل",
                            value = "$estimatedRevenueDzd دج",
                            accent = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            when (adminTab) {
                0 -> {
                    item {
                        val effectiveDuration = if (selectedDurationOption < 0) {
                            selectedCodePlan.durationDays
                        } else {
                            selectedDurationOption
                        }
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
                                    Icon(Icons.Rounded.ConfirmationNumber, contentDescription = null, tint = AmberGold)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "مولّد رموز التفعيل (دفعة واحدة أو متعددة)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Text(
                                    text = "1. اختر الباقة:",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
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
                                                .heightIn(min = 48.dp)
                                                .testTag("admin_code_plan_${plan.code.lowercase()}")
                                        )
                                    }
                                }

                                Text(
                                    text = "2. مدة الصلاحية:",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        -1 to "افتراضي (${selectedCodePlan.durationDays} ي)",
                                        30 to "30 يوم",
                                        120 to "120 يوم",
                                        365 to "365 يوم",
                                        0 to "دائم"
                                    ).forEach { (optDays, label) ->
                                        FilterChip(
                                            selected = selectedDurationOption == optDays,
                                            onClick = { selectedDurationOption = optDays },
                                            label = { Text(label, maxLines = 1) },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("admin_duration_${optDays}")
                                        )
                                    }
                                }

                                Text(
                                    text = "3. عدد الرموز في الدفعة:",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(1, 5, 10, 20).forEach { qty ->
                                        FilterChip(
                                            selected = selectedBatchCount == qty,
                                            onClick = { selectedBatchCount = qty },
                                            label = { Text("$qty", maxLines = 1) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("admin_batch_count_$qty")
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = codeNote,
                                    onValueChange = { codeNote = it.take(120) },
                                    label = { Text("ملاحظة أو اسم الأستاذ / الولاية (اختياري)") },
                                    placeholder = { Text("مثلاً: دفعة متوسطة سطيف") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_code_note_input")
                                )

                                Button(
                                    onClick = {
                                        isGeneratingCode = true
                                        val planSnapshot = selectedCodePlan
                                        val durationSnapshot = effectiveDuration
                                        onCreateActivationCodeBatch(
                                            planSnapshot,
                                            selectedBatchCount,
                                            durationSnapshot,
                                            codeNote
                                        ) { generated ->
                                            isGeneratingCode = false
                                            if (generated.isNotEmpty()) {
                                                codeNote = ""
                                                latestBatchCodes = generated
                                                latestBatchPlan = planSnapshot
                                                latestBatchDuration = durationSnapshot
                                                copyAdminText(
                                                    context,
                                                    "رموز التفعيل",
                                                    generated.joinToString("\n")
                                                )
                                            }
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
                                    Text(
                                        text = if (selectedBatchCount == 1) {
                                            "توليد ونسخ رمز (${selectedCodePlan.arabicTitle})"
                                        } else {
                                            "توليد $selectedBatchCount رموز ونسخها"
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (latestBatchCodes.isNotEmpty()) {
                        item {
                            BatchGeneratedPreviewCard(
                                codes = latestBatchCodes,
                                plan = latestBatchPlan,
                                durationDays = latestBatchDuration,
                                onCopyAll = {
                                    copyAdminText(context, "دفعة رموز", latestBatchCodes.joinToString("\n"))
                                    onNotify("تم نسخ ${latestBatchCodes.size} رمز إلى الحافظة")
                                },
                                onShareAll = {
                                    shareActivationBatch(
                                        context,
                                        latestBatchCodes,
                                        latestBatchPlan,
                                        latestBatchDuration
                                    )
                                },
                                onDismiss = { latestBatchCodes = emptyList() }
                            )
                        }
                    }

                    // Search & Filter Bar for Codes
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "سجل الرموز (${filteredCodes.size}/${activationCodes.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                if (availableCodes.isNotEmpty()) {
                                    OutlinedButton(
                                        onClick = {
                                            copyAdminText(
                                                context,
                                                "الرموز المتاحة",
                                                availableCodes.joinToString("\n") { it.code }
                                            )
                                            onNotify("تم نسخ ${availableCodes.size} رمز متاح")
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("admin_copy_all_available_button")
                                    ) {
                                        Icon(
                                            Icons.Rounded.ContentCopy,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("نسخ المتاح")
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = codeSearchQuery,
                                onValueChange = { codeSearchQuery = it },
                                label = { Text("بحث بالرمز أو الملاحظة أو الأستاذ") },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                trailingIcon = {
                                    if (codeSearchQuery.isNotEmpty()) {
                                        IconButton(onClick = { codeSearchQuery = "" }) {
                                            Icon(Icons.Rounded.Close, contentDescription = "مسح البحث")
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_code_search_input")
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CodeFilter.entries.forEach { filter ->
                                    FilterChip(
                                        selected = codeFilter == filter,
                                        onClick = { codeFilter = filter },
                                        label = { Text(filter.label, maxLines = 1) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("admin_code_filter_${filter.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }

                    if (filteredCodes.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (activationCodes.isEmpty()) {
                                        "لم يتم توليد أي رمز تفعيل بعد. استخدم المولّد أعلاه."
                                    } else {
                                        "لا توجد رموز تطابق معايير البحث أو التصفية الحالية."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        }
                    } else {
                        items(filteredCodes, key = { it.code.ifBlank { it.id } }) { item ->
                            val docId = item.code.ifBlank { item.id }
                            AdminActivationCodeCard(
                                item = item,
                                onCopy = {
                                    copyAdminText(context, "رمز التفعيل", item.code)
                                    onNotify("تم نسخ الرمز ${item.code}")
                                },
                                onShare = { shareActivationCode(context, item) },
                                onShowQr = { qrPreviewItem = item },
                                onToggleDisabled = { onToggleCodeDisabled(docId, !item.disabled) },
                                onManageTeacher = {
                                    if (item.redeemedByUid.isNotBlank()) {
                                        manageTarget = ManageTeacherTarget(
                                            uid = item.redeemedByUid,
                                            name = item.redeemedByName,
                                            email = item.redeemedByEmail,
                                            currentPlan = SubscriptionPlan.fromCode(item.planId)
                                        )
                                    }
                                },
                                onDelete = { onDeleteActivationCode(docId) }
                            )
                        }
                    }
                }

                1 -> {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "طلبات تفعيل الاشتراك (${filteredRequests.size}/${requests.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedTextField(
                                value = requestSearchQuery,
                                onValueChange = { requestSearchQuery = it },
                                label = { Text("بحث باسم الأستاذ أو المرجع أو البريد") },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                trailingIcon = {
                                    if (requestSearchQuery.isNotEmpty()) {
                                        IconButton(onClick = { requestSearchQuery = "" }) {
                                            Icon(Icons.Rounded.Close, contentDescription = "مسح البحث")
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_request_search_input")
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                RequestFilter.entries.forEach { filter ->
                                    FilterChip(
                                        selected = requestFilter == filter,
                                        onClick = { requestFilter = filter },
                                        label = { Text(filter.label, maxLines = 1) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("admin_req_filter_${filter.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }

                    if (filteredRequests.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (requests.isEmpty()) {
                                        "لا توجد طلبات دفع مسجلة حتى الآن."
                                    } else {
                                        "لا توجد طلبات تطابق معايير البحث الحالية."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        }
                    } else {
                        items(filteredRequests, key = { it.id }) { req ->
                            AdminRequestCard(
                                request = req,
                                onApprove = { note -> onReviewRequest(req, true, note) },
                                onReject = { note -> onReviewRequest(req, false, note) },
                                onManageTeacher = {
                                    if (req.userId.isNotBlank()) {
                                        manageTarget = ManageTeacherTarget(
                                            uid = req.userId,
                                            name = req.teacherName,
                                            email = req.teacherEmail,
                                            currentPlan = SubscriptionPlan.fromCode(req.planId)
                                        )
                                    }
                                }
                            )
                        }
                    }
                }

                else -> {
                    item {
                        AdminPaymentConfigCard(
                            accountHolder = accountHolder,
                            onAccountHolderChange = { accountHolder = it.take(120) },
                            baridiMobRip = baridiMobRip,
                            onBaridiMobRipChange = { baridiMobRip = it.take(40) },
                            ccpAccount = ccpAccount,
                            onCcpAccountChange = { ccpAccount = it.take(40) },
                            supportContact = supportContact,
                            onSupportContactChange = { supportContact = it.take(100) },
                            onSave = {
                                onSavePaymentConfig(accountHolder, ccpAccount, baridiMobRip, supportContact) {}
                            }
                        )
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
    onShowQr: () -> Unit,
    onToggleDisabled: () -> Unit,
    onManageTeacher: () -> Unit,
    onDelete: () -> Unit
) {
    val plan = SubscriptionPlan.fromCode(item.planId)
    val durationBadge = if (item.durationDays <= 0L) "دائم" else "${item.durationDays} يوم"

    val (statusLabel, statusContainer, statusContent) = when {
        item.redeemed -> Triple(
            "مُفعّل",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )
        item.disabled -> Triple(
            "موقوف",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer
        )
        else -> Triple(
            "متاح للتفعيل",
            EmeraldPrimary.copy(alpha = 0.14f),
            EmeraldPrimary
        )
    }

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
                        color = when {
                            item.redeemed || item.disabled -> MaterialTheme.colorScheme.onSurfaceVariant
                            else -> MaterialTheme.colorScheme.primary
                        }
                    )
                    Text(
                        text = "${plan.arabicTitle} • $durationBadge",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(shape = RoundedCornerShape(8.dp), color = statusContainer) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusContent,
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
                val redeemedDate = formatAdminDate(item.redeemedAt ?: item.updatedAt)
                Text(
                    text = buildString {
                        append("مُفعّل لحساب: ${item.redeemedByName.ifBlank { "أستاذ" }}")
                        if (item.redeemedByEmail.isNotBlank()) append(" (${item.redeemedByEmail})")
                        if (redeemedDate.isNotBlank()) append(" • $redeemedDate")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                if (item.redeemedByUid.isNotBlank()) {
                    OutlinedButton(
                        onClick = onManageTeacher,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("manage_teacher_${item.code}")
                    ) {
                        Icon(Icons.Rounded.ManageAccounts, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("تمديد أو تعديل اشتراك الأستاذ")
                    }
                }
            } else {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (!item.disabled) {
                            OutlinedButton(
                                onClick = onCopy,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("copy_code_${item.code}")
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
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
                                Spacer(Modifier.width(4.dp))
                                Text("إرسال")
                            }
                        } else {
                            Button(
                                onClick = onToggleDisabled,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = Color.White),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("enable_code_${item.code}")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("إعادة تفعيل")
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!item.disabled) {
                            IconButton(
                                onClick = onShowQr,
                                modifier = Modifier.testTag("qr_code_${item.code}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.QrCode2,
                                    contentDescription = "عرض رمز QR",
                                    tint = EmeraldPrimary
                                )
                            }
                            IconButton(
                                onClick = onToggleDisabled,
                                modifier = Modifier.testTag("disable_code_${item.code}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Block,
                                    contentDescription = "إيقاف الرمز",
                                    tint = AmberGold
                                )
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
}

@Composable
private fun AdminRequestCard(
    request: SubscriptionRequest,
    onApprove: (String) -> Unit,
    onReject: (String) -> Unit,
    onManageTeacher: () -> Unit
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
                Surface(shape = RoundedCornerShape(8.dp), color = badgeContainer) {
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
            Text(text = "طريقة الدفع: ${method.arabicLabel}", style = MaterialTheme.typography.bodySmall)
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

            val receiptBitmap = remember(request.receiptImageBase64) {
                QrCodeHelper.decodeReceiptBase64(request.receiptImageBase64)
            }
            var showReceiptZoom by remember { mutableStateOf(false) }
            if (receiptBitmap != null) {
                if (showReceiptZoom) {
                    AdminReceiptImageDialog(
                        bitmap = receiptBitmap,
                        receiptRef = request.receiptRef,
                        teacherName = request.teacherName.ifBlank { "أستاذ" },
                        onDismiss = { showReceiptZoom = false }
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showReceiptZoom = true }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        bitmap = receiptBitmap.asImageBitmap(),
                        contentDescription = "صورة وصل الدفع",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    Text(
                        text = "اضغط لعرض صورة الوصل المرفقة بالحجم الكامل",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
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
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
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
            } else if (reqStatus == PaymentRequestStatus.APPROVED && request.userId.isNotBlank()) {
                OutlinedButton(
                    onClick = onManageTeacher,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.ManageAccounts, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("إدارة / تمديد اشتراك الأستاذ")
                }
            }
        }
    }
}

@Composable
private fun AdminPaymentConfigCard(
    accountHolder: String,
    onAccountHolderChange: (String) -> Unit,
    baridiMobRip: String,
    onBaridiMobRipChange: (String) -> Unit,
    ccpAccount: String,
    onCcpAccountChange: (String) -> Unit,
    supportContact: String,
    onSupportContactChange: (String) -> Unit,
    onSave: () -> Unit
) {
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
                onValueChange = onAccountHolderChange,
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
                onValueChange = onBaridiMobRipChange,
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
                onValueChange = onCcpAccountChange,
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
                onValueChange = onSupportContactChange,
                label = { Text("بريد أو رقم الدعم الفني") },
                leadingIcon = { Icon(Icons.Rounded.SupportAgent, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_support_input")
            )

            Button(
                onClick = onSave,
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
