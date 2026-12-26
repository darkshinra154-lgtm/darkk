package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.OrderInvoiceDto
import com.example.core.V4ApiClient
import com.example.ui.theme.DarkChatThemeDefaults
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OrderInvoiceDialog(
    orderId: String,
    v4Api: V4ApiClient,
    isRtl: Boolean,
    onDismiss: () -> Unit
) {
    val colors = DarkChatThemeDefaults.colors
    var invoice by remember { mutableStateOf<OrderInvoiceDto?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(orderId) {
        runCatching { v4Api.getOrderInvoice(orderId) }
            .onSuccess { invoice = it }
            .onFailure { error = it.localizedMessage ?: "Failed to load invoice" }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        icon = { Icon(Icons.AutoMirrored.Outlined.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = {
            Text(
                text = invoice?.invoiceNumber?.ifBlank { if (isRtl) "تفاصيل الفاتورة" else "Order Invoice" }
                    ?: (if (isRtl) "تفاصيل الفاتورة" else "Order Invoice"),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            when {
                error != null -> Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
                invoice == null -> Row(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    horizontalArrangement = Arrangement.Center
                ) { CircularProgressIndicator() }
                else -> {
                    val inv = invoice!!
                    val fmt = remember { SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault()) }
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(inv.businessName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            IndigoStatusPill(
                                text = inv.status,
                                accent = when (inv.status) {
                                    "fulfilled" -> colors.onlineDot
                                    "cancelled" -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.primary
                                }
                            )
                        }
                        Text(
                            "${if (isRtl) "العميل:" else "Buyer:"} ${inv.buyerName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider()
                        inv.items.forEach { line ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${line.name} × ${line.quantity}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                Text("${"%.2f".format(line.price * line.quantity)} ${inv.currency}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            }
                        }
                        HorizontalDivider()
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(if (isRtl) "المجموع الفرعي" else "Subtotal", style = MaterialTheme.typography.bodySmall)
                            Text("${"%.2f".format(inv.subtotal)} ${inv.currency}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (inv.discount > 0) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(if (isRtl) "الخصم" else "Discount", style = MaterialTheme.typography.bodySmall)
                                Text("-${"%.2f".format(inv.discount)} ${inv.currency}", style = MaterialTheme.typography.bodySmall, color = colors.onlineDot)
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(if (isRtl) "الإجمالي" else "Total", fontWeight = FontWeight.Bold)
                            Text("${"%.2f".format(inv.total)} ${inv.currency}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = inv.paymentNote.ifBlank {
                                    if (isRtl) "فاتورة طلب / تأكيد عند الاستلام (لا يتم خصم بطاقة داخل التطبيق)"
                                    else "Order invoice / Cash on delivery (no in-app card charge)"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        if (inv.note.isNotBlank()) {
                            Text("${if (isRtl) "ملاحظة:" else "Note:"} ${inv.note}", style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(if (isRtl) "الخط الزمني للطلب" else "Order Timeline", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        inv.statusHistory.forEachIndexed { idx, step ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(
                                    imageVector = if (idx == inv.statusHistory.lastIndex) Icons.Rounded.CheckCircle else Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = if (idx == inv.statusHistory.lastIndex) colors.onlineDot else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(step.status, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                                Text(
                                    fmt.format(Date(step.at)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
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
