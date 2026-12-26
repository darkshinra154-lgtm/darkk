package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.GroupPermissionsDto
import com.example.core.V3ApiClient
import kotlinx.coroutines.launch

@Composable
fun GroupPermissionsDialog(
    conversationId: String,
    v3Api: V3ApiClient,
    isAdmin: Boolean,
    isRtl: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var perms by remember { mutableStateOf(GroupPermissionsDto()) }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(conversationId) {
        runCatching { perms = v3Api.getGroupPermissions(conversationId) }
        loading = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                if (isRtl) "صلاحيات المجموعة التفصيلية" else "Granular Group Permissions",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            if (loading) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    CircularProgressIndicator()
                }
            } else {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PermToggle(if (isRtl) "إرسال رسائل نصية" else "Send text messages", perms.sendMessages, isAdmin) {
                        perms = perms.copy(sendMessages = it)
                    }
                    PermToggle(if (isRtl) "إرسال الصور" else "Send images", perms.sendImages, isAdmin) {
                        perms = perms.copy(sendImages = it)
                    }
                    PermToggle(if (isRtl) "إرسال الفيديو" else "Send videos", perms.sendVideos, isAdmin) {
                        perms = perms.copy(sendVideos = it)
                    }
                    PermToggle(if (isRtl) "إرسال المستندات" else "Send documents", perms.sendDocs, isAdmin) {
                        perms = perms.copy(sendDocs = it)
                    }
                    PermToggle(if (isRtl) "إرسال الروابط" else "Send links", perms.sendLinks, isAdmin) {
                        perms = perms.copy(sendLinks = it)
                    }
                    PermToggle(if (isRtl) "إرسال الملصقات/GIF" else "Send stickers/GIFs", perms.sendStickers, isAdmin) {
                        perms = perms.copy(sendStickers = it)
                    }
                    PermToggle(if (isRtl) "إنشاء الاستطلاعات" else "Create polls", perms.sendPolls, isAdmin) {
                        perms = perms.copy(sendPolls = it)
                    }
                    PermToggle(if (isRtl) "إنشاء الفعاليات" else "Create events", perms.createEvents, isAdmin) {
                        perms = perms.copy(createEvents = it)
                    }
                    PermToggle(if (isRtl) "تثبيت الرسائل" else "Pin messages", perms.pinMessages, isAdmin) {
                        perms = perms.copy(pinMessages = it)
                    }
                    PermToggle(if (isRtl) "حذف رسائل الآخرين" else "Delete others' messages", perms.deleteOthers, isAdmin) {
                        perms = perms.copy(deleteOthers = it)
                    }
                    PermToggle(if (isRtl) "تعديل معلومات المجموعة" else "Edit group info", perms.editInfo, isAdmin) {
                        perms = perms.copy(editInfo = it)
                    }
                    PermToggle(if (isRtl) "إضافة أعضاء" else "Add members", perms.addMembers, isAdmin) {
                        perms = perms.copy(addMembers = it)
                    }
                    PermToggle(if (isRtl) "بدء المكالمات" else "Start calls", perms.startCalls, isAdmin) {
                        perms = perms.copy(startCalls = it)
                    }
                    if (isAdmin) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    runCatching { v3Api.shareRecentHistory(conversationId, 20) }
                                        .onSuccess { c ->
                                            Toast.makeText(
                                                context,
                                                if (isRtl) "تمت مشاركة آخر $c رسالة" else "Shared last $c messages",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                        .onFailure { Toast.makeText(context, it.localizedMessage ?: "Failed", Toast.LENGTH_SHORT).show() }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (isRtl) "مشاركة آخر 20 رسالة للأعضاء الجدد" else "Share last 20 messages to new members")
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (isAdmin) {
                TextButton(
                    enabled = !saving && !loading,
                    onClick = {
                        scope.launch {
                            saving = true
                            runCatching { v3Api.updateGroupPermissions(conversationId, perms) }
                                .onSuccess {
                                    Toast.makeText(context, if (isRtl) "تم تحديث الصلاحيات" else "Permissions updated", Toast.LENGTH_SHORT).show()
                                    onDismiss()
                                }
                                .onFailure { Toast.makeText(context, it.localizedMessage ?: "Failed", Toast.LENGTH_SHORT).show() }
                            saving = false
                        }
                    }
                ) { Text(if (isRtl) "حفظ" else "Save") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isRtl) "إغلاق" else "Close") }
        }
    )
}

@Composable
private fun PermToggle(label: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, enabled = enabled, onCheckedChange = onChange)
    }
}
