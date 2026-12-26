package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.BusinessProfileDto
import com.example.core.CartLineDto
import com.example.core.CatalogItemDto
import com.example.core.V3ApiClient
import com.example.core.V4ApiClient
import kotlinx.coroutines.launch

@Composable
fun StorefrontCartDialog(
    businessUid: String,
    v3Api: V3ApiClient,
    v4Api: V4ApiClient,
    isRtl: Boolean,
    onOrderPlaced: (orderId: String, summary: String) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var submitting by remember { mutableStateOf(false) }
    var bizProfile by remember { mutableStateOf<BusinessProfileDto?>(null) }
    var catalog by remember { mutableStateOf<List<CatalogItemDto>>(emptyList()) }
    var note by remember { mutableStateOf("") }
    var placedOrderId by remember { mutableStateOf<String?>(null) }
    val quantities = remember { mutableStateMapOf<String, Int>() }

    LaunchedEffect(businessUid) {
        loading = true
        runCatching {
            bizProfile = v3Api.getBusinessProfile(businessUid)
            catalog = v4Api.getPublicCatalog(businessUid)
        }
        loading = false
    }

    val cartItems = catalog.mapNotNull { item ->
        val q = quantities[item.id] ?: 0
        if (q > 0) CartLineDto(item.id, item.name, item.price, item.currency, q) else null
    }
    val total = cartItems.sumOf { it.price * it.quantity }
    val currency = cartItems.firstOrNull()?.currency ?: catalog.firstOrNull()?.currency ?: "SAR"

    if (placedOrderId != null) {
        OrderInvoiceDialog(
            orderId = placedOrderId!!,
            v4Api = v4Api,
            isRtl = isRtl,
            onDismiss = {
                placedOrderId = null
                onDismiss()
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        icon = { Icon(Icons.Outlined.ShoppingBag, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    bizProfile?.businessName?.ifBlank { if (isRtl) "المتجر والكتالوج" else "Storefront" }
                        ?: (if (isRtl) "المتجر والكتالوج" else "Storefront"),
                    fontWeight = FontWeight.Bold
                )
                if (bizProfile?.verified == true) {
                    Icon(Icons.Rounded.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            }
        },
        text = {
            if (loading) {
                Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (catalog.isEmpty()) {
                IndigoEmptyState(
                    icon = Icons.Outlined.ShoppingCart,
                    title = if (isRtl) "لا توجد منتجات متاحة حالياً" else "No products available",
                    subtitle = if (isRtl) "لم يقم صاحب الحساب بنشر عناصر في الكتالوج بعد." else "This user hasn't published catalog items yet."
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().height(250.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(catalog, key = { it.id }) { item ->
                            val qty = quantities[item.id] ?: 0
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        if (item.description.isNotBlank()) {
                                            Text(item.description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                                        }
                                        Text("${item.price} ${item.currency}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { if (qty > 0) quantities[item.id] = qty - 1 }) {
                                            Icon(Icons.Rounded.Remove, contentDescription = "-")
                                        }
                                        Text(qty.toString(), fontWeight = FontWeight.Bold)
                                        IconButton(onClick = { quantities[item.id] = qty + 1 }) {
                                            Icon(Icons.Rounded.Add, contentDescription = "+")
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (cartItems.isNotEmpty()) {
                        HorizontalDivider()
                        OutlinedTextField(
                            value = note,
                            onValueChange = { note = it },
                            label = { Text(if (isRtl) "ملاحظة التوصيل / الطلب" else "Order note") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(if (isRtl) "الإجمالي (${cartItems.sumOf { it.quantity }} عنصر)" else "Total (${cartItems.sumOf { it.quantity }} items)", fontWeight = FontWeight.Bold)
                            Text("${"%.2f".format(total)} $currency", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            if (isRtl) "الدفع: فاتورة طلب / تأكيد عند الاستلام (بدون خصم بطاقة)" else "Payment: Invoice / COD (no in-app card charge)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (cartItems.isNotEmpty()) {
                IndigoPillButton(
                    text = if (submitting) "..." else (if (isRtl) "إرسال الطلب" else "Place Order"),
                    enabled = !submitting,
                    onClick = {
                        scope.launch {
                            submitting = true
                            runCatching {
                                val ordId = v4Api.placeOrder(businessUid, cartItems, note, currency)
                                val summary = if (isRtl) {
                                    "طلب جديد (${cartItems.sumOf { it.quantity }} عنصر) بقيمة ${"%.2f".format(total)} $currency"
                                } else {
                                    "New order (${cartItems.sumOf { it.quantity }} items) totaling ${"%.2f".format(total)} $currency"
                                }
                                onOrderPlaced(ordId, summary)
                                placedOrderId = ordId
                            }.onFailure {
                                Toast.makeText(context, it.localizedMessage ?: "Failed", Toast.LENGTH_SHORT).show()
                            }
                            submitting = false
                        }
                    },
                    modifier = Modifier.testTag("storefront_place_order_btn")
                )
            } else {
                Spacer(Modifier.width(1.dp))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isRtl) "إغلاق" else "Close") }
        }
    )
}
