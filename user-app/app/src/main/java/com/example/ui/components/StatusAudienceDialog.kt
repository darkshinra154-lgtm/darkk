package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.StatusViewerDto
import com.example.core.V4ApiClient
import com.example.data.PublicProfile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StatusAudienceDialog(
    initialPrivacy: String,
    directory: List<PublicProfile>,
    isRtl: Boolean,
    onSave: (privacy: String, audienceUids: List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var privacy by remember { mutableStateOf(initialPrivacy.ifBlank { "contacts" }) }
    val selected = remember { mutableStateListOf<String>() }
    val modes = listOf(
        "everyone" to (if (isRtl) "الجميع" else "Everyone"),
        "contacts" to (if (isRtl) "جهات اتصالي" else "My Contacts"),
        "contacts_except" to (if (isRtl) "جهات اتصالي باستثناء..." else "Contacts except..."),
        "only" to (if (isRtl) "مشاركة فقط مع..." else "Only share with..."),
        "nobody" to (if (isRtl) "لا أحد (خاصة)" else "Only me")
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text(if (isRtl) "خصوصية جمهور الحالة" else "Status Audience", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                modes.forEach { (key, label) ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { privacy = key }.padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = privacy == key, onClick = { privacy = key })
                        Text(label)
                    }
                }
                if ((privacy == "contacts_except" || privacy == "only") && directory.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(if (isRtl) "اختر المستخدمين:" else "Select users:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    LazyColumn(modifier = Modifier.fillMaxWidth().height(160.dp)) {
                        items(directory, key = { it.userId }) { p ->
                            val isSel = p.userId in selected
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    if (isSel) selected.remove(p.userId) else selected.add(p.userId)
                                },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = isSel, onCheckedChange = {
                                    if (it) { if (p.userId !in selected) selected.add(p.userId) } else selected.remove(p.userId)
                                })
                                Text(p.displayName, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(privacy, selected.toList()) }) { Text(if (isRtl) "حفظ" else "Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isRtl) "إلغاء" else "Cancel") }
        }
    )
}

@Composable
fun StatusViewersDialog(
    statusId: String,
    v4Api: V4ApiClient,
    isRtl: Boolean,
    onDismiss: () -> Unit
) {
    var viewers by remember { mutableStateOf<List<StatusViewerDto>>(emptyList()) }
    val fmt = remember { SimpleDateFormat("HH:mm · MM/dd", Locale.getDefault()) }

    LaunchedEffect(statusId) {
        runCatching { viewers = v4Api.getStatusViewers(statusId) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        icon = { Icon(Icons.Outlined.Visibility, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("${if (isRtl) "المشاهدون" else "Viewers"} (${viewers.size})", fontWeight = FontWeight.Bold) },
        text = {
            if (viewers.isEmpty()) {
                Text(if (isRtl) "لا توجد مشاهدات بعد." else "No viewers yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth().height(220.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(viewers, key = { it.userId }) { v ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            InitialsAvatar(name = v.displayName, colorHex = v.avatarColorHex, size = 38.dp)
                            Column(Modifier.weight(1f)) {
                                Text(v.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(fmt.format(Date(v.viewedAt)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(if (isRtl) "إغلاق" else "Close") }
        }
    )
}
