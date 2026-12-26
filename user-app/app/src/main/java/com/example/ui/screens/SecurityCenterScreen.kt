package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.SecurityLogDto
import com.example.core.SecurityStatusDto
import com.example.core.V3ApiClient
import com.example.ui.components.IndigoHeroBanner
import com.example.ui.components.IndigoPillButton
import com.example.ui.components.IndigoSectionCard
import com.example.ui.components.IndigoStatusPill
import com.example.ui.components.formatTimestamp
import com.example.data.AppTimestamp
import com.example.ui.theme.DarkChatThemeDefaults
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurityCenterScreen(
    v3Api: V3ApiClient,
    isRtl: Boolean,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = DarkChatThemeDefaults.colors

    var loading by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf(SecurityStatusDto()) }
    var logs by remember { mutableStateOf<List<SecurityLogDto>>(emptyList()) }
    var pinInput by remember { mutableStateOf("") }
    var recoveryEmail by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    fun refresh() {
        scope.launch {
            loading = true
            runCatching {
                status = v3Api.getSecurityStatus()
                logs = v3Api.getSecurityLogs()
            }.onFailure {
                Toast.makeText(context, it.localizedMessage ?: "Failed", Toast.LENGTH_SHORT).show()
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) { refresh() }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("sec_back_btn")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = if (isRtl) "رجوع" else "Back")
                    }
                },
                title = { Text(if (isRtl) "مركز الأمان والتحقق" else "Security Center", fontWeight = FontWeight.Bold) }
            )
        }
    ) { innerPadding ->
        if (loading) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                IndigoHeroBanner(
                    title = if (status.twoFactorEnabled)
                        (if (isRtl) "التحقق بخطوتين مفعّل" else "2-Step Verification Active")
                    else
                        (if (isRtl) "عزّز حماية حسابك" else "Strengthen Your Account"),
                    subtitle = if (isRtl)
                        "سجل أحداث الأمان المسجلة: ${status.securityEventCount}"
                    else
                        "Recorded security events: ${status.securityEventCount}",
                    leadingIcon = Icons.Rounded.Security,
                    badgeText = if (status.twoFactorEnabled) (if (isRtl) "محمي" else "Protected") else (if (isRtl) "موصى به" else "Recommended")
                )
            }

            item {
                IndigoSectionCard(
                    title = if (isRtl) "التحقق بخطوتين (6 أرقام)" else "Two-Step Verification (6-digit PIN)",
                    subtitle = if (status.hasRecoveryEmail)
                        (if (isRtl) "بريد الاسترداد: ${status.recoveryEmailMasked}" else "Recovery: ${status.recoveryEmailMasked}")
                    else null
                ) {
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pinInput = it },
                        label = { Text(if (isRtl) "رمز PIN من 6 أرقام" else "6-digit PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth().testTag("sec_pin_input")
                    )
                    if (!status.twoFactorEnabled) {
                        OutlinedTextField(
                            value = recoveryEmail,
                            onValueChange = { recoveryEmail = it },
                            label = { Text(if (isRtl) "بريد الاسترداد (اختياري)" else "Recovery email (optional)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier.fillMaxWidth()
                        )
                        IndigoPillButton(
                            text = if (isRtl) "تفعيل التحقق بخطوتين" else "Enable 2-Step Verification",
                            icon = Icons.Outlined.Lock,
                            enabled = pinInput.length == 6 && !busy,
                            onClick = {
                                scope.launch {
                                    busy = true
                                    runCatching { v3Api.enable2fa(pinInput, recoveryEmail) }
                                        .onSuccess {
                                            pinInput = ""
                                            Toast.makeText(context, if (isRtl) "تم التفعيل بنجاح" else "2FA Enabled", Toast.LENGTH_SHORT).show()
                                            refresh()
                                        }
                                        .onFailure { Toast.makeText(context, it.localizedMessage ?: "Error", Toast.LENGTH_SHORT).show() }
                                    busy = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("sec_enable_2fa_btn")
                        )
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            IndigoPillButton(
                                text = if (isRtl) "تحقق" else "Verify",
                                icon = Icons.Rounded.CheckCircle,
                                enabled = pinInput.length == 6 && !busy,
                                onClick = {
                                    scope.launch {
                                        busy = true
                                        runCatching { v3Api.verify2fa(pinInput) }
                                            .onSuccess {
                                                Toast.makeText(context, if (isRtl) "الرمز صحيح ✓" else "PIN verified ✓", Toast.LENGTH_SHORT).show()
                                                pinInput = ""
                                            }
                                            .onFailure { Toast.makeText(context, it.localizedMessage ?: "Invalid PIN", Toast.LENGTH_SHORT).show() }
                                        busy = false
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                enabled = pinInput.length == 6 && !busy,
                                onClick = {
                                    scope.launch {
                                        busy = true
                                        runCatching { v3Api.disable2fa(pinInput) }
                                            .onSuccess {
                                                pinInput = ""
                                                Toast.makeText(context, if (isRtl) "تم تعطيل التحقق بخطوتين" else "2FA disabled", Toast.LENGTH_SHORT).show()
                                                refresh()
                                            }
                                            .onFailure { Toast.makeText(context, it.localizedMessage ?: "Error", Toast.LENGTH_SHORT).show() }
                                        busy = false
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text(if (isRtl) "تعطيل" else "Disable") }
                        }
                    }
                }
            }

            item {
                IndigoSectionCard(
                    title = if (isRtl) "حالة التشفير والخدمات" else "Honest Security Status"
                ) {
                    StatusLine(
                        label = if (isRtl) "التشفير الطرفي (E2EE)" else "End-to-End Encryption (E2EE)",
                        value = if (isRtl) "غير مطبّق" else "Not Implemented",
                        tint = MaterialTheme.colorScheme.error
                    )
                    StatusLine(
                        label = if (isRtl) "إشعارات الدفع (FCM)" else "Push Notifications (FCM)",
                        value = if (isRtl) "غير مطبّق (SSE/WorkManager)" else "Not Implemented (SSE)",
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                    StatusLine(
                        label = if (isRtl) "فحص روابط الاحتيال المحلي" else "Local Scam Link Alerts",
                        value = if (isRtl) "مفعّل محلياً" else "Active (On-Device)",
                        tint = colors.onlineDot
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            if (isRtl) "لا ندّعي وجود تشفير طرفي إلا عند تنفيذ بروتوكول Signal كامل ومختبر."
                            else "E2EE is honestly marked unimplemented until a full audited key protocol is added.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        if (isRtl) "سجل نشاط الأمان" else "Security Activity Log",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (logs.isEmpty()) {
                item {
                    IndigoSectionCard {
                        Text(
                            if (isRtl) "لا توجد أحداث أمنية مسجلة بعد." else "No security events yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(logs, key = { it.id }) { log ->
                    IndigoSectionCard {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(log.eventType, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                if (log.detail.isNotBlank()) {
                                    Text(log.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text(
                                formatTimestamp(AppTimestamp(log.createdAt)),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun StatusLine(label: String, value: String, tint: androidx.compose.ui.graphics.Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        IndigoStatusPill(text = value, accent = tint)
    }
}
