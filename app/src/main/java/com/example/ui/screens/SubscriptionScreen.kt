package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ActivationCode
import com.example.data.PaymentConfig
import com.example.data.PaymentMethod
import com.example.data.PaymentRequestStatus
import com.example.data.PdfExportHelper
import com.example.data.QrCodeHelper
import com.example.data.SubscriptionPlan
import com.example.data.SubscriptionRequest
import com.example.data.SubscriptionStatus
import com.example.data.TeacherProfile
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberGoldLight
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionScreen(
    profile: TeacherProfile?,
    userEmail: String = "",
    isAdmin: Boolean,
    paymentConfig: PaymentConfig,
    myRequests: List<SubscriptionRequest>,
    adminRequests: List<SubscriptionRequest>,
    adminActivationCodes: List<ActivationCode> = emptyList(),
    onBack: () -> Unit,
    onSubmitPayment: (SubscriptionPlan, PaymentMethod, String, String, String, String, () -> Unit) -> Unit,
    onExtractCode: (String) -> String = { raw ->
        raw.uppercase().filter { ch -> ch in 'A'..'Z' || ch in '0'..'9' || ch == '-' || ch == '_' }
    },
    onRedeemCode: (String, (Boolean, String) -> Unit) -> Unit = { _, cb -> cb(false, "") },
    onCreateActivationCodeBatch: (SubscriptionPlan, Int, Int, String, (List<String>) -> Unit) -> Unit = { _, _, _, _, cb -> cb(emptyList()) },
    onToggleCodeDisabled: (String, Boolean) -> Unit = { _, _ -> },
    onAdminUpdateTeacherSub: (String, Boolean, SubscriptionPlan, Int) -> Unit = { _, _, _, _ -> },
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
                            text = "تفعيل واشتراك OstoraDz Pro",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
                        Text("واجهة التفعيل")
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
                        Text(if (pendingCount > 0) "إدارة التفعيل ($pendingCount)" else "إدارة التفعيل")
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
                    onCreateActivationCodeBatch = onCreateActivationCodeBatch,
                    onToggleCodeDisabled = onToggleCodeDisabled,
                    onAdminUpdateTeacherSub = onAdminUpdateTeacherSub,
                    onDeleteActivationCode = onDeleteActivationCode,
                    onNotify = onNotify
                )
            } else {
                TeacherSubscriptionContent(
                    profile = profile,
                    userEmail = userEmail,
                    isAdmin = isAdmin,
                    paymentConfig = paymentConfig,
                    myRequests = myRequests,
                    onSubmitPayment = onSubmitPayment,
                    onExtractCode = onExtractCode,
                    onRedeemCode = onRedeemCode,
                    onNotify = onNotify
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TeacherSubscriptionContent(
    profile: TeacherProfile?,
    userEmail: String,
    isAdmin: Boolean,
    paymentConfig: PaymentConfig,
    myRequests: List<SubscriptionRequest>,
    onSubmitPayment: (SubscriptionPlan, PaymentMethod, String, String, String, String, () -> Unit) -> Unit,
    onExtractCode: (String) -> String,
    onRedeemCode: (String, (Boolean, String) -> Unit) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val effectiveStatus = if (isAdmin) {
        SubscriptionStatus.ACTIVE
    } else {
        profile?.effectiveStatus() ?: SubscriptionStatus.TRIAL
    }
    val isExpired = !isAdmin && (profile?.isSubscriptionExpired() == true)
    val currentPlan = SubscriptionPlan.fromCode(profile?.subscriptionPlan.orEmpty())
    val trialDaysLeft = profile?.trialDaysRemaining() ?: TeacherProfile.TRIAL_DAYS
    val activeDaysLeft = profile?.activeDaysRemaining()

    var activationCodeInput by remember { mutableStateOf("") }
    var isRedeemingCode by remember { mutableStateOf(false) }
    var codeFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var showUpgradeCodeBox by rememberSaveable { mutableStateOf(false) }

    var selectedPlan by remember { mutableStateOf(SubscriptionPlan.ANNUAL) }
    var selectedMethod by remember { mutableStateOf(PaymentMethod.BARIDIMOB) }
    var receiptRef by remember { mutableStateOf("") }
    var payerName by remember(profile) { mutableStateOf(profile?.fullName.orEmpty()) }
    var extraNote by remember { mutableStateOf("") }
    var receiptBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var receiptImageBase64 by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }

    val qrImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        }.getOrNull()?.let { bmp ->
            val decoded = QrCodeHelper.decodeQrFromBitmap(bmp)
            val extracted = decoded?.let { onExtractCode(it).take(32) }.orEmpty()
            if (extracted.length >= 6) {
                activationCodeInput = extracted
                codeFeedback = true to "تم قراءة رمز QR بنجاح: $extracted"
            } else {
                onNotify("لم يتم العثور على رمز تفعيل داخل الصورة المختارة")
            }
        } ?: onNotify("تعذر فتح الصورة لقراءة رمز QR")
    }

    val receiptPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        }.getOrNull()?.let { bmp ->
            val encoded = QrCodeHelper.encodeReceiptThumbnailBase64(bmp)
            receiptBitmap = bmp
            receiptImageBase64 = encoded
            onNotify("تم إرفاق صورة الوصل وضغطها بنجاح")
        } ?: onNotify("تعذر قراءة صورة الوصل المختارة")
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("subscription_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Current Membership & Validity Hero Card
        item {
            MembershipStatusHeroCard(
                status = effectiveStatus,
                plan = currentPlan,
                trialDaysLeft = trialDaysLeft,
                activeDaysLeft = activeDaysLeft,
                expiresAtMillis = profile?.expiresAt?.toDate()?.time,
                isExpired = isExpired,
                activatedCode = profile?.activatedCode.orEmpty(),
                isAdmin = isAdmin
            )
        }

        // 1.2 Official Activation License Certificate Card (when ACTIVE and not Admin)
        if (!isAdmin && effectiveStatus == SubscriptionStatus.ACTIVE && !isExpired) {
            item {
                ActivationLicenseCard(
                    profile = profile,
                    userEmail = userEmail,
                    plan = currentPlan,
                    showUpgradeToggle = true,
                    upgradeExpanded = showUpgradeCodeBox,
                    onToggleUpgrade = { showUpgradeCodeBox = !showUpgradeCodeBox },
                    onExportPdf = {
                        PdfExportHelper.exportAndShareActivationReceipt(
                            context = context,
                            profile = profile,
                            userEmail = userEmail
                        ).onFailure { onNotify("تعذر تصدير وصل التفعيل: ${it.localizedMessage}") }
                    },
                    onShareText = {
                        shareActivationCertificateText(context, profile, userEmail, currentPlan)
                    }
                )
            }
        }

        // 1.5 Instant Activation Code Redemption Card (always shown if not ACTIVE, or toggled for upgrade/renewal)
        if (!isAdmin && (effectiveStatus != SubscriptionStatus.ACTIVE || isExpired || showUpgradeCodeBox)) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.5.dp, AmberGold.copy(alpha = 0.6f)),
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
                                modifier = Modifier.size(42.dp)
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
                                    text = if (effectiveStatus == SubscriptionStatus.ACTIVE && !isExpired) {
                                        "ترقية أو تجديد الاشتراك برمز جديد"
                                    } else {
                                        "التفعيل الفوري برمز الاشتراك"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "الصق رسالة الرمز كما وصلتك وسنستخرج كود التفعيل تلقائياً بدون انتظار.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedTextField(
                            value = activationCodeInput,
                            onValueChange = { raw ->
                                codeFeedback = null
                                activationCodeInput = if (raw.length > 16 || raw.contains(' ') || raw.contains(':')) {
                                    onExtractCode(raw).take(32)
                                } else {
                                    raw.uppercase().filter { ch ->
                                        ch in 'A'..'Z' || ch in '0'..'9' || ch == '-' || ch == '_'
                                    }.take(32)
                                }
                            },
                            label = { Text("رمز التفعيل (مثلاً: OST-ANN-7K4M9P)") },
                            leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                            trailingIcon = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            qrImagePicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        modifier = Modifier.testTag("scan_qr_activation_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.QrCodeScanner,
                                            contentDescription = "استخراج من صورة QR",
                                            tint = AmberGold
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            val clip = readClipboardText(context)
                                            if (clip.isBlank()) {
                                                onNotify("الحافظة فارغة — انسخ رمز التفعيل أولاً")
                                            } else {
                                                val extracted = onExtractCode(clip).take(32)
                                                if (extracted.isNotBlank()) {
                                                    activationCodeInput = extracted
                                                    codeFeedback = null
                                                    onNotify("تم استخراج الرمز: $extracted")
                                                } else {
                                                    onNotify("لم يتم العثور على رمز تفعيل صالح في الحافظة")
                                                }
                                            }
                                        },
                                        modifier = Modifier.testTag("paste_activation_code_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentPaste,
                                            contentDescription = "لصق من الحافظة",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            enabled = !isRedeemingCode,
                            textStyle = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("activation_code_input")
                        )

                        AnimatedVisibility(visible = codeFeedback != null) {
                            val fb = codeFeedback
                            if (fb != null) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (fb.first) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.errorContainer
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (fb.first) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                            contentDescription = null,
                                            tint = if (fb.first) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.error
                                            },
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = fb.second,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = if (fb.first) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onErrorContainer
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = {
                                isRedeemingCode = true
                                codeFeedback = null
                                onRedeemCode(activationCodeInput) { succeeded, message ->
                                    isRedeemingCode = false
                                    codeFeedback = succeeded to message
                                    if (succeeded) {
                                        activationCodeInput = ""
                                        showUpgradeCodeBox = false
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
                                Text("جارٍ التحقق وتفعيل الحساب...")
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

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "تحتاج رمز تفعيل؟",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = {
                                    shareCodeRequestToAdmin(
                                        context = context,
                                        profile = profile,
                                        userEmail = userEmail,
                                        plan = selectedPlan,
                                        supportContact = paymentConfig.supportContact
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("request_activation_code_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SupportAgent,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("اطلب رمزاً من الإدارة")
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
                    text = "تفعيل رسمي ومضمون لسنة أو فصل دراسي كامل برمز فوري أو عبر بريدي موب و CCP",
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
                                val ripDisplay = if (paymentConfig.baridiMobRip.contains("المشرف")) {
                                    "سيتم إدراج رقم بريدي موب قريباً"
                                } else {
                                    paymentConfig.baridiMobRip
                                }
                                CoordinateRow(
                                    label = "رقم RIP (بريدي موب)",
                                    value = ripDisplay,
                                    onCopy = {
                                        copyToClipboard(context, "RIP", ripDisplay)
                                        onNotify("تم نسخ رقم RIP بنجاح")
                                    }
                                )
                            } else {
                                val ccpDisplay = if (paymentConfig.ccpAccount.contains("المشرف")) {
                                    "سيتم إدراج رقم الحساب البريدي قريباً"
                                } else {
                                    paymentConfig.ccpAccount
                                }
                                CoordinateRow(
                                    label = "رقم الحساب البريدي (CCP)",
                                    value = ccpDisplay,
                                    onCopy = {
                                        copyToClipboard(context, "CCP", ccpDisplay)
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

                    // Optional Receipt Photo Attachment (Zero-permission Photo Picker)
                    if (receiptBitmap != null) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Image(
                                    bitmap = receiptBitmap!!.asImageBitmap(),
                                    contentDescription = "معاينة صورة الوصل",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "تم إرفاق صورة وصل الدفع",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "سيتم ضغطها وإرسالها للمشرف لتسريع المراجعة.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        receiptBitmap = null
                                        receiptImageBase64 = ""
                                    },
                                    modifier = Modifier.testTag("remove_receipt_photo_btn")
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "إزالة الصورة")
                                }
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                receiptPhotoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("attach_receipt_photo_btn")
                        ) {
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("إرفاق صورة وصل CCP / بريدي موب (اختياري)")
                        }
                    }

                    Button(
                        onClick = {
                            isSubmitting = true
                            onSubmitPayment(
                                selectedPlan,
                                selectedMethod,
                                receiptRef,
                                payerName,
                                extraNote,
                                receiptImageBase64
                            ) {
                                isSubmitting = false
                                receiptRef = ""
                                extraNote = ""
                                receiptBitmap = null
                                receiptImageBase64 = ""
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
private fun ActivationLicenseCard(
    profile: TeacherProfile?,
    userEmail: String,
    plan: SubscriptionPlan,
    showUpgradeToggle: Boolean,
    upgradeExpanded: Boolean,
    onToggleUpgrade: () -> Unit,
    onExportPdf: () -> Unit,
    onShareText: () -> Unit
) {
    val dateFmt = remember { SimpleDateFormat("yyyy/MM/dd", Locale.US) }
    val activatedLabel = profile?.activatedAt?.toDate()?.let { dateFmt.format(it) } ?: "—"
    val expiresLabel = profile?.expiresAt?.toDate()?.let { dateFmt.format(it) } ?: "مفتوح / دائم"
    val codeLabel = profile?.activatedCode?.ifBlank { "تفعيل مباشر من الإدارة" } ?: "تفعيل مباشر"

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, EmeraldPrimary.copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("activation_license_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Verified,
                    contentDescription = null,
                    tint = EmeraldPrimary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "بطاقة وشهادة التفعيل الرسمية",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LicenseInfoRow("الأستاذ(ة)", profile?.fullName?.ifBlank { "—" } ?: "—")
                    if (userEmail.isNotBlank()) LicenseInfoRow("البريد", userEmail)
                    LicenseInfoRow("الباقة", plan.arabicTitle)
                    LicenseInfoRow("رمز التفعيل", codeLabel)
                    LicenseInfoRow("تاريخ التفعيل", activatedLabel)
                    LicenseInfoRow("صالح إلى غاية", expiresLabel)
                }
            }

            val qrPayload = remember(codeLabel, plan.code, userEmail, expiresLabel) {
                "OSTORADZ-LICENSE|CODE=$codeLabel|PLAN=${plan.code}|EMAIL=$userEmail|EXP=$expiresLabel"
            }
            val qrBitmap = remember(qrPayload) {
                QrCodeHelper.generateQrBitmap(qrPayload, sizePx = 220)
            }
            if (qrBitmap != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .background(Color.White, RoundedCornerShape(10.dp))
                            .padding(6.dp)
                    ) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "رمز QR للتحقق من الترخيص",
                            modifier = Modifier.size(64.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "رخصة موثّقة برمز QR",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldPrimary
                        )
                        Text(
                            text = "يُدرج هذا الرمز تلقائياً في وصل PDF للتحقق من صلاحية اشتراكك.",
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
                    onClick = onExportPdf,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("export_activation_receipt_pdf")
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("وصل PDF", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onShareText,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("share_activation_receipt")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("مشاركة", maxLines = 1)
                }
            }

            if (showUpgradeToggle) {
                FilledTonalButton(
                    onClick = onToggleUpgrade,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("toggle_upgrade_code_button")
                ) {
                    Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (upgradeExpanded) "إخفاء خانة الترقية بالرمز" else "ترقية الباقة أو التجديد برمز جديد")
                }
            }
        }
    }
}

@Composable
private fun LicenseInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MembershipStatusHeroCard(
    status: SubscriptionStatus,
    plan: SubscriptionPlan,
    trialDaysLeft: Int,
    activeDaysLeft: Int?,
    expiresAtMillis: Long?,
    isExpired: Boolean,
    activatedCode: String,
    isAdmin: Boolean
) {
    val isActiveTrial = status == SubscriptionStatus.TRIAL && trialDaysLeft > 0
    val isActivePaid = !isAdmin && status == SubscriptionStatus.ACTIVE && !isExpired
    val gradientColors = when {
        isAdmin || isActivePaid -> listOf(EmeraldDeep, EmeraldPrimary)
        isActiveTrial -> listOf(EmeraldDeep, AmberGold)
        isExpired -> listOf(Color(0xFF7D2E2E), AmberGold)
        status == SubscriptionStatus.PENDING -> listOf(AmberGold, EmeraldDeep)
        else -> listOf(EmeraldDeep, MaterialTheme.colorScheme.tertiary)
    }
    val expiryFormatted = remember(expiresAtMillis) {
        expiresAtMillis?.let {
            SimpleDateFormat("yyyy/MM/dd", Locale.US).format(java.util.Date(it))
        }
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
                                    isAdmin || isActivePaid -> Icons.Rounded.Verified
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
                                isActivePaid -> "اشتراك Pro مفعّل • ${plan.arabicTitle}"
                                isExpired -> "انتهت صلاحية اشتراكك السابق"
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
                                isAdmin -> "لديك صلاحية كاملة لتوليد دفعات الرموز، إدارتها، وتفعيل حسابات الأساتذة."
                                isActivePaid -> {
                                    val codeNote = if (activatedCode.isNotBlank()) "رمز: $activatedCode • " else ""
                                    val expNote = if (expiryFormatted != null) "صالح إلى: $expiryFormatted" else "تفعيل مفتوح"
                                    "$codeNote$expNote — جميع المزايا والتصدير مفعّلة."
                                }
                                isExpired -> "أدخل رمز تجديد جديد أو أرسل وصل دفع لتمديد صلاحية Pro فوراً."
                                isActiveTrial -> "جميع مزايا OstoraDz Pro وتوليد الذكاء الاصطناعي وتصدير PDF و Word مفتوحة لك مجاناً لمدة 3 أيام."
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
                } else if (isActivePaid && activeDaysLeft != null && plan.durationDays > 0) {
                    val denom = plan.durationDays.coerceAtLeast(1).toFloat()
                    val progress = (activeDaysLeft.toFloat() / denom).coerceIn(0.05f, 1f)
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
                            text = "متبقي $activeDaysLeft يوم في اشتراكك الحالي",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.9f)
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
    val borderColor = if (selected) AmberGold else MaterialTheme.colorScheme.outlineVariant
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

private fun readClipboardText(context: Context): String {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return ""
    val item = clipboard.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0) ?: return ""
    return item.coerceToText(context)?.toString().orEmpty()
}

private fun shareCodeRequestToAdmin(
    context: Context,
    profile: TeacherProfile?,
    userEmail: String,
    plan: SubscriptionPlan,
    supportContact: String
) {
    val teacherName = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"
    val school = profile?.schoolName?.ifBlank { "متوسطة" } ?: "متوسطة"
    val wilaya = profile?.wilaya?.ifBlank { "الجزائر" } ?: "الجزائر"
    val text = buildString {
        appendLine("السلام عليكم، أرجو تزويدي برمز تفعيل تطبيق OstoraDz Pro:")
        appendLine("• الأستاذ(ة): $teacherName")
        appendLine("• البريد: ${userEmail.ifBlank { "—" }}")
        appendLine("• المؤسسة: $school ($wilaya)")
        appendLine("• الباقة المطلوبة: ${plan.arabicTitle} (${plan.priceDzd} دج)")
        if (supportContact.isNotBlank()) {
            append("• جهة التواصل: $supportContact")
        }
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "طلب رمز تفعيل من الإدارة"))
}

private fun shareActivationCertificateText(
    context: Context,
    profile: TeacherProfile?,
    userEmail: String,
    plan: SubscriptionPlan
) {
    val dateFmt = SimpleDateFormat("yyyy/MM/dd", Locale.US)
    val expires = profile?.expiresAt?.toDate()?.let { dateFmt.format(it) } ?: "تفعيل مفتوح"
    val text = buildString {
        appendLine("بطاقة تفعيل OstoraDz Pro الرسمية:")
        appendLine("• الأستاذ(ة): ${profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"}")
        if (userEmail.isNotBlank()) appendLine("• البريد: $userEmail")
        appendLine("• الباقة: ${plan.arabicTitle}")
        appendLine("• رمز التفعيل: ${profile?.activatedCode?.ifBlank { "تفعيل مباشر" } ?: "تفعيل مباشر"}")
        append("• صالح إلى غاية: $expires")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "مشاركة بطاقة التفعيل"))
}
