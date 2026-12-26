package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.ChannelAnalyticsDto
import com.example.core.V3ApiClient

@Composable
fun ChannelAnalyticsDialog(
    channelId: String,
    v3Api: V3ApiClient,
    isRtl: Boolean,
    onDismiss: () -> Unit
) {
    var loading by remember { mutableStateOf(true) }
    var data by remember { mutableStateOf<ChannelAnalyticsDto?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(channelId) {
        runCatching { data = v3Api.getChannelAnalytics(channelId) }
            .onFailure { error = it.localizedMessage ?: "Failed" }
        loading = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text(if (isRtl) "تحليلات القناة" else "Channel Analytics", fontWeight = FontWeight.Bold) },
        text = {
            when {
                loading -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    CircularProgressIndicator()
                }
                error != null -> Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
                data != null -> {
                    val d = data!!
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatRow(if (isRtl) "المتابعون" else "Followers", d.followerCount.toString())
                        StatRow(if (isRtl) "المنشورات" else "Posts", d.postsCount.toString())
                        StatRow(if (isRtl) "إجمالي المشاهدات" else "Total Views", d.totalViews.toString())
                        StatRow(if (isRtl) "إجمالي التفاعلات" else "Total Reactions", d.totalReactions.toString())
                        if (d.topPosts.isNotEmpty()) {
                            Text(
                                if (isRtl) "أبرز المنشورات" else "Top Posts",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            d.topPosts.take(3).forEach { post ->
                                IndigoSectionCard {
                                    Text(post.bodyPreview.ifBlank { "…" }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${post.viewsCount} ${if (isRtl) "مشاهدة" else "views"} · ${post.reactionCount} ${if (isRtl) "تفاعل" else "reactions"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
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

@Composable
private fun StatRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        IndigoStatusPill(text = value, accent = MaterialTheme.colorScheme.primary)
    }
}
