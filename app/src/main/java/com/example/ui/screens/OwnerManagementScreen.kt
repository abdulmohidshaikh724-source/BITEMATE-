package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.WhatsAppDispatcher
import com.example.data.model.Coupon
import com.example.data.model.FoodCategory
import com.example.data.model.FoodType
import com.example.data.model.ItemReview
import com.example.data.model.MenuItem
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.OwnerPrivateSettings
import com.example.data.model.PublicBusinessConfig
import com.example.ui.components.StatusPill
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning

/**
 * Private Owner-Only Management Console.
 * Strictly visible and accessible ONLY when the signed-in Google account is verified owner.
 * Enforces owner-level PIN re-authentication for sensitive operations if configured.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OwnerManagementScreen(
    orders: List<Order>,
    menuItems: List<MenuItem>,
    categories: List<FoodCategory>,
    coupons: List<Coupon>,
    reviews: List<ItemReview>,
    publicConfig: PublicBusinessConfig,
    privateSettings: OwnerPrivateSettings?,
    onSavePublicConfig: (PublicBusinessConfig) -> Unit,
    onSavePrivateSettings: (OwnerPrivateSettings) -> Unit,
    onToggleDishAvailability: (MenuItem) -> Unit,
    onSaveMenuItem: (MenuItem, Boolean) -> Unit,
    onSaveCategory: (FoodCategory, Boolean) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onBulkPriceUpdate: (Int) -> Unit,
    onUpdateOrder: (Order, OrderStatus?, Boolean?, String?, Long?, String?, String?) -> Unit,
    onRetryWhatsApp: (Order) -> Unit,
    onSaveCoupon: (Coupon) -> Unit,
    onModerateReview: (String, Boolean, String) -> Unit,
    hashSecret: (String) -> String,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var sensitiveUnlocked by remember(privateSettings?.securityPinHash) {
        mutableStateOf(privateSettings?.securityPinHash.isNullOrBlank())
    }
    var pinEntry by remember { mutableStateOf("") }

    val tabs = listOf("Orders", "Menu", "Business", "Admin & WA")

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Private Owner Management", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    if (privateSettings == null || !privateSettings.whatsappConfigured) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = StatusWarning)
                            Text(
                                "WhatsApp Business webhook not configured yet. Orders still save reliably to this private fallback queue.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            TabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { idx, title ->
                    Tab(selected = selectedTab == idx, onClick = { selectedTab = idx }, text = { Text(title) })
                }
            }

            when (selectedTab) {
                // TAB 0: ORDERS FALLBACK, PAYMENT PROOF & WHATSAPP RETRY
                0 -> {
                    var rejectTarget by remember { mutableStateOf<Order?>(null) }
                    var rejectReason by remember { mutableStateOf("") }
                    var refundTarget by remember { mutableStateOf<Order?>(null) }
                    var refundAmt by remember { mutableStateOf("") }
                    var refundReason by remember { mutableStateOf("") }

                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(orders, key = { it.id }) { order ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${order.orderNumber} • ${order.customerName}", fontWeight = FontWeight.Bold)
                                        StatusPill(order.status, isWarning = order.status == OrderStatus.AWAITING_OWNER_CONFIRMATION.name)
                                    }
                                    Text("Phone: ${order.customerPhone} • ${order.fulfilmentType}", style = MaterialTheme.typography.bodySmall)
                                    Text("Items: ${order.items.joinToString { "${it.quantity}x ${it.nameEn}" }}", style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        "Total: Rs. ${order.totalPkr} | Advance (${order.advancePercent}%): Rs. ${order.advanceAmountPkr} [${if (order.paymentVerified) "VERIFIED" else "UNVERIFIED"}]",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (order.paymentReference.isNotBlank() || order.paymentProofUri.isNotBlank()) {
                                        Text("Payment Proof Ref: ${order.paymentReference} ${if (order.paymentProofUri.isNotBlank()) "(Screenshot attached)" else ""}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (order.customerInstructions.isNotBlank()) {
                                        Text("Customer Note: ${order.customerInstructions}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text(
                                        "WhatsApp Alert Status: ${order.whatsappDispatchStatus} (Attempts: ${order.whatsappAttempts}) ${order.whatsappLastError}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (order.whatsappDispatchStatus == "SENT") StatusSuccess else StatusWarning
                                    )

                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (!order.paymentVerified) {
                                            OutlinedButton(onClick = {
                                                onUpdateOrder(order, OrderStatus.PAYMENT_VERIFIED, true, null, null, null, null)
                                            }) {
                                                Icon(Icons.Filled.Check, contentDescription = null)
                                                Spacer(Modifier.width(4.dp))
                                                Text("Verify Payment")
                                            }
                                        }
                                        if (order.status in listOf(OrderStatus.PAYMENT_SUBMITTED.name, OrderStatus.PAYMENT_VERIFIED.name, OrderStatus.AWAITING_OWNER_CONFIRMATION.name)) {
                                            Button(onClick = {
                                                onUpdateOrder(order, OrderStatus.CONFIRMED, null, null, null, null, null)
                                            }) { Text("Confirm Order") }
                                            OutlinedButton(onClick = {
                                                rejectReason = ""
                                                rejectTarget = order
                                            }) {
                                                Icon(Icons.Filled.Close, contentDescription = null, tint = StatusError)
                                                Text("Reject", color = StatusError)
                                            }
                                        }
                                        if (order.status == OrderStatus.CONFIRMED.name) {
                                            Button(onClick = { onUpdateOrder(order, OrderStatus.PREPARING, null, null, null, null, null) }) {
                                                Text("Start Preparing")
                                            }
                                        }
                                        if (order.status == OrderStatus.PREPARING.name) {
                                            val next = if (order.fulfilmentType == "SELF_PICKUP") OrderStatus.SELF_PICKUP_READY else OrderStatus.READY
                                            Button(onClick = { onUpdateOrder(order, next, null, null, null, null, null) }) {
                                                Text(if (next == OrderStatus.SELF_PICKUP_READY) "Mark Pickup Ready" else "Mark Ready")
                                            }
                                        }
                                        if (order.status == OrderStatus.SELF_PICKUP_READY.name) {
                                            Button(onClick = { onUpdateOrder(order, OrderStatus.COLLECTED, null, null, null, null, null) }) {
                                                Text("Mark Collected")
                                            }
                                        }
                                        if (order.whatsappDispatchStatus != "SENT") {
                                            OutlinedButton(onClick = { onRetryWhatsApp(order) }) {
                                                Icon(Icons.Filled.Refresh, contentDescription = null)
                                                Spacer(Modifier.width(4.dp))
                                                Text("Retry WA Webhook")
                                            }
                                        }
                                        val waNum = privateSettings?.ownerWhatsappNumber.orEmpty()
                                        if (waNum.isNotBlank()) {
                                            OutlinedButton(onClick = {
                                                val intent = WhatsAppDispatcher.openWhatsAppUrlIntent(
                                                    waNum,
                                                    WhatsAppDispatcher.formatOrderSummaryForOwner(order)
                                                )
                                                WhatsAppDispatcher.launchSafe(context, intent)
                                            }) { Text("Open WA Copy") }
                                        }
                                        OutlinedButton(onClick = {
                                            refundAmt = order.advanceAmountPkr.toString()
                                            refundReason = ""
                                            refundTarget = order
                                        }) { Text("Manage Refund") }
                                    }
                                }
                            }
                        }
                    }

                    rejectTarget?.let { ord ->
                        AlertDialog(
                            onDismissRequest = { rejectTarget = null },
                            title = { Text("Reject ${ord.orderNumber}") },
                            text = {
                                OutlinedTextField(
                                    value = rejectReason,
                                    onValueChange = { rejectReason = it },
                                    label = { Text("Rejection Reason") }
                                )
                            },
                            confirmButton = {
                                Button(onClick = {
                                    onUpdateOrder(ord, OrderStatus.REJECTED, null, rejectReason.ifBlank { "Rejected by owner" }, null, null, null)
                                    rejectTarget = null
                                }) { Text("Reject Order") }
                            },
                            dismissButton = { TextButton(onClick = { rejectTarget = null }) { Text("Cancel") } }
                        )
                    }

                    refundTarget?.let { ord ->
                        AlertDialog(
                            onDismissRequest = { refundTarget = null },
                            title = { Text("Owner-Managed Refund (${ord.orderNumber})") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(value = refundAmt, onValueChange = { refundAmt = it.filter { c -> c.isDigit() } }, label = { Text("Refund Amount (PKR)") })
                                    OutlinedTextField(value = refundReason, onValueChange = { refundReason = it }, label = { Text("Decision & Reason") })
                                }
                            },
                            confirmButton = {
                                Button(onClick = {
                                    val amt = refundAmt.toLongOrNull() ?: 0L
                                    onUpdateOrder(ord, null, null, null, amt, "APPROVED_PROCESSED", refundReason.ifBlank { "Owner refund issued" })
                                    refundTarget = null
                                }) { Text("Record Refund") }
                            },
                            dismissButton = { TextButton(onClick = { refundTarget = null }) { Text("Cancel") } }
                        )
                    }
                }

                // TAB 1: MENU & CATEGORIES
                1 -> {
                    var showAddDish by remember { mutableStateOf(false) }
                    var showAddCategory by remember { mutableStateOf(false) }
                    var bulkPercent by remember { mutableStateOf("5") }

                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { showAddDish = true }, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Filled.Add, contentDescription = null)
                                    Text(" Add Dish")
                                }
                                OutlinedButton(onClick = { showAddCategory = true }, modifier = Modifier.weight(1f)) {
                                    Text("+ Category")
                                }
                            }
                        }
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = bulkPercent,
                                        onValueChange = { bulkPercent = it.take(4) },
                                        label = { Text("Bulk Price % (e.g. 5 or -5)") },
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(onClick = {
                                        val pct = bulkPercent.toIntOrNull()
                                        if (pct != null && pct in -50..100) onBulkPriceUpdate(pct)
                                        else onShowMessage("Enter -50 to 100")
                                    }) { Text("Apply Bulk") }
                                }
                            }
                        }
                        item { Text("Categories (${categories.size})", style = MaterialTheme.typography.titleMedium) }
                        items(categories, key = { "ocat_${it.id}" }) { cat ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("${cat.sortOrder}. ${cat.nameEn} (${cat.nameUr})")
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Switch(checked = cat.visible, onCheckedChange = { onSaveCategory(cat.copy(visible = it), false) })
                                    TextButton(onClick = { onDeleteCategory(cat.id) }) { Text("Del", color = StatusError) }
                                }
                            }
                        }
                        item {
                            HorizontalDivider()
                            Text("Menu Items (${menuItems.size})", style = MaterialTheme.typography.titleMedium)
                        }
                        items(menuItems, key = { "omenu_${it.id}" }) { dish ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)) {
                                Row(
                                    Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(dish.nameEn, fontWeight = FontWeight.SemiBold)
                                        Text("Rs. ${dish.pricePkr} • ${if (dish.available) "Available" else "Sold Out"}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Switch(checked = dish.available, onCheckedChange = { onToggleDishAvailability(dish) })
                                }
                            }
                        }
                    }

                    if (showAddDish) {
                        var nameEn by remember { mutableStateOf("") }
                        var nameUr by remember { mutableStateOf("") }
                        var desc by remember { mutableStateOf("") }
                        var price by remember { mutableStateOf("500") }
                        var catId by remember { mutableStateOf(categories.firstOrNull()?.id ?: "cat_pakistani") }
                        var foodType by remember { mutableStateOf(FoodType.NON_VEG.name) }
                        AlertDialog(
                            onDismissRequest = { showAddDish = false },
                            title = { Text("Add New Menu Dish") },
                            text = {
                                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(value = nameEn, onValueChange = { nameEn = it }, label = { Text("Dish Name (English) *") })
                                    OutlinedTextField(value = nameUr, onValueChange = { nameUr = it }, label = { Text("Dish Name (Urdu)") })
                                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") })
                                    OutlinedTextField(value = price, onValueChange = { price = it.filter { c -> c.isDigit() } }, label = { Text("Price (PKR tax incl.) *") })
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        categories.take(6).forEach { c ->
                                            FilterChip(selected = catId == c.id, onClick = { catId = c.id }, label = { Text(c.nameEn) })
                                        }
                                    }
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FoodType.entries.forEach { ft ->
                                            FilterChip(selected = foodType == ft.name, onClick = { foodType = ft.name }, label = { Text(ft.name) })
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        onSaveMenuItem(
                                            MenuItem(
                                                nameEn = nameEn.trim(),
                                                nameUr = nameUr.ifBlank { nameEn.trim() },
                                                descriptionEn = desc.trim(),
                                                categoryId = catId,
                                                pricePkr = price.toLongOrNull() ?: 500L,
                                                foodType = foodType,
                                                available = true
                                            ),
                                            true
                                        )
                                        showAddDish = false
                                    },
                                    enabled = nameEn.isNotBlank() && (price.toLongOrNull() ?: 0L) > 0L
                                ) { Text("Save Dish") }
                            },
                            dismissButton = { TextButton(onClick = { showAddDish = false }) { Text("Cancel") } }
                        )
                    }

                    if (showAddCategory) {
                        var catEn by remember { mutableStateOf("") }
                        var catUr by remember { mutableStateOf("") }
                        AlertDialog(
                            onDismissRequest = { showAddCategory = false },
                            title = { Text("Add Food Category") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(value = catEn, onValueChange = { catEn = it }, label = { Text("Category Name (EN)") })
                                    OutlinedTextField(value = catUr, onValueChange = { catUr = it }, label = { Text("Category Name (UR)") })
                                }
                            },
                            confirmButton = {
                                Button(onClick = {
                                    onSaveCategory(
                                        FoodCategory(nameEn = catEn.trim(), nameUr = catUr.ifBlank { catEn.trim() }, sortOrder = (categories.size + 1).toLong(), visible = true),
                                        true
                                    )
                                    showAddCategory = false
                                }, enabled = catEn.isNotBlank()) { Text("Create") }
                            },
                            dismissButton = { TextButton(onClick = { showAddCategory = false }) { Text("Cancel") } }
                        )
                    }
                }

                // TAB 2: BUSINESS, HOURS & DELIVERY
                2 -> {
                    var openNow by remember(publicConfig.orderingOpen) { mutableStateOf(publicConfig.orderingOpen) }
                    var closureNotice by remember(publicConfig.closureNotice) { mutableStateOf(publicConfig.closureNotice) }
                    var publicPhone by remember(publicConfig.publicPhone) { mutableStateOf(publicConfig.publicPhone) }
                    var publicWa by remember(publicConfig.publicWhatsapp) { mutableStateOf(publicConfig.publicWhatsapp) }
                    var publicEmail by remember(publicConfig.publicEmail) { mutableStateOf(publicConfig.publicEmail) }
                    var outletAddr by remember(publicConfig.outletAddress) { mutableStateOf(publicConfig.outletAddress) }
                    var weeklyHours by remember(publicConfig.weeklyHoursJson) { mutableStateOf(publicConfig.weeklyHoursJson) }
                    var maxKm by remember(publicConfig.maxDeliveryKm) { mutableStateOf(publicConfig.maxDeliveryKm.toString()) }
                    var baseFee by remember(publicConfig.baseFeeUnder1Km) { mutableStateOf(publicConfig.baseFeeUnder1Km.toString()) }
                    var stepFee by remember(publicConfig.extraKmStepFee) { mutableStateOf(publicConfig.extraKmStepFee.toString()) }
                    var riderEnabled by remember(publicConfig.riderApplicationEnabled) { mutableStateOf(publicConfig.riderApplicationEnabled) }
                    var deviceBind by remember(publicConfig.deviceBindingEnforced) { mutableStateOf(publicConfig.deviceBindingEnforced) }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("BITEMATE Ordering Service Open", style = MaterialTheme.typography.titleMedium)
                            Switch(checked = openNow, onCheckedChange = { openNow = it })
                        }
                        OutlinedTextField(value = closureNotice, onValueChange = { closureNotice = it }, label = { Text("Holiday / Emergency Closure Notice") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = publicPhone, onValueChange = { publicPhone = it }, label = { Text("Public Business Phone") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = publicWa, onValueChange = { publicWa = it }, label = { Text("Public Support WhatsApp Number") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = publicEmail, onValueChange = { publicEmail = it }, label = { Text("Public Business Email") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = outletAddr, onValueChange = { outletAddr = it }, label = { Text("Outlet Address") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = weeklyHours, onValueChange = { weeklyHours = it }, label = { Text("Weekly Opening Hours") }, modifier = Modifier.fillMaxWidth(), maxLines = 4)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = maxKm, onValueChange = { maxKm = it }, label = { Text("Max KM") }, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = baseFee, onValueChange = { baseFee = it }, label = { Text("<=1km Fee") }, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = stepFee, onValueChange = { stepFee = it }, label = { Text("+1km Fee") }, modifier = Modifier.weight(1f))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Show 'Become a Rider' Info Entry")
                            Switch(checked = riderEnabled, onCheckedChange = { riderEnabled = it })
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Enforce Single-Device Binding")
                            Switch(checked = deviceBind, onCheckedChange = { deviceBind = it })
                        }
                        Button(
                            onClick = {
                                onSavePublicConfig(
                                    publicConfig.copy(
                                        orderingOpen = openNow,
                                        closureNotice = closureNotice,
                                        publicPhone = publicPhone,
                                        publicWhatsapp = publicWa,
                                        publicEmail = publicEmail,
                                        outletAddress = outletAddr,
                                        weeklyHoursJson = weeklyHours,
                                        maxDeliveryKm = maxKm.toDoubleOrNull() ?: 15.0,
                                        baseFeeUnder1Km = baseFee.toLongOrNull() ?: 80L,
                                        extraKmStepFee = stepFee.toLongOrNull() ?: 30L,
                                        riderApplicationEnabled = riderEnabled,
                                        deviceBindingEnforced = deviceBind
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Save Public Business Settings") }
                    }
                }

                // TAB 3: PRIVATE WHATSAPP, PAYMENT ACCOUNTS, COUPONS, REVIEWS & ANALYTICS
                3 -> {
                    if (!sensitiveUnlocked) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(8.dp))
                            Text("Re-Authentication Required", style = MaterialTheme.typography.titleMedium)
                            Text("Enter your owner security PIN to access payment settings, WhatsApp webhook config, and analytics.", style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(12.dp))
                            OutlinedTextField(
                                value = pinEntry,
                                onValueChange = { pinEntry = it },
                                label = { Text("Owner Security PIN") },
                                visualTransformation = PasswordVisualTransformation()
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(onClick = {
                                if (hashSecret(pinEntry) == privateSettings?.securityPinHash) {
                                    sensitiveUnlocked = true
                                    pinEntry = ""
                                } else {
                                    onShowMessage("Incorrect Owner PIN")
                                }
                            }) { Text("Unlock Sensitive Controls") }
                        }
                    } else {
                        val currentPriv = privateSettings ?: OwnerPrivateSettings(id = "settings")
                        var ownerWa by remember(currentPriv.ownerWhatsappNumber) { mutableStateOf(currentPriv.ownerWhatsappNumber) }
                        var webhookUrl by remember(currentPriv.whatsappWebhookUrl) { mutableStateOf(currentPriv.whatsappWebhookUrl) }
                        var jcNum by remember(currentPriv.jazzcashAccountNumber) { mutableStateOf(currentPriv.jazzcashAccountNumber) }
                        var epNum by remember(currentPriv.easypaisaAccountNumber) { mutableStateOf(currentPriv.easypaisaAccountNumber) }
                        var bankIban by remember(currentPriv.bankIban) { mutableStateOf(currentPriv.bankIban) }
                        var newPin by remember { mutableStateOf("") }
                        var couponCode by remember { mutableStateOf("") }
                        var couponVal by remember { mutableStateOf("10") }

                        val totalRevenue = orders.filter { it.paymentVerified }.sumOf { it.totalPkr }
                        val pendingOrders = orders.count { it.status in listOf("PAYMENT_SUBMITTED", "AWAITING_OWNER_CONFIRMATION") }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Analytics Snapshot", style = MaterialTheme.typography.titleMedium)
                                    Text("Total Orders: ${orders.size} • Awaiting Action: $pendingOrders")
                                    Text("Verified Revenue: Rs. $totalRevenue")
                                }
                            }

                            Text("WhatsApp Business API Integration", style = MaterialTheme.typography.titleMedium)
                            OutlinedTextField(value = ownerWa, onValueChange = { ownerWa = it }, label = { Text("Owner WhatsApp Number (with country code, e.g. 923...)") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = webhookUrl, onValueChange = { webhookUrl = it }, label = { Text("HTTPS WhatsApp Business Relay / Cloud Function URL") }, modifier = Modifier.fillMaxWidth())

                            Text("Private Payment Settlement Accounts", style = MaterialTheme.typography.titleMedium)
                            OutlinedTextField(value = jcNum, onValueChange = { jcNum = it }, label = { Text("JazzCash Account Number") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = epNum, onValueChange = { epNum = it }, label = { Text("Easypaisa Account Number") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = bankIban, onValueChange = { bankIban = it }, label = { Text("Bank IBAN") }, modifier = Modifier.fillMaxWidth())

                            OutlinedTextField(
                                value = newPin,
                                onValueChange = { newPin = it.take(12) },
                                label = { Text("Set/Update Owner Security PIN (Optional)") },
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Button(
                                onClick = {
                                    val pinHash = if (newPin.isNotBlank()) hashSecret(newPin) else currentPriv.securityPinHash
                                    onSavePrivateSettings(
                                        currentPriv.copy(
                                            ownerWhatsappNumber = ownerWa,
                                            whatsappWebhookUrl = webhookUrl,
                                            jazzcashAccountNumber = jcNum,
                                            easypaisaAccountNumber = epNum,
                                            bankIban = bankIban,
                                            securityPinHash = pinHash
                                        )
                                    )
                                    newPin = ""
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Save Private Settings") }

                            HorizontalDivider()
                            Text("Create Coupon", style = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = couponCode, onValueChange = { couponCode = it.uppercase() }, label = { Text("Code") }, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = couponVal, onValueChange = { couponVal = it.filter { c -> c.isDigit() } }, label = { Text("% Off") }, modifier = Modifier.weight(1f))
                                Button(onClick = {
                                    if (couponCode.isNotBlank()) {
                                        onSaveCoupon(
                                            Coupon(
                                                code = couponCode,
                                                title = "$couponVal% Off Promo",
                                                discountType = "PERCENTAGE",
                                                discountValue = couponVal.toLongOrNull() ?: 10L,
                                                minOrderPkr = 500L
                                            )
                                        )
                                        couponCode = ""
                                    }
                                }) { Text("Add") }
                            }

                            if (reviews.isNotEmpty()) {
                                HorizontalDivider()
                                Text("Review Moderation (${reviews.size})", style = MaterialTheme.typography.titleMedium)
                                reviews.take(10).forEach { rev ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text("${rev.authorName} (★${rev.rating}): ${rev.comment}", style = MaterialTheme.typography.bodySmall)
                                        }
                                        TextButton(onClick = {
                                            onModerateReview(rev.id, !rev.hiddenByOwner, rev.ownerReply)
                                        }) { Text(if (rev.hiddenByOwner) "Unhide" else "Hide") }
                                    }
                                }
                            }

                            HorizontalDivider()
                            Text("Future Outlets & Staff Architecture", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Outlets: ${currentPriv.futureOutletsJson}\nStaff Roles: ${currentPriv.futureStaffRolesJson}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
