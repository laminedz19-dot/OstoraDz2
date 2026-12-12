package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ActivationCode
import com.example.data.PaymentConfig
import com.example.data.PaymentMethod
import com.example.data.PaymentRequestStatus
import com.example.data.SubscriptionPlan
import com.example.data.SubscriptionRequest
import com.example.data.SubscriptionStatus
import com.example.data.TeacherProfile
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberGoldLight
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionScreen(
    profile: TeacherProfile?,
    isAdmin: Boolean,
    paymentConfig: PaymentConfig,
    myRequests: List<SubscriptionRequest>,
    adminRequests: List<SubscriptionRequest>,
    adminActivationCodes: List<ActivationCode> = emptyList(),
    onBack: () -> Unit,
    onSubmitPayment: (SubscriptionPlan, PaymentMethod, String, String, String, () -> Unit) -> Unit,
    onRedeemCode: (String, (Boolean) -> Unit) -> Unit = { _, cb -> cb(false) },
    onCreateActivationCode: (SubscriptionPlan, String, (String) -> Unit) -> Unit = { _, _, _ -> },
    onDeleteActivationCode: (String) -> Unit = {},
    onSavePaymentConfig: (String, String, String, String, () -> Unit) -> Unit,
    onReviewRequest: (SubscriptionRequest, Boolean, String) -> Unit,
    onNotify: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedSection by rememberSaveable { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.WorkspacePremium,
                            contentDescription = null,
                            tint = AmberGold,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "اشتراك OstoraDz Pro",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("subscription_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (isAdmin) {
                val pendingCount = adminRequests.count { it.status == PaymentRequestStatus.PENDING.code }
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    SegmentedButton(
                        selected = selectedSection == 0,
                        onClick = { selectedSection = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("sub_tab_teacher")
                    ) {
                        Text("باقات الدفع")
                    }
                    SegmentedButton(
                        selected = selectedSection == 1,
                        onClick = { selectedSection = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.testTag("sub_tab_admin")
                    ) {
                        Text(if (pendingCount > 0) "إدارة الاشتراكات ($pendingCount)" else "إدارة الاشتراكات")
                    }
                }
            }

            if (isAdmin && selectedSection == 1) {
                AdminSubscriptionPanel(
                    paymentConfig = paymentConfig,
                    requests = adminRequests,
                    activationCodes = adminActivationCodes,
                    onSavePaymentConfig = onSavePaymentConfig,
                    onReviewRequest = onReviewRequest,
                    onCreateActivationCode = onCreateActivationCode,
                    onDeleteActivationCode = onDeleteActivationCode,
                    onNotify = onNotify
                )
            } else {
                TeacherSubscriptionContent(
                    profile = profile,
                    isAdmin = isAdmin,
                    paymentConfig = paymentConfig,
                    myRequests = myRequests,
                    onSubmitPayment = onSubmitPayment,
                    onRedeemCode = onRedeemCode,
                    onNotify = onNotify
                )
            }
        }
    }
}

