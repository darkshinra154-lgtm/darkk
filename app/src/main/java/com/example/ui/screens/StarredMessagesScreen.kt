package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.StarredMessageItemDto
import com.example.core.V4ApiClient
import com.example.ui.components.IndigoEmptyState
import com.example.ui.components.IndigoHeroBanner
import com.example.ui.components.IndigoSectionCard
import com.example.ui.components.IndigoStatusPill
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StarredMessagesScreen(
    v4Api: V4ApiClient,
    isRtl: Boolean,
    onOpenConversation: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    var loading by remember { mutableStateOf(true) }
    var items by remember { mutableStateOf<List<StarredMessageItemDto>>(emptyList()) }
    val fmt = remember { SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault()) }

    LaunchedEffect(Unit) {
        loading = true
        runCatching { items = v4Api.getStarredMessages() }
        loading = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("starred_back_btn")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = if (isRtl) "رجوع" else "Back")
                    }
                },
                title = { Text(if (isRtl) "الرسائل المميزة بنجمة" else "Starred Messages", fontWeight = FontWeight.Bold) }
            )
        }
    ) { innerPadding ->
        if (loading) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    IndigoHeroBanner(
                        title = if (isRtl) "رسائلك المحفوظة" else "Saved Starred Messages",
                        subtitle = if (isRtl) "${items.size} رسالة مميزة عبر جميع المحادثات" else "${items.size} starred across all chats",
                        leadingIcon = Icons.Rounded.Star,
                        badgeText = "Starred v4"
                    )
                }
                if (items.isEmpty()) {
                    item {
                        IndigoEmptyState(
                            icon = Icons.Outlined.StarOutline,
                            title = if (isRtl) "لا توجد رسائل مميزة بنجمة" else "No starred messages",
                            subtitle = if (isRtl) "اضغط مطولاً على أي رسالة داخل محادثة واختر تمييز بنجمة." else "Long-press any message to star it for quick access."
                        )
                    }
                } else {
                    items(items, key = { it.id }) { msg ->
                        IndigoSectionCard(
                            modifier = Modifier.clickable { onOpenConversation(msg.conversationId) }
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                IndigoStatusPill(text = msg.conversationTitle, accent = MaterialTheme.colorScheme.primary)
                                Text(
                                    fmt.format(Date(msg.createdAt)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(msg.senderName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(
                                msg.body,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
