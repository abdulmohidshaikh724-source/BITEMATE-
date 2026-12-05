package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.PdfReceiptGenerator
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.localization.AppStrings
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.SaffronSecondary
import com.example.ui.theme.StatusError
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OrdersScreen(
    orders: List<Order>,
    strings: AppStrings,
    onCancelOrder: (Order, String) -> Unit,
    onAcknowledgeOrder: (String) -> Unit,
    onReorder: (Order) -> Unit,
    onSubmitReview: (itemId: String, orderId: String, rating: Int, comment: String, photoUri: String) -> Unit,
    onShowMessage: (String) -> Unit,
    onBrowseMenu: () -> Unit
) {
    val context = LocalContext.current
    var receiptOrder by remember { mutableStateOf<Order?>(null) }
    var cancelOrderTarget by remember { mutableStateOf<Order?>(null) }
    var cancelReason by remember { mutableStateOf("") }
    var reviewOrderTarget by remember { mutableStateOf<Order?>(null) }

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(orders) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(5000L)
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(strings.myOrders, style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "Live truthful status updates. Estimated prep times or rider GPS are never fabricated.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (orders.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.ReceiptLong,
                        title = "No orders placed yet",
                        subtitle = "Your submitted orders, PDF receipts, and order history will appear here.",
                        actionLabel = "Explore Menu",
                        onAction = onBrowseMenu
                    )
                }
            } else {
                items(orders, key = { it.id }) { order ->
                    val confirmedMillis = order.confirmedAt?.toDate()?.time
                    val remainingCancelSec = if (confirmedMillis != null) {
                        ((confirmedMillis + 300_000L - nowMillis) / 1000L).coerceAtLeast(0L)
                    } else null

                    val canCancel = order.status in listOf(
                        OrderStatus.PAYMENT_SUBMITTED.name,
                        OrderStatus.AWAITING_OWNER_CONFIRMATION.name,
                        OrderStatus.PAYMENT_VERIFIED.name
                    ) || (order.status == OrderStatus.CONFIRMED.name && (remainingCancelSec == null || remainingCancelSec > 0L))

                    val isCompleted = order.status in listOf(OrderStatus.DELIVERED.name, OrderStatus.COLLECTED.name)
                    val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
                        .format(order.createdAt?.toDate() ?: Date())

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(order.orderNumber, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(dateStr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusPill(
                                    text = order.status.replace('_', ' '),
                                    isPositive = order.status !in listOf("CANCELLED", "REJECTED", "FAILED"),
                                    isWarning = order.status in listOf("PAYMENT_SUBMITTED", "AWAITING_OWNER_CONFIRMATION")
                                )
                            }

                            if (order.status in listOf("PAYMENT_SUBMITTED", "AWAITING_OWNER_CONFIRMATION")) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = "Submitted and saved. Not yet confirmed — awaiting personal owner verification & confirmation.",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }

                            if (order.status == OrderStatus.REJECTED.name && order.rejectionReason.isNotBlank()) {
                                Text("Rejection Reason: ${order.rejectionReason}", color = StatusError, style = MaterialTheme.typography.bodySmall)
                            }
                            if (order.refundStatus != "NONE" && order.refundAmountPkr > 0) {
                                Text(
                                    text = "Refund (${order.refundStatus}): Rs. ${order.refundAmountPkr} — ${order.refundReason}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            Text(
                                text = order.items.joinToString { "${it.quantity}x ${it.nameEn}" },
                                style = MaterialTheme.typography.bodyMedium
                            )

                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Total: Rs. ${order.totalPkr}", fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Advance (${order.advancePercent}%): Rs. ${order.advanceAmountPkr} • ${if (order.paymentVerified) "Verified" else "Pending"}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (order.remainingAmountPkr > 0) {
                                Text(
                                    text = "Remaining Balance: Rs. ${order.remainingAmountPkr} (${order.remainingPaymentMethod})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "Fulfilment: ${order.fulfilmentType} • ${order.deliveryAddressText}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (order.status == OrderStatus.CONFIRMED.name && remainingCancelSec != null && remainingCancelSec > 0L) {
                                Text(
                                    text = "5-minute cancellation window: ${remainingCancelSec / 60}m ${remainingCancelSec % 60}s left before preparation begins.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = { receiptOrder = order }) {
                                    Icon(Icons.Filled.ReceiptLong, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Receipt")
                                }
                                OutlinedButton(onClick = {
                                    PdfReceiptGenerator.saveOrderReceiptPdf(context, order)
                                        .onSuccess { path -> onShowMessage("Saved PDF receipt: $path") }
                                        .onFailure { e -> onShowMessage("PDF error: ${e.localizedMessage}") }
                                }) {
                                    Icon(Icons.Filled.Download, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("PDF")
                                }
                                OutlinedButton(onClick = { onReorder(order) }) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Reorder")
                                }
                                if (canCancel) {
                                    OutlinedButton(
                                        onClick = {
                                            cancelReason = ""
                                            cancelOrderTarget = order
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError)
                                    ) {
                                        Icon(Icons.Filled.Cancel, contentDescription = null)
                                        Spacer(Modifier.width(4.dp))
                                        Text(strings.cancelOrder5Min)
                                    }
                                }
                                if (isCompleted && !order.customerAcknowledged) {
                                    Button(onClick = { onAcknowledgeOrder(order.id) }) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null)
                                        Spacer(Modifier.width(4.dp))
                                        Text(strings.confirmReceipt)
                                    }
                                }
                                if (isCompleted) {
                                    Button(onClick = { reviewOrderTarget = order }) {
                                        Icon(Icons.Filled.RateReview, contentDescription = null)
                                        Spacer(Modifier.width(4.dp))
                                        Text("Write Review")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Visual Screenshot-Friendly Receipt Dialog
    receiptOrder?.let { ord ->
        val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
            .format(ord.createdAt?.toDate() ?: Date())
        AlertDialog(
            onDismissRequest = { receiptOrder = null },
            title = { Text("BITEMATE Official Receipt") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest, RoundedCornerShape(14.dp))
                        .padding(14.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("BITEMATE • Freshly Made. Happily Delivered.", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text("Order ID: ${ord.orderNumber}", fontWeight = FontWeight.Bold)
                    Text("Date: $dateStr", style = MaterialTheme.typography.bodySmall)
                    Text("Customer: ${ord.customerName} (${ord.customerPhone})", style = MaterialTheme.typography.bodySmall)
                    Text("Fulfilment: ${ord.fulfilmentType}", style = MaterialTheme.typography.bodySmall)
                    if (ord.fulfilmentType == "SELF_PICKUP") {
                        Text("Self-Pickup Verification: Present Order ID ${ord.orderNumber} at Latifabad Unit No. 8.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    } else {
                        Text("Address: ${ord.deliveryAddressText}", style = MaterialTheme.typography.bodySmall)
                    }
                    HorizontalDivider()
                    ord.items.forEach { item ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${item.quantity}x ${item.nameEn}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Text("Rs. ${item.lineTotalPkr}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Subtotal (incl. taxes)")
                        Text("Rs. ${ord.subtotalPkr}")
                    }
                    if (ord.discountPkr > 0) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Discount")
                            Text("-Rs. ${ord.discountPkr}")
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Delivery Fee (100% to rider)")
                        Text("Rs. ${ord.deliveryFeePkr}")
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Total", fontWeight = FontWeight.Bold)
                        Text("Rs. ${ord.totalPkr}", fontWeight = FontWeight.Bold)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Advance (${ord.advancePercent}%)")
                        Text("Rs. ${ord.advanceAmountPkr} (${if (ord.paymentVerified) "Verified" else "Pending"})")
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Remaining Balance")
                        Text("Rs. ${ord.remainingAmountPkr}")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    PdfReceiptGenerator.saveOrderReceiptPdf(context, ord)
                        .onSuccess { path -> onShowMessage("PDF saved: $path") }
                        .onFailure { e -> onShowMessage("PDF failed: ${e.localizedMessage}") }
                }) { Text(strings.downloadPdfReceipt) }
            },
            dismissButton = {
                TextButton(onClick = { receiptOrder = null }) { Text("Close") }
            }
        )
    }

    cancelOrderTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { cancelOrderTarget = null },
            title = { Text("Cancel Order ${target.orderNumber}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Refunds are owner-managed after review. Provide an optional cancellation reason:")
                    OutlinedTextField(
                        value = cancelReason,
                        onValueChange = { cancelReason = it.take(250) },
                        label = { Text("Reason") }
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onCancelOrder(target, cancelReason)
                    cancelOrderTarget = null
                }) { Text("Confirm Cancel") }
            },
            dismissButton = {
                TextButton(onClick = { cancelOrderTarget = null }) { Text("Keep Order") }
            }
        )
    }

    reviewOrderTarget?.let { ord ->
        var selectedItemId by remember(ord.id) { mutableStateOf(ord.items.firstOrNull()?.itemId.orEmpty()) }
        var rating by remember { mutableIntStateOf(5) }
        var comment by remember { mutableStateOf("") }
        var photoUri by remember { mutableStateOf<Uri?>(null) }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            photoUri = uri
        }
        AlertDialog(
            onDismissRequest = { reviewOrderTarget = null },
            title = { Text("Review Delivered Dish") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Select Dish from Order ${ord.orderNumber}:", style = MaterialTheme.typography.labelLarge)
                    ord.items.forEach { item ->
                        FilterChip(
                            selected = selectedItemId == item.itemId,
                            onClick = { selectedItemId = item.itemId },
                            label = { Text(item.nameEn) }
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        (1..5).forEach { star ->
                            IconButton(onClick = { rating = star }) {
                                Icon(
                                    imageVector = Icons.Filled.Star,
                                    contentDescription = "$star stars",
                                    tint = if (star <= rating) SaffronSecondary else MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = comment,
                        onValueChange = { comment = it.take(500) },
                        label = { Text("Your Review") },
                        maxLines = 3
                    )
                    OutlinedButton(onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (photoUri == null) "Optional Dish Photo" else "Photo Selected")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (selectedItemId.isNotBlank()) {
                            onSubmitReview(selectedItemId, ord.id, rating, comment, photoUri?.toString().orEmpty())
                        }
                        reviewOrderTarget = null
                    },
                    enabled = selectedItemId.isNotBlank()
                ) { Text("Submit Review") }
            },
            dismissButton = {
                TextButton(onClick = { reviewOrderTarget = null }) { Text("Cancel") }
            }
        )
    }
}
