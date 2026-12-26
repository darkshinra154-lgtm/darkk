package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import com.example.core.BusinessProfileDto
import com.example.core.V3ApiClient
import com.example.data.PublicProfile

@Composable
fun ContactProfileSheet(
    peerProfile: PublicProfile?,
    peerUid: String,
    fallbackTitle: String,
    v3Api: V3ApiClient,
    isRtl: Boolean,
    onOpenStorefront: (businessUid: String) -> Unit,
    onExportChat: () -> Unit,
    onDismiss: () -> Unit
) {
    var biz by remember { mutableStateOf<BusinessProfileDto?>(null) }

    LaunchedEffect(peerUid) {
        if (peerUid.isNotBlank()) {
            runCatching { biz = v3Api.getBusinessProfile(peerUid) }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                InitialsAvatar(
                    name = peerProfile?.displayName ?: fallbackTitle,
                    colorHex = peerProfile?.avatarColorHex ?: "#6366F1",
                    size = 48.dp
                )
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(peerProfile?.displayName ?: fallbackTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (biz?.verified == true) {
                            Icon(Icons.Rounded.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    peerProfile?.username?.takeIf { it.isNotBlank() }?.let { handle ->
                        Text("@$handle", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                peerProfile?.bio?.takeIf { it.isNotBlank() }?.let { bioText ->
                    Text(bioText, style = MaterialTheme.typography.bodyMedium)
                }
                val businessProfile = biz
                if (businessProfile != null) {
                    IndigoSectionCard(title = businessProfile.businessName.ifBlank { if (isRtl) "حساب أعمال" else "Business Account" }) {
                        if (businessProfile.category.isNotBlank()) {
                            IndigoStatusPill(text = businessProfile.category, accent = MaterialTheme.colorScheme.primary)
                        }
                        if (businessProfile.description.isNotBlank()) {
                            Text(businessProfile.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (businessProfile.businessHours.isNotBlank()) {
                            Text("${if (isRtl) "ساعات العمل:" else "Hours:"} ${businessProfile.businessHours}", style = MaterialTheme.typography.labelSmall)
                        }
                        Spacer(Modifier.height(4.dp))
                        IndigoPillButton(
                            text = if (isRtl) "تصفح المتجر والسلة" else "Browse Store & Cart",
                            icon = Icons.Outlined.ShoppingBag,
                            onClick = {
                                onDismiss()
                                onOpenStorefront(peerUid)
                            },
                            modifier = Modifier.fillMaxWidth().testTag("contact_open_store_btn")
                        )
                    }
                } else if (peerUid.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenStorefront(peerUid)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Storefront, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isRtl) "التحقق من الكتالوج" else "Check Catalog")
                    }
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onExportChat()
                    },
                    modifier = Modifier.fillMaxWidth().testTag("contact_export_chat_btn")
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isRtl) "تصدير المحادثة كنص" else "Export Chat Transcript")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(if (isRtl) "إغلاق" else "Close") }
        }
    )
}
