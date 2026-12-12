package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.auth.AuthManager
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberGoldLight
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Top-level mode: 0 = تسجيل الدخول (Sign In), 1 = التسجيل (Sign Up)
    var authMode by rememberSaveable { mutableIntStateOf(0) }
    // Auth method within each mode: 0 = الحساب الإلكتروني (Email), 1 = الهاتف (Phone)
    var authMethod by rememberSaveable { mutableIntStateOf(0) }
    var signupTeacherName by rememberSaveable { mutableStateOf("") }

    var isSigningIn by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var isResetPasswordMode by remember { mutableStateOf(false) }
    var resetEmail by remember { mutableStateOf("") }
    var isSendingReset by remember { mutableStateOf(false) }
    var resetErrorMessage by remember { mutableStateOf<String?>(null) }
    var resetSuccessMessage by remember { mutableStateOf<String?>(null) }

    val isSignUpMode = authMode == 1
    val isBusy = isSigningIn || isSendingReset

    BackHandler(enabled = isResetPasswordMode || authMode == 1) {
        if (!isBusy) {
            if (isResetPasswordMode) {
                isResetPasswordMode = false
                resetErrorMessage = null
                resetSuccessMessage = null
            } else if (authMode == 1) {
                authMode = 0
                errorMessage = null
            }
        }
    }

    val submitResetEmail: () -> Unit = {
        if (!isSendingReset) {
            resetErrorMessage = null
            resetSuccessMessage = null
            isSendingReset = true
            AuthManager.sendPasswordResetEmail(
                context = context,
                email = resetEmail,
                scope = scope,
                onSuccess = { msg ->
                    isSendingReset = false
                    resetSuccessMessage = msg
                },
                onError = { msg ->
                    isSendingReset = false
                    resetErrorMessage = msg
                }
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AuthHeroHeader()

            Surface(
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = (-28).dp)
                    .testTag("auth_main_sheet")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                            .padding(horizontal = 22.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .width(40.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )

                        Spacer(Modifier.height(18.dp))

                        AnimatedContent(
                            targetState = isResetPasswordMode,
                            transitionSpec = {
                                fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) togetherWith
                                    fadeOut(spring(stiffness = Spring.StiffnessMedium))
                            },
                            label = "auth_mode_switch"
                        ) { resetMode ->
                            if (resetMode) {
                                ResetPasswordView(
                                    resetEmail = resetEmail,
                                    onResetEmailChange = {
                                        resetEmail = it.take(254)
                                        resetErrorMessage = null
                                    },
                                    isSendingReset = isSendingReset,
                                    resetErrorMessage = resetErrorMessage,
                                    resetSuccessMessage = resetSuccessMessage,
                                    onSubmit = submitResetEmail,
                                    onBackToSignIn = {
                                        isResetPasswordMode = false
                                        resetErrorMessage = null
                                        resetSuccessMessage = null
                                    }
                                )
                            } else {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    // 1. Primary First-Page Switcher: تسجيل الدخول | التسجيل
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(4.dp),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            AuthTopModeTab(
                                                label = stringResource(R.string.auth_mode_login),
                                                icon = Icons.Rounded.Login,
                                                selected = !isSignUpMode,
                                                enabled = !isBusy,
                                                onClick = {
                                                    authMode = 0
                                                    errorMessage = null
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("auth_mode_login_tab")
                                            )
                                            AuthTopModeTab(
                                                label = stringResource(R.string.auth_mode_signup),
                                                icon = Icons.Rounded.PersonAdd,
                                                selected = isSignUpMode,
                                                enabled = !isBusy,
                                                onClick = {
                                                    authMode = 1
                                                    errorMessage = null
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("auth_mode_signup_tab")
                                            )
                                        }
                                    }

                                    Spacer(Modifier.height(18.dp))

                                    Text(
                                        text = if (isSignUpMode) {
                                            "إنشاء حساب أستاذ جديد"
                                        } else {
                                            "تسجيل الدخول إلى حسابك"
                                        },
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center
                                    )

                                    Spacer(Modifier.height(6.dp))

                                    Text(
                                        text = if (isSignUpMode) {
                                            "سجّل بالحساب الإلكتروني أو برقم الهاتف وابدأ فترة تجريبية مجانية لمدة 3 أيام"
                                        } else {
                                            "ادخل بحسابك الإلكتروني أو رقم هاتفك — تبقى داخل التطبيق تلقائياً حتى تسجيل الخروج"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )

                                    Spacer(Modifier.height(18.dp))

                                    // Optional teacher display name on Sign Up
                                    AnimatedVisibility(visible = isSignUpMode) {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            OutlinedTextField(
                                                value = signupTeacherName,
                                                onValueChange = { signupTeacherName = it.take(100) },
                                                label = { Text(stringResource(R.string.auth_signup_name_label)) },
                                                placeholder = { Text(stringResource(R.string.auth_signup_name_placeholder)) },
                                                leadingIcon = { Icon(Icons.Rounded.Badge, contentDescription = null) },
                                                singleLine = true,
                                                enabled = !isBusy,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("signup_teacher_name_input")
                                            )
                                            Spacer(Modifier.height(14.dp))
                                        }
                                    }

                                    // 2. Method Selector: الحساب الإلكتروني | الهاتف
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        AuthMethodSelectorCard(
                                            icon = Icons.Rounded.Email,
                                            label = stringResource(R.string.auth_tab_email),
                                            selected = authMethod == 0,
                                            enabled = !isBusy,
                                            onClick = {
                                                authMethod = 0
                                                errorMessage = null
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("auth_tab_email")
                                        )
                                        AuthMethodSelectorCard(
                                            icon = Icons.Rounded.Phone,
                                            label = stringResource(R.string.auth_tab_phone),
                                            selected = authMethod == 1,
                                            enabled = !isBusy,
                                            onClick = {
                                                authMethod = 1
                                                errorMessage = null
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("auth_tab_phone")
                                        )
                                    }

                                    Spacer(Modifier.height(16.dp))

                                    AuthFeedbackBanner(errorMessage = errorMessage, infoMessage = null)

                                    // 3. Active Auth Method Panel
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            if (authMethod == 0) {
                                                // Email Method: Email Verification Link Sign In / Sign Up
                                                EmailLinkAuthForm(
                                                    isSignUpMode = isSignUpMode,
                                                    pendingTeacherName = signupTeacherName,
                                                    scope = scope,
                                                    isBusy = isBusy,
                                                    onBusyChange = { isSigningIn = it },
                                                    onAuthSuccess = onAuthSuccess,
                                                    onOpenForgotPassword = {
                                                        resetErrorMessage = null
                                                        resetSuccessMessage = null
                                                        isResetPasswordMode = true
                                                    }
                                                )
                                            } else {
                                                // Phone Method: SMS OTP Sign Up / Sign In
                                                PhoneOtpAuthForm(
                                                    isSignUpMode = isSignUpMode,
                                                    pendingTeacherName = signupTeacherName,
                                                    scope = scope,
                                                    isBusy = isBusy,
                                                    onBusyChange = { isSigningIn = it },
                                                    onAuthSuccess = onAuthSuccess
                                                )
                                            }
                                        }
                                    }

                                    Spacer(Modifier.height(12.dp))

                                    // Quick toggle between Sign In and Sign Up
                                    TextButton(
                                        onClick = {
                                            authMode = if (isSignUpMode) 0 else 1
                                            errorMessage = null
                                        },
                                        enabled = !isBusy,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("auth_switch_mode_button")
                                    ) {
                                        Text(
                                            text = if (isSignUpMode) {
                                                "لديك حساب بالفعل؟ تسجيل الدخول"
                                            } else {
                                                "ليس لديك حساب بعد؟ إنشاء حساب جديد"
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    Spacer(Modifier.height(4.dp))

                                    // Persistent Session & Cloud Sync Footer
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.VerifiedUser,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = stringResource(R.string.auth_sync_note),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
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
private fun AuthTopModeTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) EmeraldPrimary else Color.Transparent,
        shadowElevation = if (selected) 2.dp else 0.dp,
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) AmberGoldLight else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AuthHeroHeader() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF06291D),
                        EmeraldDeep,
                        EmeraldPrimary
                    )
                )
            )
            .drawBehind {
                val arcColor = Color(0xFFE7B64C).copy(alpha = 0.14f)
                val gridColor = Color.White.copy(alpha = 0.06f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFE7B64C).copy(alpha = 0.18f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.85f, size.height * 0.2f),
                        radius = size.width * 0.6f
                    ),
                    radius = size.width * 0.6f,
                    center = Offset(size.width * 0.85f, size.height * 0.2f)
                )
                drawCircle(
                    color = arcColor,
                    radius = size.width * 0.42f,
                    center = Offset(size.width * 0.12f, size.height * 0.15f),
                    style = Stroke(width = 1.5.dp.toPx())
                )
                drawCircle(
                    color = arcColor,
                    radius = size.width * 0.28f,
                    center = Offset(size.width * 0.92f, size.height * 0.78f),
                    style = Stroke(width = 1.dp.toPx())
                )
                val step = 28.dp.toPx()
                var x = step
                while (x < size.width) {
                    var y = step
                    while (y < size.height) {
                        drawCircle(color = gridColor, radius = 1.2.dp.toPx(), center = Offset(x, y))
                        y += step
                    }
                    x += step
                }
            }
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_hero_math_studio_1795791917134),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.16f,
            modifier = Modifier.matchParentSize()
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 50.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = AmberGold.copy(alpha = 0.22f),
                border = BorderStroke(1.dp, AmberGoldLight.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = AmberGoldLight,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "3 أيام تجربة مجانية • التعليم المتوسط 1م–4م",
                        style = MaterialTheme.typography.labelMedium,
                        color = AmberGoldLight,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.1f),
                border = BorderStroke(2.dp, AmberGoldLight.copy(alpha = 0.7f)),
                shadowElevation = 6.dp,
                modifier = Modifier.size(76.dp)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(6.dp)) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_ostoradz_emblem),
                        contentDescription = stringResource(R.string.cd_app_logo),
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Text(
                text = "OstoraDz",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )

            Spacer(Modifier.height(4.dp))

            Text(
                text = stringResource(R.string.app_tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.88f),
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                HeroGlassPill(icon = Icons.Rounded.AutoAwesome, label = "مساعد ذكي")
                HeroGlassPill(icon = Icons.Rounded.PictureAsPdf, label = "تصدير PDF و Word")
                HeroGlassPill(icon = Icons.Rounded.CloudDone, label = "حفظ سحابي")
            }
        }
    }
}

