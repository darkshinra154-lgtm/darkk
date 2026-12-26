package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.AutoRepliesDto
import com.example.core.BroadcastCampaignDto
import com.example.core.BusinessOrderDto
import com.example.core.BusinessProfileDto
import com.example.core.BusinessQuickReplyDto
import com.example.core.CatalogItemDto
import com.example.core.CustomerLabelDto
import com.example.core.V3ApiClient
import com.example.core.V4ApiClient
import com.example.data.Conversation
import com.example.ui.components.IndigoEmptyState
import com.example.ui.components.IndigoHeroBanner
import com.example.ui.components.IndigoPillButton
import com.example.ui.components.IndigoSectionCard
import com.example.ui.components.IndigoStatusPill
import com.example.ui.components.OrderInvoiceDialog
import com.example.ui.theme.DarkChatThemeDefaults
import kotlinx.coroutines.launch

private enum class BusinessTab(val arLabel: String, val enLabel: String) {
    PROFILE("الملف", "Profile"),
    CATALOG("الكتالوج", "Catalog"),
    ORDERS("الطلبات", "Orders"),
    AUTO_REPLY("الرد الآلي", "Auto Reply"),
    QUICK_REPLIES("ردود سريعة", "Quick Replies"),
    LABELS("التصنيفات", "Labels"),
    BROADCAST("البث", "Broadcast")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusinessSuiteScreen(
    v3Api: V3ApiClient,
    isRtl: Boolean,
    onBack: () -> Unit,
    v4Api: V4ApiClient? = null,
    conversations: List<Conversation> = emptyList()
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = DarkChatThemeDefaults.colors

    var tab by remember { mutableStateOf(BusinessTab.PROFILE) }
    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }

    var profile by remember { mutableStateOf(BusinessProfileDto()) }
    var catalog by remember { mutableStateOf<List<CatalogItemDto>>(emptyList()) }
    var orders by remember { mutableStateOf<List<BusinessOrderDto>>(emptyList()) }
    var autoReplies by remember { mutableStateOf(AutoRepliesDto()) }
    var quickReplies by remember { mutableStateOf<List<BusinessQuickReplyDto>>(emptyList()) }
    var labels by remember { mutableStateOf<List<CustomerLabelDto>>(emptyList()) }
    var broadcasts by remember { mutableStateOf<List<BroadcastCampaignDto>>(emptyList()) }

    var showAddProduct by remember { mutableStateOf(false) }
    var showAddQuickReply by remember { mutableStateOf(false) }
    var showAddLabel by remember { mutableStateOf(false) }
    var showSendBroadcast by remember { mutableStateOf(false) }
    var invoiceOrderId by remember { mutableStateOf<String?>(null) }
    var assignLabelTarget by remember { mutableStateOf<CustomerLabelDto?>(null) }

