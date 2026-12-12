package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.auth.AuthManager
import kotlinx.coroutines.CoroutineScope

@Composable
internal fun EmailLinkAuthForm(
    isSignUpMode: Boolean,
    pendingTeacherName: String,
    scope: CoroutineScope,
    isBusy: Boolean,
    onBusyChange: (Boolean) -> Unit,
    onAuthSuccess: () -> Unit,
    onOpenForgotPassword: () -> Unit
) {
    val context = LocalContext.current
    var email by remember { mutableStateOf(AuthManager.getSavedPendingEmail(context)) }
    var emailLink by remember { mutableStateOf("") }
    var showLinkField by remember { mutableStateOf(email.isNotBlank()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    val sendLinkAction: () -> Unit = {
        if (!isBusy) {
            errorMessage = null
            infoMessage = null
            if (isSignUpMode) {
                AuthManager.savePendingTeacherName(context, pendingTeacherName)
            }
            onBusyChange(true)
            AuthManager.sendEmailSignInLink(
                context = context,
                email = email,
                scope = scope,
                onLinkSent = { msg ->
                    onBusyChange(false)
                    infoMessage = msg
                    showLinkField = true
                },
                onError = { msg ->
                    onBusyChange(false)
                    errorMessage = msg
                }
            )
        }
    }

    val completeLinkAction: () -> Unit = {
        if (!isBusy) {
            errorMessage = null
            if (isSignUpMode) {
                AuthManager.savePendingTeacherName(context, pendingTeacherName)
            }
            onBusyChange(true)
            AuthManager.completeEmailLinkSignIn(
                context = context,
                email = email,
                emailLink = emailLink,
                scope = scope,
                onSuccess = {
                    onBusyChange(false)
                    onAuthSuccess()
                },
                onError = { msg ->
                    onBusyChange(false)
                    errorMessage = msg
                }
            )
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(
                if (isSignUpMode) R.string.auth_email_signup_helper else R.string.auth_email_helper
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = email,
            onValueChange = {
                email = it.take(254)
                errorMessage = null
            },
            label = { Text(stringResource(R.string.auth_reset_email_label)) },
            placeholder = { Text(stringResource(R.string.auth_reset_email_placeholder)) },
            leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
            singleLine = true,
            enabled = !isBusy,
            isError = errorMessage != null,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = if (showLinkField) ImeAction.Next else ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onDone = { if (!showLinkField) sendLinkAction() }
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("email_auth_input")
        )

        AnimatedVisibility(visible = showLinkField) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = emailLink,
                    onValueChange = {
                        emailLink = it.take(1000)
                        errorMessage = null
                    },
                    label = { Text(stringResource(R.string.auth_email_link_label)) },
                    placeholder = { Text(stringResource(R.string.auth_email_link_placeholder)) },
                    leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
                    singleLine = true,
                    enabled = !isBusy,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { completeLinkAction() }
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("email_link_paste_input")
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        AuthFeedbackBanner(errorMessage = errorMessage, infoMessage = infoMessage)

        val completingLink = showLinkField && emailLink.isNotBlank()
        Button(
            onClick = if (completingLink) completeLinkAction else sendLinkAction,
            enabled = !isBusy && email.isNotBlank(),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .testTag(
                    if (completingLink) "complete_email_link_button"
                    else "send_email_link_button"
                )
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.5.dp
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.auth_reset_sending),
                    style = MaterialTheme.typography.titleMedium
                )
            } else {
                Icon(
                    imageVector = if (completingLink) Icons.Rounded.Link else Icons.Rounded.Email,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = when {
                        completingLink && isSignUpMode -> stringResource(R.string.auth_email_signup_complete)
                        completingLink -> stringResource(R.string.auth_email_complete)
                        isSignUpMode -> stringResource(R.string.auth_email_signup_send_link)
                        else -> stringResource(R.string.auth_email_send_link)
                    },
                    style = MaterialTheme.typography.titleSmall
                )
            }
        }

        if (!showLinkField) {
            TextButton(
                onClick = { showLinkField = true },
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("toggle_email_link_field_button")
            ) {
                Text(
                    text = stringResource(R.string.auth_email_have_link),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        if (!isSignUpMode) {
            TextButton(
                onClick = onOpenForgotPassword,
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("email_tab_forgot_password_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.LockReset,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.auth_forgot_password),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
internal fun PhoneOtpAuthForm(
    isSignUpMode: Boolean,
    pendingTeacherName: String,
    scope: CoroutineScope,
    isBusy: Boolean,
    onBusyChange: (Boolean) -> Unit,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    var phoneInput by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    val sendCodeAction: () -> Unit = {
        if (!isBusy) {
            errorMessage = null
            infoMessage = null
            if (isSignUpMode) {
                AuthManager.savePendingTeacherName(context, pendingTeacherName)
            }
            onBusyChange(true)
            AuthManager.sendPhoneVerificationCode(
                context = context,
                phoneInput = phoneInput,
                scope = scope,
                onCodeSent = { verId, normalized ->
                    onBusyChange(false)
                    verificationId = verId
                    phoneInput = normalized
                    infoMessage = context.getString(R.string.auth_phone_code_sent)
                },
                onAutoVerified = {
                    onBusyChange(false)
                    onAuthSuccess()
                },
                onError = { msg ->
                    onBusyChange(false)
                    errorMessage = msg
                }
            )
        }
    }

    val verifyOtpAction: () -> Unit = {
        val verId = verificationId
        if (!isBusy && verId != null) {
            errorMessage = null
            if (isSignUpMode) {
                AuthManager.savePendingTeacherName(context, pendingTeacherName)
            }
            onBusyChange(true)
            AuthManager.verifyPhoneOtpCode(
                context = context,
                verificationId = verId,
                smsCode = otpCode,
                scope = scope,
                onSuccess = {
                    onBusyChange(false)
                    onAuthSuccess()
                },
                onError = { msg ->
                    onBusyChange(false)
                    errorMessage = msg
                }
            )
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(
                if (isSignUpMode) R.string.auth_phone_signup_helper else R.string.auth_phone_helper
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(14.dp))

        OutlinedTextField(
            value = phoneInput,
            onValueChange = {
                phoneInput = it.filter { ch -> ch.isDigit() || ch == '+' || ch == ' ' || ch == '-' }.take(20)
                errorMessage = null
            },
            label = { Text(stringResource(R.string.auth_phone_label)) },
            placeholder = { Text(stringResource(R.string.auth_phone_placeholder)) },
            leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
            singleLine = true,
            enabled = !isBusy && verificationId == null,
            isError = errorMessage != null && verificationId == null,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onDone = { if (verificationId == null) sendCodeAction() }
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("phone_auth_input")
        )

        AnimatedVisibility(visible = verificationId != null) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = otpCode,
                    onValueChange = {
                        otpCode = it.filter(Char::isDigit).take(6)
                        errorMessage = null
                    },
                    label = { Text(stringResource(R.string.auth_phone_otp_label)) },
                    placeholder = { Text(stringResource(R.string.auth_phone_otp_placeholder)) },
                    leadingIcon = { Icon(Icons.Rounded.Pin, contentDescription = null) },
                    singleLine = true,
                    enabled = !isBusy,
                    isError = errorMessage != null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { verifyOtpAction() }
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("phone_otp_input")
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        AuthFeedbackBanner(errorMessage = errorMessage, infoMessage = infoMessage)

        Button(
            onClick = if (verificationId == null) sendCodeAction else verifyOtpAction,
            enabled = !isBusy && if (verificationId == null) phoneInput.isNotBlank() else otpCode.length == 6,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .testTag(if (verificationId == null) "send_phone_otp_button" else "verify_phone_otp_button")
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.5.dp
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(
                        if (isSignUpMode) R.string.auth_signing_up else R.string.auth_signing_in
                    ),
                    style = MaterialTheme.typography.titleMedium
                )
            } else {
                Icon(
                    imageVector = if (verificationId == null) Icons.Rounded.Sms else Icons.Rounded.Pin,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = when {
                        verificationId == null -> stringResource(R.string.auth_phone_send_code)
                        isSignUpMode -> stringResource(R.string.auth_phone_signup_verify_code)
                        else -> stringResource(R.string.auth_phone_verify_code)
                    },
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }

        if (verificationId != null) {
            Spacer(Modifier.height(4.dp))
            TextButton(
                onClick = {
                    verificationId = null
                    otpCode = ""
                    infoMessage = null
                    errorMessage = null
                },
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("change_phone_number_button")
            ) {
                Text(
                    text = stringResource(R.string.auth_phone_change_number),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
internal fun AuthFeedbackBanner(
    errorMessage: String?,
    infoMessage: String?
) {
    AnimatedVisibility(visible = errorMessage != null) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        ) {
            Text(
                text = errorMessage.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(10.dp)
            )
        }
    }

    AnimatedVisibility(visible = infoMessage != null) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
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
                    text = infoMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}
