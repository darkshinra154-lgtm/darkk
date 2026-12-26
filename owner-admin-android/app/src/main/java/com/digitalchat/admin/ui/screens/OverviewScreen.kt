package com.digitalchat.admin.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.digitalchat.admin.data.AdminAiConfig
import com.digitalchat.admin.data.AdminAiStats
import com.digitalchat.admin.data.AdminBackupItem
import com.digitalchat.admin.data.AdminExtendedAnalytics
import com.digitalchat.admin.data.AdminLogItem
import com.digitalchat.admin.data.AdminOverview
import com.digitalchat.admin.data.AdminPlatformConfig
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import com.digitalchat.admin.data.AdminSecurityEvent
import com.digitalchat.admin.data.AdminSecuritySummary
import com.digitalchat.admin.ui.components.ConfirmActionDialog
import com.digitalchat.admin.ui.components.TextInputDialog
import com.digitalchat.admin.ui.components.formatTimestamp
import com.digitalchat.admin.ui.theme.DangerRed
import com.digitalchat.admin.ui.theme.EmeraldPrimary
import com.digitalchat.admin.ui.theme.GoldAccent
import com.digitalchat.admin.ui.theme.IndigoEnd
import com.digitalchat.admin.ui.theme.IndigoStart
import com.digitalchat.admin.ui.theme.InfoBlue
import com.digitalchat.admin.ui.theme.SuccessGreen
import com.digitalchat.admin.ui.theme.WarningAmber

