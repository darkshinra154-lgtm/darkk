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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.example.core.CustomChatListDto
import com.example.core.V3ApiClient
import com.example.data.Conversation
import kotlinx.coroutines.launch

@Composable
fun CustomChatListsDialog(
    v3Api: V3ApiClient,
    conversations: List<Conversation>,
    isRtl: Boolean,
    onDismiss: () -> Unit,
    onChanged: (List<CustomChatListDto>) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var lists by remember { mutableStateOf<List<CustomChatListDto>>(emptyList()) }
    var newName by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    fun reload() {
        scope.launch {
            runCatching {
                val res = v3Api.getChatLists()
                lists = res
                onChanged(res)
            }
        }
    }

    LaunchedEffect(Unit) { reload() }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text(if (isRtl) "القوائم المخصصة" else "Custom Chat Lists", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text(if (isRtl) "اسم القائمة (مثل: العمل)" else "List name (e.g. Work)") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (conversations.isNotEmpty()) {
                    Text(
                        if (isRtl) "اختر المحادثات للقائمة:" else "Select chats for this list:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    conversations.take(12).forEach { conv ->
                        val checked = conv.id in selectedIds
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    selectedIds = if (it) selectedIds + conv.id else selectedIds - conv.id
                                }
                            )
                            Text(conv.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                        }
                    }
                }
                if (lists.isNotEmpty()) {
                    Text(
                        if (isRtl) "القوائم الحالية:" else "Existing lists:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    lists.forEach { lst ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(lst.name, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${lst.conversationIds.size} ${if (isRtl) "محادثة" else "chats"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = {
                                scope.launch {
                                    runCatching { v3Api.deleteChatList(lst.id); reload() }
                                }
                            }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = if (isRtl) "حذف" else "Delete", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = newName.isNotBlank(),
                onClick = {
                    scope.launch {
                        runCatching {
                            v3Api.createChatList(newName, selectedIds.toList())
                            newName = ""
                            selectedIds = emptySet()
                            reload()
                        }.onFailure { Toast.makeText(context, it.localizedMessage ?: "Failed", Toast.LENGTH_SHORT).show() }
                    }
                }
            ) { Text(if (isRtl) "إنشاء قائمة" else "Create List") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (isRtl) "إغلاق" else "Close") } }
    )
}