@Composable
private fun TeacherSubscriptionContent(
    profile: TeacherProfile?,
    isAdmin: Boolean,
    paymentConfig: PaymentConfig,
    myRequests: List<SubscriptionRequest>,
    onSubmitPayment: (SubscriptionPlan, PaymentMethod, String, String, String, () -> Unit) -> Unit,
    onRedeemCode: (String, (Boolean) -> Unit) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val currentStatus = if (isAdmin) {
        SubscriptionStatus.ACTIVE
    } else {
        SubscriptionStatus.fromCode(profile?.subscriptionStatus.orEmpty())
    }
    val currentPlan = SubscriptionPlan.fromCode(profile?.subscriptionPlan.orEmpty())
    val trialDaysLeft = profile?.trialDaysRemaining() ?: TeacherProfile.TRIAL_DAYS

    var activationCodeInput by remember { mutableStateOf("") }
    var isRedeemingCode by remember { mutableStateOf(false) }

    var selectedPlan by remember { mutableStateOf(SubscriptionPlan.ANNUAL) }
    var selectedMethod by remember { mutableStateOf(PaymentMethod.BARIDIMOB) }
    var receiptRef by remember { mutableStateOf("") }
    var payerName by remember(profile) { mutableStateOf(profile?.fullName.orEmpty()) }
    var extraNote by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("subscription_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Current Membership & 7-Day Free Trial Status Hero Card
        item {
            MembershipStatusHeroCard(
                status = currentStatus,
                plan = currentPlan,
                trialDaysLeft = trialDaysLeft,
                activatedCode = profile?.activatedCode.orEmpty(),
                isAdmin = isAdmin
            )
        }

        // 1.5 Instant Activation Code Redemption Card (التفعيل الفوري برمز الاشتراك)
        if (!isAdmin && currentStatus != SubscriptionStatus.ACTIVE) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.5.dp, AmberGold.copy(alpha = 0.55f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = AmberGold.copy(alpha = 0.16f),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.ConfirmationNumber,
                                        contentDescription = null,
                                        tint = AmberGold,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "التفعيل الفوري برمز الاشتراك",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "لديك كود تفعيل من الإدارة؟ أدخله لتفعيل حسابك Pro فوراً بدون انتظار.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedTextField(
                            value = activationCodeInput,
                            onValueChange = { raw ->
                                activationCodeInput = raw.uppercase().filter { ch ->
                                    ch in 'A'..'Z' || ch in '0'..'9' || ch == '-' || ch == '_'
                                }.take(32)
                            },
                            label = { Text("رمز التفعيل (مثلاً: OST-ANN-7K4M9P)") },
                            leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                            singleLine = true,
                            enabled = !isRedeemingCode,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("activation_code_input")
                        )

                        Button(
                            onClick = {
                                isRedeemingCode = true
                                onRedeemCode(activationCodeInput) { succeeded ->
                                    isRedeemingCode = false
                                    if (succeeded) {
                                        activationCodeInput = ""
                                    }
                                }
                            },
                            enabled = !isRedeemingCode && activationCodeInput.trim().length >= 6,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AmberGold,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("redeem_activation_code_button")
                        ) {
                            if (isRedeemingCode) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color.White,
                                    strokeWidth = 2.5.dp
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("جارٍ التحقق من الرمز...")
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "تفعيل اشتراك Pro فوراً",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Plan Selector Cards
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "اختر باقة التسجيل المناسبة لك",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "تفعيل رسمي ومضمون لسنة أو فصل دراسي كامل عبر بريدي موب أو CCP",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(SubscriptionPlan.paidPlans, key = { it.code }) { plan ->
            PlanSelectionCard(
                plan = plan,
                selected = selectedPlan == plan,
                onSelect = { selectedPlan = plan }
            )
        }

        // 3. Payment Coordinates Card (BaridiMob / CCP)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AccountBalance,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "بيانات التحويل والدفع (الجزائر)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        PaymentMethod.entries.forEachIndexed { index, method ->
                            SegmentedButton(
                                selected = selectedMethod == method,
                                onClick = { selectedMethod = method },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = PaymentMethod.entries.size
                                ),
                                modifier = Modifier.testTag("payment_method_${method.code.lowercase()}")
                            ) {
                                Text(
                                    text = if (method == PaymentMethod.BARIDIMOB) "بريدي موب (RIP)" else "حساب CCP",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Text(
                        text = selectedMethod.hint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CoordinateRow(
                                label = "صاحب الحساب المستفيد",
                                value = paymentConfig.accountHolder,
                                onCopy = {
                                    copyToClipboard(context, "صاحب الحساب", paymentConfig.accountHolder)
                                    onNotify("تم نسخ اسم صاحب الحساب")
                                }
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                            if (selectedMethod == PaymentMethod.BARIDIMOB) {
                                CoordinateRow(
                                    label = "رقم RIP (بريدي موب)",
                                    value = paymentConfig.baridiMobRip,
                                    onCopy = {
                                        copyToClipboard(context, "RIP", paymentConfig.baridiMobRip)
                                        onNotify("تم نسخ رقم RIP بنجاح")
                                    }
                                )
                            } else {
                                CoordinateRow(
                                    label = "رقم الحساب البريدي (CCP)",
                                    value = paymentConfig.ccpAccount,
                                    onCopy = {
                                        copyToClipboard(context, "CCP", paymentConfig.ccpAccount)
                                        onNotify("تم نسخ رقم CCP بنجاح")
                                    }
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "المبلغ الواجب تحويله:",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    text = "${selectedPlan.priceDzd} دج",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Receipt Verification Submission Form
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.ReceiptLong,
                            contentDescription = null,
                            tint = AmberGold
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "تأكيد الدفع وإرسال رقم الوصل",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "بعد إتمام التحويل، أدخل مرجع العملية لتفعيل حسابك",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedTextField(
                        value = receiptRef,
                        onValueChange = { receiptRef = it.take(60) },
                        label = { Text("رقم الوصل / مرجع التحويل *") },
                        placeholder = { Text("مثلاً: 20261127-984512") },
                        leadingIcon = { Icon(Icons.Rounded.CreditCard, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("payment_receipt_input")
                    )

                    OutlinedTextField(
                        value = payerName,
                        onValueChange = { payerName = it.take(100) },
                        label = { Text("اسم صاحب الحساب المحوّل *") },
                        placeholder = { Text("الاسم الكامل كما يظهر في الوصل") },
                        leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("payment_payer_input")
                    )

                    OutlinedTextField(
                        value = extraNote,
                        onValueChange = { extraNote = it.take(240) },
                        label = { Text("ملاحظة إضافية (تاريخ التحويل أو الولاية)") },
                        minLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("payment_note_input")
                    )

                    Button(
                        onClick = {
                            isSubmitting = true
                            onSubmitPayment(
                                selectedPlan,
                                selectedMethod,
                                receiptRef,
                                payerName,
                                extraNote
                            ) {
                                isSubmitting = false
                                receiptRef = ""
                                extraNote = ""
                            }
                        },
                        enabled = !isSubmitting && receiptRef.trim().length >= 4 && payerName.trim().length >= 2,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldPrimary,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .testTag("submit_payment_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Payments,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "إرسال وصل الدفع (${selectedPlan.priceDzd} دج)",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                }
            }
        }

        // 5. My Payment Requests History
        if (myRequests.isNotEmpty()) {
            item {
                Text(
                    text = "سجل طلبات الدفع والاشتراك",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            items(myRequests, key = { it.id }) { req ->
                TeacherPaymentRequestRow(request = req)
            }
        }
    }
}

@Composable
private fun MembershipStatusHeroCard(
    status: SubscriptionStatus,
    plan: SubscriptionPlan,
    trialDaysLeft: Int,
    activatedCode: String,
    isAdmin: Boolean
) {
    val isActiveTrial = status == SubscriptionStatus.TRIAL && trialDaysLeft > 0
    val gradientColors = when {
        isAdmin || status == SubscriptionStatus.ACTIVE -> listOf(EmeraldDeep, EmeraldPrimary)
        isActiveTrial -> listOf(EmeraldDeep, AmberGold)
        status == SubscriptionStatus.PENDING -> listOf(AmberGold, EmeraldDeep)
        else -> listOf(EmeraldDeep, MaterialTheme.colorScheme.tertiary)
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(colors = gradientColors))
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.18f),
                        modifier = Modifier.size(54.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = when {
                                    isAdmin || status == SubscriptionStatus.ACTIVE -> Icons.Rounded.Verified
                                    isActiveTrial -> Icons.Rounded.Timer
                                    status == SubscriptionStatus.PENDING -> Icons.Rounded.HourglassTop
                                    else -> Icons.Rounded.WorkspacePremium
                                },
                                contentDescription = null,
                                tint = AmberGoldLight,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                isAdmin -> "حساب مشرف المنصة (Pro دائم)"
                                isActiveTrial -> "فترة تجريبية مجانية • متبقي $trialDaysLeft أيام"
                                status == SubscriptionStatus.TRIAL -> "انتهت الفترة التجريبية (3 أيام)"
                                else -> status.arabicLabel
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = when {
                                isAdmin -> "لديك صلاحية كاملة لتوليد رموز التفعيل ومراجعة اشتراكات الأساتذة."
                                status == SubscriptionStatus.ACTIVE -> {
                                    val codeNote = if (activatedCode.isNotBlank()) " • رمز: $activatedCode" else ""
                                    "باقتك الحالية: ${plan.arabicTitle}$codeNote — جميع المزايا وتصدير PDF مفعّلة."
                                }
                                isActiveTrial -> "جميع مزايا OstoraDz Pro وتصدير PDF الرسمية مفتوحة لك مجاناً خلال الفترة التجريبية."
                                status == SubscriptionStatus.PENDING && trialDaysLeft > 0 ->
                                    "وصل الدفع قيد المراجعة، وتستمر فترة تجربتك المجانية ($trialDaysLeft أيام متبقية) بدون انقطاع."
                                status == SubscriptionStatus.PENDING ->
                                    "تم استلام وصل الدفع وهو قيد المراجعة والتأكيد من الإدارة."
                                else -> "فعّل حسابك الآن برمز تفعيل فوري أو عبر بريدي موب / CCP لفتح التصدير الرسمي."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.92f)
                        )
                    }
                }

                if (!isAdmin && isActiveTrial) {
                    val progress = (trialDaysLeft.toFloat() / TeacherProfile.TRIAL_DAYS.toFloat()).coerceIn(0f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LinearProgressIndicator(
                            progress = { progress },
                            color = AmberGoldLight,
                            trackColor = Color.White.copy(alpha = 0.25f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                        )
                        Text(
                            text = "متبقي $trialDaysLeft من أصل ${TeacherProfile.TRIAL_DAYS} أيام تجريبية مجانية",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanSelectionCard(
    plan: SubscriptionPlan,
    selected: Boolean,
    onSelect: () -> Unit
) {
    val borderColor = when {
        selected -> AmberGold
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (selected) 3.dp else 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .testTag("plan_card_${plan.code.lowercase()}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (plan.badge != null) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = AmberGold.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = plan.badge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = AmberGold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    Text(
                        text = plan.arabicTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = plan.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${plan.priceDzd} دج",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = plan.durationLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                plan.perks.forEach { perk ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = perk,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CoordinateRow(
    label: String,
    value: String,
    onCopy: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }
        IconButton(
            onClick = onCopy,
            modifier = Modifier.testTag("copy_coord_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.ContentCopy,
                contentDescription = "نسخ",
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun TeacherPaymentRequestRow(request: SubscriptionRequest) {
    val reqStatus = PaymentRequestStatus.fromCode(request.status)
    val plan = SubscriptionPlan.fromCode(request.planId)
    val method = PaymentMethod.fromCode(request.paymentMethod)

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
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${plan.arabicTitle} (${request.amountDzd} دج)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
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
            Text(
                text = "${method.arabicLabel} • مرجع الوصل: ${request.receiptRef}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (request.adminNote.isNotBlank()) {
                Text(
                    text = "ملاحظة الإدارة: ${request.adminNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

private fun copyToClipboard(context: Context, label: String, value: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, value))
}