@Composable
fun OverviewScreen(
    ownerEmail: String,
    overview: AdminOverview,
    recentLogs: List<AdminLogItem>,
    aiConfig: AdminAiConfig = AdminAiConfig(),
    aiStats: AdminAiStats = AdminAiStats(),
    backups: List<AdminBackupItem> = emptyList(),
    platformConfig: AdminPlatformConfig = AdminPlatformConfig(),
    securitySummary: AdminSecuritySummary = AdminSecuritySummary(),
    securityEvents: List<AdminSecurityEvent> = emptyList(),
    extendedAnalytics: AdminExtendedAnalytics = AdminExtendedAnalytics(),
    onOpenBroadcast: () -> Unit,
    onNavigateTab: (Int) -> Unit,
    onUpdateAiConfig: (enabled: Boolean?, groupMentionsEnabled: Boolean?, textModel: String?) -> Unit = { _, _, _ -> },
    onCreateBackup: () -> Unit = {},
    onRestoreBackup: (String) -> Unit = {},
    onUpdatePlatformConfig: (
        maintenanceMode: Boolean?,
        registrationEnabled: Boolean?,
        businessFeaturesEnabled: Boolean?,
        maintenanceMessage: String?,
        minAppVersion: String?,
        latestAppVersion: String?,
    ) -> Unit = { _, _, _, _, _, _ -> },
) {
    var showModelDialog by remember { mutableStateOf(false) }
    var showPlatformEditDialog by remember { mutableStateOf(false) }
    var restoreTarget by remember { mutableStateOf<AdminBackupItem?>(null) }
    val context = LocalContext.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Executive Indigo gradient welcome banner
        item {
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(IndigoStart, IndigoEnd)))
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column {
                        Text(
                            text = "لوحة تحكم المالك · v4.0",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = ownerEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.84f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "مدة تشغيل الخادم: ${formatUptime(overview.uptimeSec)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = GoldAccent,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onOpenBroadcast,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("إعلان عام")
                        }
                        OutlinedButton(
                            onClick = {
                                val reportText = buildString {
                                    appendLine("تقرير إدارة ديجيتال شات v4.0")
                                    appendLine("المالك: $ownerEmail")
                                    appendLine("المستخدمون: ${overview.totalUsers} (نشط: ${overview.activeUsers} • مجمّد: ${overview.suspendedUsers} • محظور: ${overview.bannedUsers})")
                                    appendLine("المحادثات الخاصة: ${overview.directChats} | المجموعات: ${overview.groups}")
                                    appendLine("القنوات: ${overview.channels} | المجتمعات: ${overview.communities}")
                                    appendLine("الأنشطة التجارية: ${extendedAnalytics.businessCount} | الطلبات: ${extendedAnalytics.ordersCount}")
                                    appendLine("إجمالي الرسائل: ${overview.messages}")
                                    appendLine("البلاغات المفتوحة: ${overview.openReports}")
                                    appendLine("مستخدمو 2FA: ${securitySummary.twoFaUsers}/${securitySummary.totalUsers}")
                                    appendLine("مدة تشغيل الخادم: ${formatUptime(overview.uptimeSec)}")
                                }
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "تقرير ديجيتال شات")
                                    putExtra(Intent.EXTRA_TEXT, reportText)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "مشاركة التقرير"))
                            },
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.White)
                            Spacer(Modifier.width(6.dp))
                            Text("تصدير التقرير", color = Color.White)
                        }
                    }
                }
            }
        }

        // v4 Platform Controls Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "التحكم في المنصة (v4.0)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        TextButton(onClick = { showPlatformEditDialog = true }) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("رسالة الصيانة والإصدار")
                        }
                    }
                    Text(
                        text = "الإصدار الأدنى: ${platformConfig.minAppVersion} • الأحدث: ${platformConfig.latestAppVersion}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("وضع الصيانة", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = platformConfig.maintenanceMode,
                            onCheckedChange = { onUpdatePlatformConfig(it, null, null, null, null, null) },
                        )
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("السماح بالتسجيل الجديد", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = platformConfig.registrationEnabled,
                            onCheckedChange = { onUpdatePlatformConfig(null, it, null, null, null, null) },
                        )
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("تفعيل مزايا الأعمال", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = platformConfig.businessFeaturesEnabled,
                            onCheckedChange = { onUpdatePlatformConfig(null, null, it, null, null, null) },
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatMiniBox("2FA", "${securitySummary.twoFaUsers}/${securitySummary.totalUsers}", SuccessGreen, Modifier.weight(1f))
                        StatMiniBox("مقيدة", securitySummary.restrictedChats.toString(), WarningAmber, Modifier.weight(1f))
                        StatMiniBox("أحداث أمان", securitySummary.securityEventsCount.toString(), InfoBlue, Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatMiniBox("متاجر", extendedAnalytics.businessCount.toString(), EmeraldPrimary, Modifier.weight(1f))
                        StatMiniBox("منتجات", extendedAnalytics.catalogItemsCount.toString(), InfoBlue, Modifier.weight(1f))
                        StatMiniBox("طلبات", extendedAnalytics.ordersCount.toString(), GoldAccent, Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatMiniBox("بث", extendedAnalytics.broadcastsCount.toString(), IndigoStart, Modifier.weight(1f))
                        StatMiniBox("قوائم", extendedAnalytics.customListsCount.toString(), InfoBlue, Modifier.weight(1f))
                        StatMiniBox(
                            "التخزين",
                            formatBytes(extendedAnalytics.uploadsBytes),
                            SuccessGreen,
                            Modifier.weight(1f),
                        )
                    }
                    if (extendedAnalytics.messagesByKind.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        Text(
                            "توزيع أنواع الرسائل",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        val totalMsgs = extendedAnalytics.messagesByKind.values.sum().coerceAtLeast(1)
                        val sortedKinds = extendedAnalytics.messagesByKind.entries.sortedByDescending { it.value }.take(6)
                        sortedKinds.forEach { (kind, count) ->
                            val frac = (count.toFloat() / totalMsgs.toFloat()).coerceIn(0f, 1f)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(kindLabelAr(kind), style = MaterialTheme.typography.labelSmall)
                                    Text("$count (${(frac * 100).toInt()}%)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                LinearProgressIndicator(
                                    progress = { frac },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp)),
                                )
                            }
                        }
                    }
                }
            }
        }

        // KPI Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    KpiCard(
                        title = "إجمالي المستخدمين",
                        value = overview.totalUsers.toString(),
                        subtitle = "${overview.activeUsers} نشط",
                        icon = Icons.Rounded.People,
                        accent = EmeraldPrimary,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateTab(2) },
                    )
                    KpiCard(
                        title = "محظور / مجمّد",
                        value = "${overview.bannedUsers + overview.suspendedUsers}",
                        subtitle = "${overview.bannedUsers} محظور",
                        icon = Icons.Rounded.Block,
                        accent = DangerRed,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateTab(2) },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    KpiCard(
                        title = "الدردشات المباشرة",
                        value = "${overview.directChats + overview.groups}",
                        subtitle = "${overview.messages} رسالة",
                        icon = Icons.Rounded.Forum,
                        accent = InfoBlue,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateTab(1) },
                    )
                    KpiCard(
                        title = "المجموعات والقنوات",
                        value = "${overview.groups + overview.channels}",
                        subtitle = "${overview.channels} قناة",
                        icon = Icons.Rounded.Group,
                        accent = GoldAccent,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateTab(3) },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    KpiCard(
                        title = "البلاغات المفتوحة",
                        value = overview.openReports.toString(),
                        subtitle = if (overview.openReports > 0) "تحتاج مراجعة" else "لا توجد بلاغات",
                        icon = Icons.Rounded.ReportProblem,
                        accent = if (overview.openReports > 0) WarningAmber else EmeraldPrimary,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateTab(4) },
                    )
                    KpiCard(
                        title = "المجتمعات",
                        value = overview.communities.toString(),
                        subtitle = "${overview.directChats} خاص",
                        icon = Icons.AutoMirrored.Rounded.Chat,
                        accent = EmeraldPrimary,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateTab(3) },
                    )
                }
            }
        }

        // Service status chips
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "حالة خدمات الخادم",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ServicePill("الذكاء", overview.aiReady, Icons.Rounded.SmartToy, Modifier.weight(1f))
                        ServicePill("البريد", overview.emailReady, Icons.Rounded.MarkEmailRead, Modifier.weight(1f))
                        ServicePill("المكالمات", overview.callsReady, Icons.Rounded.PhoneInTalk, Modifier.weight(1f))
                    }
                }
            }
        }

        // AI Control & Telemetry card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.SmartToy, contentDescription = null, tint = EmeraldPrimary)
                            Text(
                                text = "إدارة الذكاء الاصطناعي (Digital Chat AI)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Surface(
                            color = (if (aiConfig.configured) EmeraldPrimary else WarningAmber).copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = if (aiConfig.configured) "مفتاح الخادم متصل" else "بانتظار المفتاح",
                                color = if (aiConfig.configured) EmeraldPrimary else WarningAmber,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StatMiniBox("طلبات 24س", aiStats.last24hTotal.toString(), InfoBlue, Modifier.weight(1f))
                        StatMiniBox("نجاح", aiStats.last24hSuccess.toString(), EmeraldPrimary, Modifier.weight(1f))
                        StatMiniBox("أخطاء", aiStats.last24hErrors.toString(), DangerRed, Modifier.weight(1f))
                        StatMiniBox("متوسط", "${aiStats.avgLatencyMs}ms", GoldAccent, Modifier.weight(1f))
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("تفعيل الذكاء الاصطناعي عالمياً", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text("إيقاف أو تشغيل جميع ردود Gemini", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = aiConfig.enabled,
                            onCheckedChange = { onUpdateAiConfig(it, null, null) },
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("الإشارات في المجموعات (@Meta AI / @ai)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text("الرد التلقائي عند ذكر المساعد داخل المجموعات", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = aiConfig.groupMentionsEnabled,
                            onCheckedChange = { onUpdateAiConfig(null, it, null) },
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "النموذج النشط: ${aiConfig.effectiveTextModel.ifBlank { "gemini-3.5-flash-lite" }}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "الحد: ${aiConfig.maxReqsPerMin}/د للمستخدم • ${aiConfig.maxGroupReqsPerMin}/د للمجموعة",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { showModelDialog = true }) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("تغيير النموذج")
                        }
                    }

                    if (aiStats.recentErrors.isNotEmpty()) {
                        Text(
                            text = "آخر أخطاء AI:",
                            style = MaterialTheme.typography.labelMedium,
                            color = DangerRed,
                            fontWeight = FontWeight.Bold,
                        )
                        aiStats.recentErrors.take(3).forEach { err ->
                            Text(
                                text = "• ${err.errorCode} (${err.feature}) • ${formatTimestamp(err.createdAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // Backups card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.Backup, contentDescription = null, tint = InfoBlue)
                            Text(
                                text = "النسخ الاحتياطي للبيانات (${backups.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        OutlinedButton(onClick = onCreateBackup, shape = RoundedCornerShape(12.dp)) {
                            Text("نسخة جديدة")
                        }
                    }
                    if (backups.isEmpty()) {
                        Text(
                            text = "لا توجد نسخ احتياطية محفوظة بعد.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        backups.take(4).forEach { b ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = b.filename,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${(b.sizeBytes / 1024).coerceAtLeast(1)} KB • ${formatTimestamp(b.createdAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TextButton(onClick = { restoreTarget = b }) {
                                    Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("استعادة")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recent Security Events card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "أحدث أحداث الأمان (${securityEvents.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    if (securityEvents.isEmpty()) {
                        Text(
                            text = "لا توجد أحداث أمنية مسجلة بعد.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        securityEvents.take(6).forEach { ev ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ev.eventType,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    if (ev.detail.isNotBlank()) {
                                        Text(
                                            text = ev.detail,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Text(
                                    text = formatTimestamp(ev.createdAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recent Audit Logs preview
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "آخر عمليات الإدارة",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "عرض السجل الكامل",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onNavigateTab(4) }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }
        }

        if (recentLogs.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Text(
                        text = "لا توجد عمليات مسجلة بعد.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        } else {
            items(recentLogs.take(6).size) { idx ->
                val log = recentLogs[idx]
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = log.action,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (log.note.isNotBlank()) {
                                Text(
                                    text = log.note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Text(
                            text = formatTimestamp(log.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (showModelDialog) {
        TextInputDialog(
            title = "تغيير نموذج الذكاء الاصطناعي",
            label = "اسم النموذج (مثل gemini-3.5-flash-lite)",
            initialValue = aiConfig.effectiveTextModel,
            confirmText = "حفظ",
            singleLine = true,
            onConfirm = { newModel -> onUpdateAiConfig(null, null, newModel) },
            onDismiss = { showModelDialog = false },
        )
    }

    restoreTarget?.let { b ->
        ConfirmActionDialog(
            title = "استعادة النسخة الاحتياطية",
            message = "سيتم استبدال بيانات الخادم الحالية بالنسخة «${b.filename}» مع الحفاظ على الجلسات. هل أنت متأكد؟",
            confirmText = "استعادة الآن",
            onConfirm = { onRestoreBackup(b.filename) },
            onDismiss = { restoreTarget = null },
        )
    }

    if (showPlatformEditDialog) {
        var msg by remember(platformConfig.maintenanceMessage) { mutableStateOf(platformConfig.maintenanceMessage) }
        var minVer by remember(platformConfig.minAppVersion) { mutableStateOf(platformConfig.minAppVersion) }
        var latestVer by remember(platformConfig.latestAppVersion) { mutableStateOf(platformConfig.latestAppVersion) }
        AlertDialog(
            onDismissRequest = { showPlatformEditDialog = false },
            shape = RoundedCornerShape(22.dp),
            title = { Text("تحديث رسالة الصيانة والإصدارات", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = msg,
                        onValueChange = { msg = it },
                        label = { Text("رسالة الصيانة") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                    )
                    OutlinedTextField(
                        value = minVer,
                        onValueChange = { minVer = it },
                        label = { Text("الحد الأدنى للإصدار (minAppVersion)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = latestVer,
                        onValueChange = { latestVer = it },
                        label = { Text("أحدث إصدار (latestAppVersion)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdatePlatformConfig(null, null, null, msg, minVer, latestVer)
                    showPlatformEditDialog = false
                }) { Text("حفظ") }
            },
            dismissButton = {
                TextButton(onClick = { showPlatformEditDialog = false }) { Text("إلغاء") }
            },
        )
    }
}

@Composable
private fun StatMiniBox(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = accent.copy(alpha = 0.12f),
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = accent)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun KpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun ServicePill(label: String, ready: Boolean, icon: ImageVector, modifier: Modifier = Modifier) {
    val tint = if (ready) EmeraldPrimary else WarningAmber
    Surface(
        modifier = modifier,
        color = tint.copy(alpha = 0.13f),
        shape = RoundedCornerShape(12.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                text = "$label ${if (ready) "• يعمل" else "• متوقف"}",
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun formatUptime(sec: Long): String {
    val hours = sec / 3600
    val minutes = (sec % 3600) / 60
    return if (hours > 0) "${hours}س ${minutes}د" else "${minutes} دقيقة"
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> "${(bytes / (1024.0 * 1024.0)).let { "%.1f".format(it) }} MB"
    bytes >= 1024L -> "${bytes / 1024L} KB"
    else -> "$bytes B"
}

private fun kindLabelAr(kind: String): String = when (kind.lowercase()) {
    "text" -> "نص"
    "image" -> "صورة"
    "video" -> "فيديو"
    "audio", "voice" -> "صوت"
    "document", "file" -> "مستند"
    "poll" -> "استطلاع"
    "location" -> "موقع"
    "contact" -> "جهة اتصال"
    "order" -> "طلب"
    "system" -> "نظام"
    else -> kind
}
