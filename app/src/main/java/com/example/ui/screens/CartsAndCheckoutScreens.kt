package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.core.DeliveryCalculator
import com.example.data.model.AddressLabel
import com.example.data.model.Coupon
import com.example.data.model.CustomerAddress
import com.example.data.model.FulfilmentType
import com.example.data.model.MenuItem
import com.example.data.model.PaymentMethod
import com.example.data.model.PublicBusinessConfig
import com.example.data.model.SavedCart
import com.example.data.model.UserProfile
import com.example.localization.AppStrings
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusWarning
import com.google.android.gms.location.LocationServices

@Composable
fun SavedCartsScreen(
    carts: List<SavedCart>,
    selectedCartId: String?,
    menuItems: List<MenuItem>,
    maxCartsAllowed: Int,
    strings: AppStrings,
    onSelectCart: (String) -> Unit,
    onCreateCart: (String) -> Unit,
    onRenameCart: (SavedCart, String) -> Unit,
    onDuplicateCart: (SavedCart) -> Unit,
    onDeleteCart: (String) -> Unit,
    onUpdateQty: (SavedCart, Int, Long) -> Unit,
    onUpdateInstructions: (SavedCart, String) -> Unit,
    onCheckoutCart: (SavedCart) -> Unit,
    onBrowseMenu: () -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var cartToRename by remember { mutableStateOf<SavedCart?>(null) }
    var dialogText by remember { mutableStateOf("") }

    val menuById = remember(menuItems) { menuItems.associateBy { it.id } }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(strings.savedCartsTitle, style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = "${carts.size} / $maxCartsAllowed carts used • Private & separate checkout",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = {
                            dialogText = "Cart ${carts.size + 1}"
                            showCreateDialog = true
                        },
                        enabled = carts.size < maxCartsAllowed,
                        modifier = Modifier.testTag("create_cart_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(strings.createCart)
                    }
                }
            }

            if (carts.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.ShoppingCart,
                        title = "No saved carts yet",
                        subtitle = "Create up to $maxCartsAllowed separate named carts, or add any dish from the menu.",
                        actionLabel = "Browse Menu",
                        onAction = onBrowseMenu
                    )
                }
            } else {
                items(carts, key = { it.id }) { cart ->
                    val isSelected = cart.id == selectedCartId || (selectedCartId == null && carts.firstOrNull()?.id == cart.id)
                    val refreshedSubtotal = cart.items.sumOf { line ->
                        val live = menuById[line.itemId]
                        (live?.pricePkr ?: line.unitPricePkr) * line.quantity
                    }
                    val hasPriceChanges = cart.items.any { line ->
                        val live = menuById[line.itemId]
                        live != null && live.pricePkr != line.unitPricePkr
                    }
                    val hasSoldOut = cart.items.any { line ->
                        val live = menuById[line.itemId]
                        live == null || !live.available
                    }
                    var instructionsText by remember(cart.id, cart.specialInstructions) {
                        mutableStateOf(cart.specialInstructions)
                    }

                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLowest
                        ),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectCart(cart.id) }
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(cart.name, style = MaterialTheme.typography.titleMedium)
                                    if (isSelected) {
                                        StatusPill(text = "Active")
                                    }
                                }
                                Row {
                                    IconButton(onClick = {
                                        dialogText = cart.name
                                        cartToRename = cart
                                    }) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Rename cart")
                                    }
                                    IconButton(
                                        onClick = { onDuplicateCart(cart) },
                                        enabled = carts.size < maxCartsAllowed
                                    ) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = "Duplicate cart")
                                    }
                                    IconButton(onClick = { onDeleteCart(cart.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete cart", tint = StatusError)
                                    }
                                }
                            }

                            if (hasPriceChanges) {
                                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(10.dp)) {
                                    Text(
                                        text = "Prices automatically refreshed to current BITEMATE menu rates.",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }
                            if (hasSoldOut) {
                                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(10.dp)) {
                                    Text(
                                        text = "One or more items in this cart are sold out. Remove them before checkout.",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }

                            if (cart.items.isEmpty()) {
                                Text(
                                    text = "Cart is empty. Add dishes from Menu.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                cart.items.forEachIndexed { idx, line ->
                                    val live = menuById[line.itemId]
                                    val livePrice = live?.pricePkr ?: line.unitPricePkr
                                    val soldOut = live == null || !live.available
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                text = line.nameEn + if (soldOut) " (SOLD OUT)" else "",
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = if (soldOut) StatusError else MaterialTheme.colorScheme.onSurface
                                            )
                                            if (line.selectedOption.isNotBlank() || line.specialInstructions.isNotBlank()) {
                                                Text(
                                                    text = listOf(line.selectedOption, line.specialInstructions).filter { it.isNotBlank() }.joinToString(" • "),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = "Rs. $livePrice × ${line.quantity} = Rs. ${livePrice * line.quantity}",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(onClick = { onUpdateQty(cart, idx, line.quantity - 1) }) {
                                                Icon(Icons.Filled.Remove, contentDescription = "Decrease")
                                            }
                                            Text("${line.quantity}", style = MaterialTheme.typography.titleMedium)
                                            IconButton(onClick = { onUpdateQty(cart, idx, line.quantity + 1) }) {
                                                Icon(Icons.Filled.Add, contentDescription = "Increase")
                                            }
                                        }
                                    }
                                    if (idx < cart.items.lastIndex) HorizontalDivider()
                                }

                                OutlinedTextField(
                                    value = instructionsText,
                                    onValueChange = { instructionsText = it.take(300) },
                                    label = { Text("Cart Instructions (optional)") },
                                    trailingIcon = {
                                        TextButton(onClick = { onUpdateInstructions(cart, instructionsText) }) {
                                            Text("Save")
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    maxLines = 2
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("Subtotal (tax incl.)", style = MaterialTheme.typography.labelSmall)
                                        Text(
                                            text = "Rs. $refreshedSubtotal",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Button(
                                        onClick = { onCheckoutCart(cart) },
                                        enabled = cart.items.isNotEmpty() && !hasSoldOut,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("checkout_cart_${cart.id}")
                                    ) {
                                        Text(strings.checkoutThisCart)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create Named Cart") },
            text = {
                OutlinedTextField(
                    value = dialogText,
                    onValueChange = { dialogText = it.take(50) },
                    label = { Text("Cart Name (e.g., Family Dinner)") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (dialogText.isNotBlank()) onCreateCart(dialogText.trim())
                    showCreateDialog = false
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            }
        )
    }

    cartToRename?.let { target ->
        AlertDialog(
            onDismissRequest = { cartToRename = null },
            title = { Text("Rename Cart") },
            text = {
                OutlinedTextField(
                    value = dialogText,
                    onValueChange = { dialogText = it.take(50) },
                    label = { Text("New Cart Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (dialogText.isNotBlank()) onRenameCart(target, dialogText.trim())
                    cartToRename = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { cartToRename = null }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun CheckoutScreen(
    cart: SavedCart,
    menuItems: List<MenuItem>,
    config: PublicBusinessConfig,
    profile: UserProfile?,
    addresses: List<CustomerAddress>,
    coupons: List<Coupon>,
    strings: AppStrings,
    onBack: () -> Unit,
    onAddAddress: (CustomerAddress) -> Unit,
    onUpdatePhoneInProfile: (String) -> Unit,
    onSubmitOrder: (
        fulfilment: FulfilmentType,
        address: CustomerAddress?,
        advancePercent: Int,
        paymentMethod: PaymentMethod,
        paymentReference: String,
        paymentProofUri: String,
        remainingMethod: String,
        instructions: String,
        coupon: Coupon?,
        idempotencyKey: String
    ) -> Unit,
    newIdempotencyKey: () -> String
) {
    val context = LocalContext.current
    val menuById = remember(menuItems) { menuItems.associateBy { it.id } }

    // Refresh cart item prices from live menu
    val liveLines = remember(cart, menuById) {
        cart.items.mapNotNull { line ->
            val live = menuById[line.itemId] ?: return@mapNotNull null
            line.copy(nameEn = live.nameEn, unitPricePkr = live.pricePkr)
        }
    }
    val hasUnavailable = remember(cart, menuById) {
        cart.items.any { menuById[it.itemId]?.available != true }
    }

    var fulfilment by remember { mutableStateOf(FulfilmentType.DELIVERY) }
    var selectedAddressId by remember(addresses) { mutableStateOf(addresses.firstOrNull()?.id) }
    val selectedAddress = remember(addresses, selectedAddressId) {
        addresses.firstOrNull { it.id == selectedAddressId } ?: addresses.firstOrNull()
    }
    var showAddAddressDialog by remember { mutableStateOf(false) }

    var couponInput by remember { mutableStateOf("") }
    var appliedCoupon by remember { mutableStateOf<Coupon?>(null) }

    var advancePercent by remember { mutableIntStateOf(70) }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.JAZZCASH_TRANSFER) }
    var remainingMethod by remember { mutableStateOf("Cash to Rider") }
    var paymentReference by remember { mutableStateOf("") }
    var paymentProofUri by remember { mutableStateOf<Uri?>(null) }
    var orderInstructions by remember { mutableStateOf(cart.specialInstructions) }
    var phoneInput by remember(profile?.phoneNumber) { mutableStateOf(profile?.phoneNumber.orEmpty()) }

    val idempotencyKey = remember(cart.id) { newIdempotencyKey() }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> paymentProofUri = uri }
    )

    val subtotalPkr = liveLines.sumOf { it.lineTotalPkr }
    val discountPkr = remember(appliedCoupon, subtotalPkr) {
        val c = appliedCoupon
        if (c == null || !c.active || subtotalPkr < c.minOrderPkr) 0L
        else {
            val raw = if (c.discountType == "PERCENTAGE") (subtotalPkr * c.discountValue) / 100L else c.discountValue
            raw.coerceAtMost(c.maxDiscountPkr.coerceAtLeast(1L)).coerceAtMost((subtotalPkr - 1L).coerceAtLeast(0L))
        }
    }

    val deliveryQuote = remember(fulfilment, selectedAddress, config) {
        if (fulfilment == FulfilmentType.SELF_PICKUP) null
        else selectedAddress?.let {
            DeliveryCalculator.quoteDelivery(
                distanceKm = it.distanceKm,
                maxDeliveryKm = config.maxDeliveryKm,
                baseFeeUnder1Km = config.baseFeeUnder1Km.toInt(),
                extraKmStepFee = config.extraKmStepFee.toInt()
            )
        }
    }
    val deliveryFeePkr = deliveryQuote?.feePkr?.toLong() ?: 0L
    val totalPkr = (subtotalPkr - discountPkr + deliveryFeePkr).coerceAtLeast(1L)
    val advanceAmountPkr = if (advancePercent == 100) totalPkr else ((totalPkr * 70L + 99L) / 100L).coerceAtMost(totalPkr)
    val remainingPkr = (totalPkr - advanceAmountPkr).coerceAtLeast(0L)

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Checkout: ${cart.name}", style = MaterialTheme.typography.headlineSmall)
                TextButton(onClick = onBack) { Text("Back") }
            }

            if (!config.orderingOpen) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = StatusError)
                        Text(
                            text = "${strings.closedNow}. ${config.closureNotice} ${config.nextOpeningText}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            // Phone requirement check
            if ((profile?.phoneNumber?.trim()?.length ?: 0) < 7) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Customer Phone Number Required", style = MaterialTheme.typography.titleSmall)
                        Text("Required for owner WhatsApp order details and delivery coordination.", style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = phoneInput,
                                onValueChange = { phoneInput = it.take(20) },
                                label = { Text("Phone (e.g., 03001234567)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(onClick = { onUpdatePhoneInProfile(phoneInput) }) {
                                Text("Save")
                            }
                        }
                    }
                }
            }

            // Fulfilment Choice
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("1. Delivery or Self-Pickup", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(
                            selected = fulfilment == FulfilmentType.DELIVERY,
                            onClick = {
                                fulfilment = FulfilmentType.DELIVERY
                                remainingMethod = "Cash to Rider"
                            },
                            label = { Text(strings.delivery) }
                        )
                        FilterChip(
                            selected = fulfilment == FulfilmentType.SELF_PICKUP,
                            onClick = {
                                fulfilment = FulfilmentType.SELF_PICKUP
                                remainingMethod = "Cash at Outlet"
                            },
                            label = { Text(strings.selfPickup) }
                        )
                    }

                    if (fulfilment == FulfilmentType.DELIVERY) {
                        Text(strings.deliveryFeeRiderNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        if (addresses.isEmpty()) {
                            OutlinedButton(onClick = { showAddAddressDialog = true }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Filled.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Add Hyderabad Delivery Address")
                            }
                        } else {
                            addresses.forEach { addr ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedAddressId = addr.id }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(selected = selectedAddress?.id == addr.id, onClick = { selectedAddressId = addr.id })
                                    Column(Modifier.weight(1f)) {
                                        Text("${addr.label} • ${addr.area}", style = MaterialTheme.typography.titleSmall)
                                        Text("${addr.formattedAddress()} (${addr.distanceKm} km)", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                            TextButton(onClick = { showAddAddressDialog = true }) {
                                Text("+ Add Another Address")
                            }
                        }

                        if (deliveryQuote != null && !deliveryQuote.withinCoverage) {
                            Text(
                                text = "Outside coverage (${deliveryQuote.distanceKm} km > ${config.maxDeliveryKm} km max). Choose Self-Pickup or a closer Hyderabad address.",
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusError
                            )
                        }
                    } else {
                        Text(
                            text = "Pickup Location: ${config.outletAddress}\n${config.pickupInfo}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            // Items & Latest Prices + Coupon
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("2. Order Summary (Latest Prices, Tax Inclusive)", style = MaterialTheme.typography.titleMedium)
                    liveLines.forEach { line ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${line.quantity}x ${line.nameEn}", modifier = Modifier.weight(1f))
                            Text("Rs. ${line.lineTotalPkr}", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    HorizontalDivider()
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = couponInput,
                            onValueChange = { couponInput = it.uppercase().take(24) },
                            label = { Text("Coupon Code") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            appliedCoupon = coupons.firstOrNull {
                                it.active && it.code.equals(couponInput.trim(), ignoreCase = true)
                            }
                        }) { Text("Apply") }
                    }
                    if (coupons.any { it.active }) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            coupons.filter { it.active }.forEach { c ->
                                FilterChip(
                                    selected = appliedCoupon?.code == c.code,
                                    onClick = {
                                        couponInput = c.code
                                        appliedCoupon = c
                                    },
                                    label = { Text("${c.code} (Min Rs.${c.minOrderPkr})") }
                                )
                            }
                        }
                    }
                }
            }

            // Payment Breakdown (70% or 100% Advance)
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("3. Advance Payment (70% or 100%)", style = MaterialTheme.typography.titleMedium)
                    Text(strings.noCodNote, style = MaterialTheme.typography.bodySmall, color = StatusWarning)

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(
                            selected = advancePercent == 70,
                            onClick = { advancePercent = 70 },
                            label = { Text("${strings.advance70Label}") }
                        )
                        FilterChip(
                            selected = advancePercent == 100,
                            onClick = { advancePercent = 100 },
                            label = { Text("${strings.advance100Label}") }
                        )
                    }

                    Text("Payment Method (Manual Verification / Owner Review):", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            PaymentMethod.JAZZCASH_TRANSFER to "JazzCash Transfer",
                            PaymentMethod.EASYPAISA_TRANSFER to "Easypaisa Transfer",
                            PaymentMethod.BANK_TRANSFER to "Bank Transfer"
                        ).forEach { (method, label) ->
                            FilterChip(
                                selected = paymentMethod == method,
                                onClick = { paymentMethod = method },
                                label = { Text(label) }
                            )
                        }
                    }

                    if (advancePercent == 70) {
                        Text("Remaining 30% Balance (Rs. $remainingPkr):", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val opts = if (fulfilment == FulfilmentType.DELIVERY) {
                                listOf("Cash to Rider", "Online Transfer")
                            } else {
                                listOf("Cash at Outlet", "Online Transfer")
                            }
                            opts.forEach { opt ->
                                FilterChip(
                                    selected = remainingMethod == opt,
                                    onClick = { remainingMethod = opt },
                                    label = { Text(opt) }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = paymentReference,
                        onValueChange = { paymentReference = it.take(80) },
                        label = { Text("Transaction / TID Reference (Optional if attaching screenshot)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = {
                            photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (paymentProofUri == null) "Attach Payment Receipt" else "Change Receipt")
                        }
                        if (paymentProofUri != null) {
                            AsyncImage(
                                model = paymentProofUri,
                                contentDescription = "Payment proof preview",
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Icon(Icons.Filled.CheckCircle, contentDescription = "Attached", tint = MaterialTheme.colorScheme.tertiary)
                        }
                    }

                    Text(
                        text = "Note: Uploading a screenshot or reference submits your proof for owner review; it does not auto-confirm payment or order until the owner verifies.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = orderInstructions,
                        onValueChange = { orderInstructions = it.take(400) },
                        label = { Text("Delivery / Kitchen Instructions for Owner") },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 3
                    )
                }
            }

            // Final Totals Card
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Subtotal (taxes included)")
                        Text("Rs. $subtotalPkr")
                    }
                    if (discountPkr > 0) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Discount (${appliedCoupon?.code})")
                            Text("-Rs. $discountPkr")
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Delivery Fee (${deliveryQuote?.bandLabel ?: "Self-Pickup"})")
                        Text("Rs. $deliveryFeePkr")
                    }
                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Total Order Amount", style = MaterialTheme.typography.titleMedium)
                        Text("Rs. $totalPkr", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Advance Due Now ($advancePercent%)")
                        Text("Rs. $advanceAmountPkr", fontWeight = FontWeight.Bold)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Remaining Balance ($remainingMethod)")
                        Text("Rs. $remainingPkr")
                    }
                }
            }

            val canSubmit = config.orderingOpen &&
                liveLines.isNotEmpty() &&
                !hasUnavailable &&
                (profile?.phoneNumber?.trim()?.length ?: 0) >= 7 &&
                (fulfilment == FulfilmentType.SELF_PICKUP || (selectedAddress != null && deliveryQuote?.withinCoverage == true))

            Button(
                onClick = {
                    onSubmitOrder(
                        fulfilment,
                        selectedAddress,
                        advancePercent,
                        paymentMethod,
                        paymentReference,
                        paymentProofUri?.toString().orEmpty(),
                        if (advancePercent == 100) "Paid 100% Advance" else remainingMethod,
                        orderInstructions,
                        appliedCoupon,
                        idempotencyKey
                    )
                },
                enabled = canSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("submit_order_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(strings.submitOrder)
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showAddAddressDialog) {
        AddHyderabadAddressDialog(
            config = config,
            onDismiss = { showAddAddressDialog = false },
            onSave = { addr ->
                onAddAddress(addr)
                showAddAddressDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddHyderabadAddressDialog(
    config: PublicBusinessConfig,
    onDismiss: () -> Unit,
    onSave: (CustomerAddress) -> Unit
) {
    val context = LocalContext.current
    var label by remember { mutableStateOf(AddressLabel.HOME.name) }
    var recipientName by remember { mutableStateOf("") }
    var area by remember { mutableStateOf(config.coverageAreas.firstOrNull() ?: "Latifabad Unit No. 8") }
    var house by remember { mutableStateOf("") }
    var street by remember { mutableStateOf("") }
    var landmark by remember { mutableStateOf("") }
    var instructions by remember { mutableStateOf("") }
    var lat by remember { mutableDoubleStateOf(config.baseLat) }
    var lng by remember { mutableDoubleStateOf(config.baseLng) }
    var distanceKm by remember { mutableDoubleStateOf(DeliveryCalculator.estimateDistanceForHyderabadArea(area)) }
    var gpsStatus by remember { mutableStateOf("") }

    @SuppressLint("MissingPermission")
    fun fetchCoarseLocation() {
        val client = LocationServices.getFusedLocationProviderClient(context)
        client.lastLocation.addOnSuccessListener { loc ->
            if (loc != null) {
                lat = loc.latitude
                lng = loc.longitude
                distanceKm = DeliveryCalculator.haversineKm(config.baseLat, config.baseLng, lat, lng)
                gpsStatus = "GPS pinned: $distanceKm km from Latifabad Unit 8"
            } else {
                gpsStatus = "No cached GPS fix; area estimate used ($distanceKm km)"
            }
        }
    }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) fetchCoarseLocation()
        else gpsStatus = "Location permission denied; using area distance estimate."
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Delivery Address") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AddressLabel.entries.forEach { lbl ->
                        FilterChip(
                            selected = label == lbl.name,
                            onClick = { label = lbl.name },
                            label = { Text(lbl.name) }
                        )
                    }
                }
                OutlinedButton(onClick = {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) fetchCoarseLocation()
                    else locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                }) {
                    Icon(Icons.Filled.MyLocation, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Use Current GPS Pin")
                }
                if (gpsStatus.isNotBlank()) {
                    Text(gpsStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    config.coverageAreas.take(6).forEach { preset ->
                        FilterChip(
                            selected = area == preset,
                            onClick = {
                                area = preset
                                distanceKm = DeliveryCalculator.estimateDistanceForHyderabadArea(preset)
                            },
                            label = { Text(preset) }
                        )
                    }
                }

                OutlinedTextField(
                    value = area,
                    onValueChange = {
                        area = it
                        distanceKm = DeliveryCalculator.estimateDistanceForHyderabadArea(it)
                    },
                    label = { Text("Hyderabad Area / Sector *") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = house,
                    onValueChange = { house = it },
                    label = { Text("House / Flat / Building No. *") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = street,
                    onValueChange = { street = it },
                    label = { Text("Street / Block") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = landmark,
                    onValueChange = { landmark = it },
                    label = { Text("Nearby Landmark") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = recipientName,
                    onValueChange = { recipientName = it },
                    label = { Text("Recipient Name (if ordering for someone else)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = instructions,
                    onValueChange = { instructions = it },
                    label = { Text("Delivery Instructions") },
                    singleLine = true
                )
                val fee = DeliveryCalculator.calculateFeePkr(
                    distanceKm,
                    config.baseFeeUnder1Km.toInt(),
                    config.extraKmStepFee.toInt()
                )
                Text(
                    text = "Estimated Distance: $distanceKm km • Delivery Fee: Rs. $fee",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        CustomerAddress(
                            label = label,
                            recipientName = recipientName,
                            area = area.trim(),
                            houseNumber = house.trim(),
                            street = street.trim(),
                            landmark = landmark.trim(),
                            instructions = instructions.trim(),
                            latitude = lat,
                            longitude = lng,
                            distanceKm = distanceKm
                        )
                    )
                },
                enabled = area.isNotBlank() && house.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
