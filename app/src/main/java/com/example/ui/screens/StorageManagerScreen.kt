package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DataUsage
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.StorageSummaryDto
import com.example.core.V3ApiClient
import com.example.ui.components.IndigoEmptyState
import com.example.ui.components.IndigoHeroBanner
import com.example.ui.components.IndigoSectionCard
import com.example.ui.components.IndigoStatusPill
import java.util.Locale

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.2f MB", mb)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StorageManagerScreen(
    v3Api: V3ApiClient,
    isRtl: Boolean,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    var loading by remember { mutableStateOf(true) }
    var summary by remember { mutableStateOf(StorageSummaryDto()) }

    LaunchedEffect(Unit) {
        runCatching { summary = v3Api.getStorageSummary() }
            .onFailure { Toast.makeText(context, it.localizedMessage ?: "Failed", Toast.LENGTH_SHORT).show() }
        loading = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("storage_back_btn")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = if (isRtl) "رجوع" else "Back")
                    }
                },
                title = { Text(if (isRtl) "إدارة التخزين والوسائط" else "Storage & Media", fontWeight = FontWeight.Bold) }
            )
        }
    ) { innerPadding ->
        if (loading) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val maxBytes = summary.perChat.maxOfOrNull { it.estimatedBytes }?.coerceAtLeast(1L) ?: 1L
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                IndigoHeroBanner(
                    title = formatBytes(summary.totalEstimatedBytes),
                    subtitle = if (isRtl)
                        "المرفقات المرفوعة: ${summary.uploadsCount} (${formatBytes(summary.uploadsBytes)})"
                    else
                        "Uploaded files: ${summary.uploadsCount} (${formatBytes(summary.uploadsBytes)})",
                    leadingIcon = Icons.Outlined.DataUsage,
                    badgeText = if (isRtl) "إجمالي الاستهلاك التقديري" else "Estimated Usage"
                )
            }

            if (summary.perChat.isEmpty()) {
                item {
                    IndigoEmptyState(
                        icon = Icons.Outlined.FolderZip,
                        title = if (isRtl) "لا توجد بيانات محادثات" else "No chat data yet",
                        subtitle = if (isRtl) "سيظهر تفصيل الاستهلاك لكل محادثة هنا." else "Per-chat storage breakdown appears here."
                    )
                }
            } else {
                items(summary.perChat, key = { it.conversationId }) { item ->
                    val ratio = (item.estimatedBytes.toFloat() / maxBytes.toFloat()).coerceIn(0.04f, 1f)
                    IndigoSectionCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(item.title, fontWeight = FontWeight.SemiBold)
                                Text(
                                    if (isRtl) "${item.messageCount} رسالة · ${item.mediaCount} وسائط"
                                    else "${item.messageCount} messages · ${item.mediaCount} media",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IndigoStatusPill(text = formatBytes(item.estimatedBytes), accent = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { ratio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        )
                    }
                }
            }
        }
    }
}
