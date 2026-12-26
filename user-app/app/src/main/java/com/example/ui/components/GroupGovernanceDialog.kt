package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.GroupModLogDto
import com.example.core.V4ApiClient
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GroupGovernanceDialog(
    conversationId: String,
    initialSlowModeSeconds: Int,
    v4Api: V4ApiClient,
    isRtl: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val presets = listOf(0, 10, 30, 60, 300)
    var slowMode by remember { mutableIntStateOf(initialSlowModeSeconds) }
    var logs by remember { mutableStateOf<List<GroupModLogDto>>(emptyList()) }
    val fmt = remember { SimpleDateFormat("MM/dd HH:mm", Locale.getDefault()) }

    LaunchedEffect(conversationId) {
        runCatching { logs = v4Api.getGroupModerationLogs(conversationId) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        icon = { Icon(Icons.Outlined.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text(if (isRtl) "الوضع البطيء وسجل الإشراف" else "Slow Mode & Mod Log", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (isRtl) "المدة الفاصلة بين رسائل الأعضاء غير المشرفين" else "Cooldown between messages for non-admins",
                    style = MaterialTheme.typography.labelMedium
                )
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.forEach { sec ->
                        val label = when (sec) {
                            0 -> if (isRtl) "معطل" else "Off"
                            300 -> if (isRtl) "5 د" else "5m"
                            else -> if (isRtl) "${sec} ث" else "${sec}s"
                        }
                        FilterChip(
                            selected = slowMode == sec,
                            onClick = {
                                slowMode = sec
                                scope.launch {
                                    runCatching { v4Api.setGroupSlowMode(conversationId, sec) }
                                        .onSuccess {
                                            Toast.makeText(context, if (isRtl) "تم تحديث الوضع البطيء" else "Slow mode updated", Toast.LENGTH_SHORT).show()
                                        }
                                        .onFailure {
                                            Toast.makeText(context, it.localizedMessage ?: "Error", Toast.LENGTH_SHORT).show()
                                        }
                                }
                            },
                            label = { Text(label) }
                        )
                    }
                }
                HorizontalDivider()
                Text(if (isRtl) "سجل إجراءات الإشراف" else "Moderation Audit Log", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                if (logs.isEmpty()) {
                    Text(
                        if (isRtl) "لا توجد إجراءات مسجلة حتى الآن." else "No moderation events recorded yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth().height(180.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(logs, key = { it.id }) { log ->
                            Column {
                                Text("${log.action} · ${log.targetName}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${log.detail} (${fmt.format(Date(log.createdAt))})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(2.dp))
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
