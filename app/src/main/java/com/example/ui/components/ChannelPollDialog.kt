package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Poll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun ChannelPollDialog(
    isRtl: Boolean,
    onCreate: (question: String, options: List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var question by remember { mutableStateOf("") }
    var opt1 by remember { mutableStateOf("") }
    var opt2 by remember { mutableStateOf("") }
    var opt3 by remember { mutableStateOf("") }

    val options = listOf(opt1, opt2, opt3).map { it.trim() }.filter { it.isNotEmpty() }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        icon = { Icon(Icons.Outlined.Poll, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text(if (isRtl) "استطلاع جديد في القناة" else "New Channel Poll", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    label = { Text(if (isRtl) "سؤال الاستطلاع" else "Poll question") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = opt1, onValueChange = { opt1 = it }, label = { Text(if (isRtl) "الخيار 1" else "Option 1") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = opt2, onValueChange = { opt2 = it }, label = { Text(if (isRtl) "الخيار 2" else "Option 2") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = opt3, onValueChange = { opt3 = it }, label = { Text(if (isRtl) "الخيار 3 (اختياري)" else "Option 3 (optional)") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(
                enabled = question.isNotBlank() && options.size >= 2,
                onClick = { onCreate(question.trim(), options) }
            ) { Text(if (isRtl) "نشر" else "Post") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isRtl) "إلغاء" else "Cancel") }
        }
    )
}