@Composable
private fun HeroGlassPill(
    icon: ImageVector,
    label: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = AmberGoldLight,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AuthMethodSelectorCard(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier.heightIn(min = 52.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(19.dp)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ResetPasswordView(
    resetEmail: String,
    onResetEmailChange: (String) -> Unit,
    isSendingReset: Boolean,
    resetErrorMessage: String?,
    resetSuccessMessage: String?,
    onSubmit: () -> Unit,
    onBackToSignIn: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBackToSignIn,
                enabled = !isSendingReset,
                modifier = Modifier.testTag("reset_password_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back)
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.auth_reset_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Spacer(Modifier.height(10.dp))

        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(56.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.LockReset,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Text(
            text = stringResource(R.string.auth_reset_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(20.dp))

        OutlinedTextField(
            value = resetEmail,
            onValueChange = onResetEmailChange,
            label = { Text(stringResource(R.string.auth_reset_email_label)) },
            placeholder = { Text(stringResource(R.string.auth_reset_email_placeholder)) },
            leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
            singleLine = true,
            enabled = !isSendingReset,
            isError = resetErrorMessage != null,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { onSubmit() }),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("reset_email_input")
        )

        Spacer(Modifier.height(12.dp))

        AnimatedVisibility(visible = resetErrorMessage != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                Text(
                    text = resetErrorMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        AnimatedVisibility(visible = resetSuccessMessage != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .testTag("reset_success_banner")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MarkEmailRead,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = resetSuccessMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        Button(
            onClick = onSubmit,
            enabled = !isSendingReset && resetEmail.isNotBlank(),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = EmeraldPrimary,
                contentColor = Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .testTag("send_reset_email_button")
        ) {
            if (isSendingReset) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = Color.White,
                    strokeWidth = 2.5.dp
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.auth_reset_sending),
                    style = MaterialTheme.typography.titleMedium
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Email,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.auth_reset_send),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        TextButton(
            onClick = onBackToSignIn,
            enabled = !isSendingReset,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("back_to_sign_in_button")
        ) {
            Text(
                text = stringResource(R.string.auth_reset_back),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}