    fun reload() {
        scope.launch {
            loading = true
            runCatching {
                profile = v3Api.getBusinessProfile() ?: BusinessProfileDto()
                catalog = v3Api.getCatalog()
                orders = v3Api.getOrders()
                autoReplies = v3Api.getAutoReplies()
                labels = v3Api.getLabels()
                broadcasts = v3Api.getBroadcasts()
                if (v4Api != null) {
                    quickReplies = v4Api.getQuickReplies()
                }
            }.onFailure {
                Toast.makeText(context, it.localizedMessage ?: "Failed", Toast.LENGTH_SHORT).show()
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) { reload() }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("biz_back_btn")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = if (isRtl) "رجوع" else "Back")
                    }
                },
                title = { Text(if (isRtl) "أدوات الأعمال v4" else "Business Suite v4", fontWeight = FontWeight.Bold) }
            )
        },
        floatingActionButton = {
            when (tab) {
                BusinessTab.CATALOG -> FloatingActionButton(
                    onClick = { showAddProduct = true },
                    modifier = Modifier.testTag("biz_add_product_fab")
                ) { Icon(Icons.Rounded.Add, contentDescription = if (isRtl) "إضافة منتج" else "Add product") }
                BusinessTab.QUICK_REPLIES -> if (v4Api != null) FloatingActionButton(
                    onClick = { showAddQuickReply = true },
                    modifier = Modifier.testTag("biz_add_qr_fab")
                ) { Icon(Icons.Rounded.Add, contentDescription = if (isRtl) "إضافة رد سريع" else "Add quick reply") }
                BusinessTab.LABELS -> FloatingActionButton(
                    onClick = { showAddLabel = true },
                    modifier = Modifier.testTag("biz_add_label_fab")
                ) { Icon(Icons.Rounded.Add, contentDescription = if (isRtl) "إضافة تصنيف" else "Add label") }
                BusinessTab.BROADCAST -> FloatingActionButton(
                    onClick = { showSendBroadcast = true },
                    modifier = Modifier.testTag("biz_send_broadcast_fab")
                ) { Icon(Icons.Outlined.Campaign, contentDescription = if (isRtl) "إرسال بث" else "Send broadcast") }
                else -> {}
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BusinessTab.entries.forEach { entry ->
                    FilterChip(
                        selected = tab == entry,
                        onClick = { tab = entry },
                        label = { Text(if (isRtl) entry.arLabel else entry.enLabel) }
                    )
                }
            }

            if (loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        IndigoHeroBanner(
                            title = profile.businessName.ifBlank { if (isRtl) "حساب الأعمال الاحترافي" else "Business Account" },
                            subtitle = if (isRtl)
                                "${catalog.size} منتج · ${orders.size} طلب · ${quickReplies.size} رد سريع · ${labels.size} تصنيف"
                            else
                                "${catalog.size} items · ${orders.size} orders · ${quickReplies.size} replies · ${labels.size} labels",
                            leadingIcon = if (profile.verified) Icons.Rounded.Verified else Icons.Outlined.Storefront,
                            badgeText = if (profile.verified) (if (isRtl) "نشاط موثق" else "Verified") else "Digital Chat Business v4.0"
                        )
                    }

                    when (tab) {
                        BusinessTab.PROFILE -> item {
                            IndigoSectionCard(title = if (isRtl) "بيانات النشاط التجاري" else "Business Profile") {
                                OutlinedTextField(value = profile.businessName, onValueChange = { profile = profile.copy(businessName = it) }, label = { Text(if (isRtl) "اسم المتجر / النشاط" else "Business name") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = profile.category, onValueChange = { profile = profile.copy(category = it) }, label = { Text(if (isRtl) "التصنيف" else "Category") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = profile.description, onValueChange = { profile = profile.copy(description = it) }, label = { Text(if (isRtl) "الوصف" else "Description") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = profile.businessHours, onValueChange = { profile = profile.copy(businessHours = it) }, label = { Text(if (isRtl) "ساعات العمل" else "Business hours") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = profile.contactPhone, onValueChange = { profile = profile.copy(contactPhone = it) }, label = { Text(if (isRtl) "رقم التواصل" else "Phone") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = profile.website, onValueChange = { profile = profile.copy(website = it) }, label = { Text(if (isRtl) "الموقع الإلكتروني" else "Website") }, modifier = Modifier.fillMaxWidth())
                                Spacer(Modifier.height(4.dp))
                                IndigoPillButton(
                                    text = if (saving) (if (isRtl) "جارٍ الحفظ..." else "Saving...") else (if (isRtl) "حفظ الملف التجاري" else "Save Business Profile"),
                                    icon = Icons.Rounded.CheckCircle,
                                    enabled = !saving && profile.businessName.isNotBlank(),
                                    onClick = {
                                        scope.launch {
                                            saving = true
                                            runCatching { profile = v3Api.saveBusinessProfile(profile) }
                                                .onSuccess { Toast.makeText(context, if (isRtl) "تم الحفظ" else "Saved", Toast.LENGTH_SHORT).show() }
                                                .onFailure { Toast.makeText(context, it.localizedMessage ?: "Error", Toast.LENGTH_SHORT).show() }
                                            saving = false
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("biz_save_profile_btn")
                                )
                            }
                        }

                        BusinessTab.CATALOG -> {
                            if (catalog.isEmpty()) {
                                item {
                                    IndigoEmptyState(
                                        icon = Icons.Outlined.Inventory2,
                                        title = if (isRtl) "الكتالوج فارغ" else "Catalog is empty",
                                        subtitle = if (isRtl) "اضغط + لإضافة منتجاتك أو خدماتك بأسعارها." else "Tap + to add products or services."
                                    )
                                }
                            } else {
                                items(catalog, key = { it.id }) { item ->
                                    IndigoSectionCard {
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f)) {
                                                Text(item.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                                if (item.description.isNotBlank()) {
                                                    Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                                Spacer(Modifier.height(4.dp))
                                                IndigoStatusPill(text = "${item.price} ${item.currency}", accent = MaterialTheme.colorScheme.primary)
                                            }
                                            IconButton(onClick = {
                                                scope.launch { runCatching { v3Api.deleteCatalogItem(item.id); catalog = v3Api.getCatalog() } }
                                            }) {
                                                Icon(Icons.Outlined.DeleteOutline, contentDescription = if (isRtl) "حذف" else "Delete", tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        BusinessTab.ORDERS -> {
                            if (orders.isEmpty()) {
                                item {
                                    IndigoEmptyState(
                                        icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                                        title = if (isRtl) "لا توجد طلبات بعد" else "No orders yet",
                                        subtitle = if (isRtl) "ستظهر الطلبات والفواتير الواردة من العملاء هنا." else "Incoming orders & invoices appear here."
                                    )
                                }
                            } else {
                                items(orders, key = { it.id }) { order ->
                                    IndigoSectionCard {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f)) {
                                                Text(order.buyerName.ifBlank { if (isRtl) "عميل" else "Customer" }, fontWeight = FontWeight.SemiBold)
                                                Text("${order.itemCount} · ${order.total} ${order.currency}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            IndigoStatusPill(
                                                text = order.status,
                                                accent = when (order.status) {
                                                    "fulfilled" -> colors.onlineDot
                                                    "cancelled" -> MaterialTheme.colorScheme.error
                                                    else -> MaterialTheme.colorScheme.primary
                                                }
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (v4Api != null) {
                                                TextButton(onClick = { invoiceOrderId = order.id }) {
                                                    Text(if (isRtl) "عرض الفاتورة" else "Invoice")
                                                }
                                            }
                                            if (order.status == "pending") {
                                                TextButton(onClick = {
                                                    scope.launch { runCatching { v3Api.updateOrderStatus(order.id, "confirmed"); orders = v3Api.getOrders() } }
                                                }) { Text(if (isRtl) "تأكيد" else "Confirm") }
                                                TextButton(onClick = {
                                                    scope.launch { runCatching { v3Api.updateOrderStatus(order.id, "cancelled"); orders = v3Api.getOrders() } }
                                                }) { Text(if (isRtl) "إلغاء" else "Cancel", color = MaterialTheme.colorScheme.error) }
                                            } else if (order.status == "confirmed") {
                                                TextButton(onClick = {
                                                    scope.launch { runCatching { v3Api.updateOrderStatus(order.id, "fulfilled"); orders = v3Api.getOrders() } }
                                                }) { Text(if (isRtl) "تم التسليم" else "Mark Fulfilled") }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        BusinessTab.AUTO_REPLY -> item {
                            IndigoSectionCard(title = if (isRtl) "الترحيب التلقائي ورسالة الغياب (تعمل فعلياً على الخادم)" else "Server Greeting & Away Replies") {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.SmartToy, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (isRtl) "تفعيل رسالة الترحيب (مرة كل 24 ساعة)" else "Greeting reply (once per 24h)", Modifier.weight(1f))
                                    Switch(checked = autoReplies.greetingEnabled, onCheckedChange = { autoReplies = autoReplies.copy(greetingEnabled = it) })
                                }
                                OutlinedTextField(value = autoReplies.greetingText, onValueChange = { autoReplies = autoReplies.copy(greetingText = it) }, label = { Text(if (isRtl) "نص الترحيب" else "Greeting text") }, modifier = Modifier.fillMaxWidth())
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(if (isRtl) "تفعيل رسالة الغياب" else "Enable away reply", Modifier.weight(1f))
                                    Switch(checked = autoReplies.awayEnabled, onCheckedChange = { autoReplies = autoReplies.copy(awayEnabled = it) })
                                }
                                OutlinedTextField(value = autoReplies.awayText, onValueChange = { autoReplies = autoReplies.copy(awayText = it) }, label = { Text(if (isRtl) "نص الغياب" else "Away text") }, modifier = Modifier.fillMaxWidth())
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = autoReplies.awayStartHour.toString(),
                                        onValueChange = { s -> s.toIntOrNull()?.let { autoReplies = autoReplies.copy(awayStartHour = it.coerceIn(0, 23)) } },
                                        label = { Text(if (isRtl) "من ساعة (0-23)" else "From hour") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = autoReplies.awayEndHour.toString(),
                                        onValueChange = { s -> s.toIntOrNull()?.let { autoReplies = autoReplies.copy(awayEndHour = it.coerceIn(0, 23)) } },
                                        label = { Text(if (isRtl) "إلى ساعة (0-23)" else "To hour") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                IndigoPillButton(
                                    text = if (isRtl) "حفظ الردود الآلية" else "Save Auto-Replies",
                                    onClick = {
                                        scope.launch {
                                            runCatching { v3Api.saveAutoReplies(autoReplies) }
                                                .onSuccess { Toast.makeText(context, if (isRtl) "تم الحفظ" else "Saved", Toast.LENGTH_SHORT).show() }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        BusinessTab.QUICK_REPLIES -> {
                            if (quickReplies.isEmpty()) {
                                item {
                                    IndigoEmptyState(
                                        icon = Icons.Outlined.Bolt,
                                        title = if (isRtl) "لا توجد ردود سريعة" else "No quick replies",
                                        subtitle = if (isRtl) "أنشئ اختصارات مثل /price للرد على العملاء بسرعة." else "Create shortcuts like /price for fast replies."
                                    )
                                }
                            } else {
                                items(quickReplies, key = { it.id }) { qr ->
                                    IndigoSectionCard {
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f)) {
                                                IndigoStatusPill(text = "/${qr.shortcut}", accent = MaterialTheme.colorScheme.primary)
                                                Spacer(Modifier.height(4.dp))
                                                Text(qr.message, style = MaterialTheme.typography.bodyMedium)
                                            }
                                            if (v4Api != null) {
                                                IconButton(onClick = {
                                                    scope.launch { runCatching { v4Api.deleteQuickReply(qr.id); quickReplies = v4Api.getQuickReplies() } }
                                                }) {
                                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = if (isRtl) "حذف" else "Delete", tint = MaterialTheme.colorScheme.error)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        BusinessTab.LABELS -> {
                            if (labels.isEmpty()) {
                                item {
                                    IndigoEmptyState(
                                        icon = Icons.AutoMirrored.Outlined.Label,
                                        title = if (isRtl) "لا توجد تصنيفات" else "No customer labels",
                                        subtitle = if (isRtl) "أنشئ تصنيفات واربطها بالمحادثات لتوجيه البث بدقة." else "Create labels and assign chats for targeted broadcasts."
                                    )
                                }
                            } else {
                                items(labels, key = { it.id }) { lbl ->
                                    IndigoSectionCard {
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            IndigoStatusPill(text = lbl.name, accent = MaterialTheme.colorScheme.primary)
                                            Spacer(Modifier.width(10.dp))
                                            Text(
                                                "${lbl.conversationIds.size} ${if (isRtl) "محادثة" else "chats"}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (v4Api != null && conversations.isNotEmpty()) {
                                                TextButton(onClick = { assignLabelTarget = lbl }) {
                                                    Text(if (isRtl) "ربط محادثات" else "Assign")
                                                }
                                            }
                                            IconButton(onClick = {
                                                scope.launch { runCatching { v3Api.deleteLabel(lbl.id); labels = v3Api.getLabels() } }
                                            }) {
                                                Icon(Icons.Outlined.DeleteOutline, contentDescription = if (isRtl) "حذف" else "Delete", tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        BusinessTab.BROADCAST -> {
                            if (broadcasts.isEmpty()) {
                                item {
                                    IndigoEmptyState(
                                        icon = Icons.Outlined.Campaign,
                                        title = if (isRtl) "لا توجد حملات بث" else "No broadcast campaigns",
                                        subtitle = if (isRtl) "أرسل إعلاناً لكل العملاء أو لتصنيف محدد." else "Send announcements to all customers or a label."
                                    )
                                }
                            } else {
                                items(broadcasts, key = { it.id }) { brc ->
                                    IndigoSectionCard {
                                        Text(brc.title, fontWeight = FontWeight.Bold)
                                        Text(brc.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        IndigoStatusPill(
                                            text = if (isRtl) "${brc.recipientCount} مستلم" else "${brc.recipientCount} recipients",
                                            accent = colors.onlineDot
                                        )
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(72.dp)) }
                }
            }
        }
    }

    if (invoiceOrderId != null && v4Api != null) {
        OrderInvoiceDialog(orderId = invoiceOrderId!!, v4Api = v4Api, isRtl = isRtl, onDismiss = { invoiceOrderId = null })
    }

    if (assignLabelTarget != null && v4Api != null) {
        val lbl = assignLabelTarget!!
        val selectedIds = remember(lbl.id) { mutableStateListOf<String>().apply { addAll(lbl.conversationIds) } }
        AlertDialog(
            onDismissRequest = { assignLabelTarget = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text("${if (isRtl) "ربط محادثات بـ" else "Assign chats to"} ${lbl.name}") },
            text = {
                LazyColumn(modifier = Modifier.fillMaxWidth().height(260.dp)) {
                    items(conversations.filter { it.conversationType == "direct" }, key = { it.id }) { conv ->
                        val checked = conv.id in selectedIds
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable {
                                if (checked) selectedIds.remove(conv.id) else selectedIds.add(conv.id)
                            }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = checked, onCheckedChange = {
                                if (it) { if (conv.id !in selectedIds) selectedIds.add(conv.id) } else selectedIds.remove(conv.id)
                            })
                            Text(conv.title, modifier = Modifier.weight(1f))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        runCatching {
                            v4Api.updateLabelConversations(lbl.id, lbl.name, selectedIds.toList())
                            labels = v3Api.getLabels()
                        }
                        assignLabelTarget = null
                    }
                }) { Text(if (isRtl) "حفظ" else "Save") }
            },
            dismissButton = { TextButton(onClick = { assignLabelTarget = null }) { Text(if (isRtl) "إلغاء" else "Cancel") } }
        )
    }

    if (showAddProduct) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var price by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddProduct = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text(if (isRtl) "إضافة منتج / خدمة" else "Add Product / Service") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(if (isRtl) "الاسم" else "Name") })
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text(if (isRtl) "الوصف" else "Description") })
                    OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text(if (isRtl) "السعر (SAR)" else "Price (SAR)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    val p = price.toDoubleOrNull() ?: 0.0
                    scope.launch {
                        runCatching { v3Api.createCatalogItem(name, desc, p, "SAR", false); catalog = v3Api.getCatalog() }
                            .onFailure { Toast.makeText(context, it.localizedMessage ?: "Error", Toast.LENGTH_SHORT).show() }
                        showAddProduct = false
                    }
                }) { Text(if (isRtl) "إضافة" else "Add") }
            },
            dismissButton = { TextButton(onClick = { showAddProduct = false }) { Text(if (isRtl) "إلغاء" else "Cancel") } }
        )
    }

    if (showAddQuickReply && v4Api != null) {
        var shortcut by remember { mutableStateOf("") }
        var msg by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddQuickReply = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text(if (isRtl) "رد سريع جديد" else "New Quick Reply") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = shortcut, onValueChange = { shortcut = it }, label = { Text(if (isRtl) "الاختصار (مثال: price)" else "Shortcut (e.g. price)") })
                    OutlinedTextField(value = msg, onValueChange = { msg = it }, label = { Text(if (isRtl) "نص الرد" else "Reply message") }, minLines = 2)
                }
            },
            confirmButton = {
                TextButton(enabled = shortcut.isNotBlank() && msg.isNotBlank(), onClick = {
                    scope.launch {
                        runCatching { v4Api.createQuickReply(shortcut, msg); quickReplies = v4Api.getQuickReplies() }
                        showAddQuickReply = false
                    }
                }) { Text(if (isRtl) "حفظ" else "Save") }
            },
            dismissButton = { TextButton(onClick = { showAddQuickReply = false }) { Text(if (isRtl) "إلغاء" else "Cancel") } }
        )
    }

    if (showAddLabel) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddLabel = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text(if (isRtl) "تصنيف عملاء جديد" else "New Customer Label") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(if (isRtl) "اسم التصنيف" else "Label name") }) },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    scope.launch { runCatching { v3Api.createLabel(name, "#6366F1"); labels = v3Api.getLabels() }; showAddLabel = false }
                }) { Text(if (isRtl) "إنشاء" else "Create") }
            },
            dismissButton = { TextButton(onClick = { showAddLabel = false }) { Text(if (isRtl) "إلغاء" else "Cancel") } }
        )
    }

    if (showSendBroadcast) {
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        var selectedLabelId by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSendBroadcast = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text(if (isRtl) "إرسال حملة بث" else "Send Broadcast Campaign") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(if (isRtl) "عنوان الحملة" else "Campaign title") })
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text(if (isRtl) "نص الرسالة" else "Message body") }, minLines = 3)
                    if (labels.isNotEmpty()) {
                        Text(if (isRtl) "استهداف الجمهور" else "Target Audience", style = MaterialTheme.typography.labelMedium)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = selectedLabelId.isEmpty(), onClick = { selectedLabelId = "" }, label = { Text(if (isRtl) "الكل" else "All") })
                            labels.forEach { l ->
                                FilterChip(selected = selectedLabelId == l.id, onClick = { selectedLabelId = l.id }, label = { Text("${l.name} (${l.conversationIds.size})") })
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = body.isNotBlank(), onClick = {
                    scope.launch {
                        runCatching {
                            val count = v3Api.sendBroadcast(title.ifBlank { if (isRtl) "بث" else "Broadcast" }, body, selectedLabelId)
                            broadcasts = v3Api.getBroadcasts()
                            Toast.makeText(context, if (isRtl) "تم الإرسال إلى $count محادثة" else "Sent to $count chats", Toast.LENGTH_SHORT).show()
                        }
                        showSendBroadcast = false
                    }
                }) { Text(if (isRtl) "إرسال" else "Send") }
            },
            dismissButton = { TextButton(onClick = { showSendBroadcast = false }) { Text(if (isRtl) "إلغاء" else "Cancel") } }
        )
    }
}
