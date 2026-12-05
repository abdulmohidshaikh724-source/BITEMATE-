package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Upload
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.core.AppLanguage
import com.example.core.DeliveryCalculator
import com.example.core.WhatsAppDispatcher
import com.example.data.model.Coupon
import com.example.data.model.CustomerAddress
import com.example.data.model.CustomerNotification
import com.example.data.model.MenuItem
import com.example.data.model.PublicBusinessConfig
import com.example.data.model.UserProfile
import com.example.data.repository.AuthManager
import com.example.localization.AppStrings
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MenuItemCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.StatusError
import com.example.ui.theme.ThemePreference

enum class BusinessInfoTopic {
    ABOUT, BUSINESS_DETAILS, OPENING_HOURS, CONTACT_US, HELP_FAQ, DELIVERY_AREAS, TERMS, PRIVACY, BECOME_RIDER
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BusinessInfoScreen(
    topic: BusinessInfoTopic,
    config: PublicBusinessConfig,
    strings: AppStrings,
    onSubmitRiderInterest: (name: String, phone: String, area: String, vehicle: String, note: String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (topic) {
                BusinessInfoTopic.ABOUT -> {
                    Text(strings.aboutBitemate, style = MaterialTheme.typography.headlineSmall)
                    InfoCard("Our Brand", "${config.brandName} — ${config.tagline}")
                    InfoCard("Our Story", config.aboutStory)
                    InfoCard("Our Mission", config.mission)
                    InfoCard("How Ordering Works", config.howOrderingWorks)
                }
                BusinessInfoTopic.BUSINESS_DETAILS -> {
                    Text(strings.businessDetails, style = MaterialTheme.typography.headlineSmall)
                    InfoCard("Brand & Representative", "${config.brandName}\nRepresentative: ${config.representativeName}")
                    InfoCard("Outlet Location", config.outletAddress)
                    if (config.mapUrl.isNotBlank()) {
                        OutlinedButton(onClick = {
                            if (!WhatsAppDispatcher.launchSafe(context, WhatsAppDispatcher.openExternalUrlIntent(config.mapUrl))) {
                                onShowMessage("Could not open map link")
                            }
                        }) {
                            Icon(Icons.Filled.LocationOn, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Open Outlet Map Location")
                        }
                    }
                    InfoCard("Delivery & Self-Pickup", "${config.serviceAreaSummary}\n\n${config.pickupInfo}")
                    if (config.websiteUrl.isNotBlank() || config.socialLinks.isNotBlank()) {
                        InfoCard("Official Web & Social", listOf(config.websiteUrl, config.socialLinks).filter { it.isNotBlank() }.joinToString("\n"))
                    }
                }
                BusinessInfoTopic.OPENING_HOURS -> {
                    Text(strings.openingHours, style = MaterialTheme.typography.headlineSmall)
                    StatusPill(
                        text = if (config.orderingOpen) strings.openNow else strings.closedNow,
                        isPositive = config.orderingOpen
                    )
                    InfoCard("Weekly Schedule", config.weeklyHoursJson)
                    InfoCard("Holidays & Notices", config.holidaysNotice.ifBlank { "No holiday closures scheduled." })
                    if (!config.orderingOpen && (config.closureNotice.isNotBlank() || config.nextOpeningText.isNotBlank())) {
                        InfoCard("Closure Details", "${config.closureNotice}\nNext Opening: ${config.nextOpeningText}")
                    }
                }
                BusinessInfoTopic.CONTACT_US -> {
                    Text(strings.contactUs, style = MaterialTheme.typography.headlineSmall)
                    InfoCard("Official Outlet", config.outletAddress)
                    if (config.publicEmail.isNotBlank()) {
                        InfoCard("Official Email", config.publicEmail)
                    }
                    if (config.publicWhatsapp.isBlank() && config.publicPhone.isBlank()) {
                        InfoCard(
                            "Support Contact Setup Pending",
                            "The owner has not yet published a public support phone or WhatsApp number in Business Settings."
                        )
                    } else {
                        if (config.publicWhatsapp.isNotBlank()) {
                            Button(
                                onClick = {
                                    val intent = WhatsAppDispatcher.openWhatsAppUrlIntent(
                                        config.publicWhatsapp,
                                        "Assalam-o-Alaikum BITEMATE Support, I have a question about my order."
                                    )
                                    if (!WhatsAppDispatcher.launchSafe(context, intent)) {
                                        onShowMessage("WhatsApp could not be opened.")
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.Chat, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Chat on Official BITEMATE WhatsApp (${config.publicWhatsapp})")
                            }
                        }
                        if (config.publicPhone.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    if (!WhatsAppDispatcher.launchSafe(context, WhatsAppDispatcher.openDialerIntent(config.publicPhone))) {
                                        onShowMessage("Phone dialer unavailable.")
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.Call, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Call Official Business Phone (${config.publicPhone})")
                            }
                        }
                    }
                }
                BusinessInfoTopic.DELIVERY_AREAS -> {
                    Text(strings.deliveryAreas, style = MaterialTheme.typography.headlineSmall)
                    InfoCard("Base Kitchen", "${config.outletAddress}\nMax Radius: ${config.maxDeliveryKm} km")
                    InfoCard("Rider Pay Transparency", strings.deliveryFeeRiderNote)
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Hyderabad Delivery Fee Bands", style = MaterialTheme.typography.titleMedium)
                            val base = config.baseFeeUnder1Km.toInt()
                            val step = config.extraKmStepFee.toInt()
                            listOf(
                                1.0 to "Up to 1 km",
                                2.0 to "> 1 km up to 2 km",
                                3.0 to "> 2 km up to 3 km",
                                4.0 to "> 3 km up to 4 km",
                                5.0 to "> 4 km up to 5 km",
                                6.0 to "> 5 km up to 6 km",
                                7.0 to "> 6 km up to 7 km"
                            ).forEach { (km, label) ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(label)
                                    Text("Rs. ${DeliveryCalculator.calculateFeePkr(km, base, step)}", fontWeight = FontWeight.Bold)
                                }
                            }
                            Text("Each additional km or part thereof: +Rs. $step", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    InfoCard("Covered Hyderabad Areas", config.coverageAreas.joinToString(" • "))
                }
                BusinessInfoTopic.HELP_FAQ -> {
                    Text(strings.helpFaq, style = MaterialTheme.typography.headlineSmall)
                    InfoCard("Frequently Asked Questions", config.faqText)
                }
                BusinessInfoTopic.TERMS -> {
                    Text(strings.termsAndConditions, style = MaterialTheme.typography.headlineSmall)
                    InfoCard("Terms of Service", config.termsText)
                }
                BusinessInfoTopic.PRIVACY -> {
                    Text(strings.privacyPolicy, style = MaterialTheme.typography.headlineSmall)
                    InfoCard("Privacy & Security", config.privacyText)
                }
                BusinessInfoTopic.BECOME_RIDER -> {
                    Text(strings.becomeARider, style = MaterialTheme.typography.headlineSmall)
                    InfoCard(
                        "Future Rider Operations (Informational Entry)",
                        "BITEMATE riders keep 100% of the customer-paid cash delivery fee with zero commission. Note: This is an informational interest form only; the separate BITEMATE Rider app will launch in Phase 2."
                    )
                    var name by remember { mutableStateOf("") }
                    var phone by remember { mutableStateOf("") }
                    var area by remember { mutableStateOf("Latifabad") }
                    var vehicle by remember { mutableStateOf("Motorcycle") }
                    var note by remember { mutableStateOf("") }

                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name *") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number *") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = area, onValueChange = { area = it }, label = { Text("Preferred Hyderabad Area *") }, modifier = Modifier.fillMaxWidth())
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Motorcycle", "Bicycle", "Scooter").forEach { v ->
                            FilterChip(selected = vehicle == v, onClick = { vehicle = v }, label = { Text(v) })
                        }
                    }
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Experience / Availability Note") }, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = { onSubmitRiderInterest(name, phone, area, vehicle, note) },
                        enabled = name.trim().length >= 2 && phone.trim().length >= 5,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Submit Rider Interest")
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun InfoCard(title: String, body: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun FavouritesScreen(
    menuItems: List<MenuItem>,
    favouriteIds: Set<String>,
    language: AppLanguage,
    strings: AppStrings,
    onToggleFavourite: (MenuItem, Boolean) -> Unit,
    onAddToCart: (MenuItem) -> Unit,
    onBrowseMenu: () -> Unit
) {
    val favDishes = remember(menuItems, favouriteIds) { menuItems.filter { it.id in favouriteIds } }
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Text("${strings.favourites} (${favDishes.size})", style = MaterialTheme.typography.headlineSmall) }
            if (favDishes.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Favorite,
                        title = "No favourite dishes yet",
                        subtitle = "Tap the heart icon on any dish to save unlimited favourites.",
                        actionLabel = "Browse Menu",
                        onAction = onBrowseMenu
                    )
                }
            } else {
                items(favDishes, key = { it.id }) { dish ->
                    MenuItemCard(
                        item = dish,
                        language = language,
                        strings = strings,
                        isFavourite = true,
                        onToggleFavourite = { onToggleFavourite(dish, true) },
                        onCardClick = {},
                        onQuickAdd = { onAddToCart(dish) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileAndAddressesScreen(
    profile: UserProfile?,
    addresses: List<CustomerAddress>,
    config: PublicBusinessConfig,
    maxAddresses: Int,
    deviceId: String,
    strings: AppStrings,
    onSaveProfile: (String, String, Boolean, String, String, Boolean, Boolean, Boolean) -> Unit,
    onSaveAddress: (CustomerAddress) -> Unit,
    onDeleteAddress: (String) -> Unit,
    onExportJson: () -> String,
    onImportJson: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var fullName by remember(profile?.fullName) { mutableStateOf(profile?.fullName.orEmpty()) }
    var phone by remember(profile?.phoneNumber) { mutableStateOf(profile?.phoneNumber.orEmpty()) }
    var avatarKey by remember(profile?.avatarKey) { mutableStateOf(profile?.avatarKey ?: "avatar_chef") }
    var photoUri by remember(profile?.photoUri) { mutableStateOf(profile?.photoUri.orEmpty()) }
    var showAddAddress by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) photoUri = uri.toString()
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(strings.profileAndAddresses, style = MaterialTheme.typography.headlineSmall)

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            if (photoUri.isNotBlank()) {
                                AsyncImage(
                                    model = photoUri,
                                    contentDescription = "Profile photo",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(34.dp))
                                }
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            Text(profile?.email.orEmpty(), style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Tier: ${profile?.membershipTier ?: "BRONZE"} • Plan: ${profile?.subscriptionTier ?: "BASIC"}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = if (config.deviceBindingEnforced) "Device Bound: ${deviceId.take(16)}..." else "Device ID: ${deviceId.take(14)}...",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Upload Photo")
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("avatar_chef" to "Chef", "avatar_foodie" to "Foodie", "avatar_crescent" to "Classic").forEach { (k, lbl) ->
                                FilterChip(selected = avatarKey == k && photoUri.isBlank(), onClick = {
                                    avatarKey = k
                                    photoUri = ""
                                }, label = { Text(lbl) })
                            }
                        }
                    }

                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it.take(100) },
                        label = { Text("Full Name") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it.take(32) },
                        label = { Text("Phone Number (e.g., 03001234567)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = if (profile?.phoneVerified == true) "Phone status: Verified" else "Phone status: Recorded (SMS OTP gateway not provisioned in Phase 1; verified on Google account)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            onSaveProfile(
                                fullName,
                                phone,
                                profile?.phoneVerified ?: false,
                                avatarKey,
                                photoUri,
                                profile?.notifyOrders ?: true,
                                profile?.notifyOffers ?: true,
                                profile?.notifyRewards ?: true
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Save Profile") }
                }
            }

            // Saved Addresses
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Saved Addresses (${addresses.size}/$maxAddresses)", style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(
                            onClick = { showAddAddress = true },
                            enabled = addresses.size < maxAddresses
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Add")
                        }
                    }
                    if (addresses.isEmpty()) {
                        Text("No saved delivery addresses yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        addresses.forEach { addr ->
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("${addr.label} • ${addr.area}", style = MaterialTheme.typography.titleSmall)
                                    Text("${addr.formattedAddress()} (${addr.distanceKm} km)", style = MaterialTheme.typography.bodySmall)
                                }
                                IconButton(onClick = { onDeleteAddress(addr.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete address", tint = StatusError)
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }

            // Data Export / Import
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Account Data Portability (JSON)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Exports profile, saved addresses, favourites, and order history only. Passwords, tokens, and secrets are never exported.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            val json = onExportJson()
                            clipboard.setText(AnnotatedString(json))
                            onShowMessage("Validated JSON copied to clipboard!")
                        }) {
                            Icon(Icons.Filled.Download, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Export JSON")
                        }
                        OutlinedButton(onClick = { showImportDialog = true }) {
                            Icon(Icons.Filled.Upload, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Import JSON")
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showAddAddress) {
        AddHyderabadAddressDialog(
            config = config,
            onDismiss = { showAddAddress = false },
            onSave = {
                onSaveAddress(it)
                showAddAddress = false
            }
        )
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Import Validated Customer JSON") },
            text = {
                OutlinedTextField(
                    value = importText,
                    onValueChange = { importText = it },
                    label = { Text("Paste BITEMATE Export JSON") },
                    maxLines = 6
                )
            },
            confirmButton = {
                Button(onClick = {
                    onImportJson(importText)
                    showImportDialog = false
                }) { Text("Import") }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun RewardsAndSubscriptionsScreen(
    profile: UserProfile?,
    config: PublicBusinessConfig,
    coupons: List<Coupon>,
    onShowMessage: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Loyalty, Coupons & Plans", style = MaterialTheme.typography.headlineSmall)

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Membership: ${profile?.membershipTier ?: "BRONZE"}", style = MaterialTheme.typography.titleLarge)
                    Text("Loyalty Points Balance: ${profile?.loyaltyPoints ?: 0} pts", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Earn ${config.pointsPer100Pkr} pts per Rs. 100 on completed orders (value: Rs. ${config.pointValuePkr}/pt). Tiers (Bronze, Silver, Gold, Platinum) are owner-configured.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Active Coupons & Offers", style = MaterialTheme.typography.titleMedium)
                    coupons.filter { it.active }.forEach { coupon ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    clipboard.setText(AnnotatedString(coupon.code))
                                    onShowMessage("Copied coupon ${coupon.code}")
                                }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(coupon.code, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Text(coupon.title, style = MaterialTheme.typography.bodySmall)
                            }
                            Text("Min Rs.${coupon.minOrderPkr}", style = MaterialTheme.typography.labelMedium)
                        }
                        HorizontalDivider()
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Subscription Plans (Basic • Premium • VIP)", style = MaterialTheme.typography.titleMedium)
                    Text("Current Plan: ${profile?.subscriptionTier ?: "BASIC"}", fontWeight = FontWeight.Bold)
                    Text(config.plansSummary, style = MaterialTheme.typography.bodyMedium)
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Refer & Earn", style = MaterialTheme.typography.titleMedium)
                    Text("Your Referral Code: ${profile?.referralCode ?: "Sign in"}", fontWeight = FontWeight.Bold)
                    Text("Self-referral is blocked. Rewards are verified and credited on eligible completed orders.", style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = {
                        val code = profile?.referralCode.orEmpty()
                        if (code.isNotBlank()) {
                            clipboard.setText(AnnotatedString(code))
                            onShowMessage("Copied referral code $code")
                        }
                    }) { Text("Copy Referral Code") }
                }
            }
        }
    }
}

@Composable
fun NotificationsScreen(
    notifications: List<CustomerNotification>,
    profile: UserProfile?,
    onMarkRead: (String) -> Unit,
    onUpdatePrefs: (Boolean, Boolean, Boolean) -> Unit
) {
    var notifyOrders by remember(profile?.notifyOrders) { mutableStateOf(profile?.notifyOrders ?: true) }
    var notifyOffers by remember(profile?.notifyOffers) { mutableStateOf(profile?.notifyOffers ?: true) }
    var notifyRewards by remember(profile?.notifyRewards) { mutableStateOf(profile?.notifyRewards ?: true) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { Text("In-App Notifications", style = MaterialTheme.typography.headlineSmall) }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Notification Preferences", style = MaterialTheme.typography.titleMedium)
                        PrefSwitch("Order Status Alerts", notifyOrders) {
                            notifyOrders = it
                            onUpdatePrefs(notifyOrders, notifyOffers, notifyRewards)
                        }
                        PrefSwitch("Offers & Coupons", notifyOffers) {
                            notifyOffers = it
                            onUpdatePrefs(notifyOrders, notifyOffers, notifyRewards)
                        }
                        PrefSwitch("Loyalty & Referrals", notifyRewards) {
                            notifyRewards = it
                            onUpdatePrefs(notifyOrders, notifyOffers, notifyRewards)
                        }
                        Text(
                            "Critical order and payment records always remain in My Orders history.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (notifications.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Notifications,
                        title = "No notifications yet",
                        subtitle = "Order confirmations, status changes, and offers will appear here."
                    )
                }
            } else {
                items(notifications, key = { it.id }) { notif ->
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (notif.readFlag) MaterialTheme.colorScheme.surfaceContainerLowest else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { if (!notif.readFlag) onMarkRead(notif.id) }
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(notif.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(notif.body, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrefSwitch(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    themePreference: ThemePreference,
    language: AppLanguage,
    strings: AppStrings,
    onChangeTheme: (ThemePreference) -> Unit,
    onChangeLanguage: (AppLanguage) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(strings.settings, style = MaterialTheme.typography.headlineSmall)

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("App Theme", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            ThemePreference.AUTO to strings.themeAuto,
                            ThemePreference.LIGHT to strings.themeLight,
                            ThemePreference.DARK to strings.themeDark
                        ).forEach { (pref, lbl) ->
                            FilterChip(
                                selected = themePreference == pref,
                                onClick = { onChangeTheme(pref) },
                                label = { Text(lbl) },
                                modifier = Modifier.testTag("theme_${pref.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Language & Layout Direction", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = language == AppLanguage.EN,
                            onClick = { onChangeLanguage(AppLanguage.EN) },
                            label = { Text(strings.languageEnglish) },
                            modifier = Modifier.testTag("lang_en")
                        )
                        FilterChip(
                            selected = language == AppLanguage.UR,
                            onClick = { onChangeLanguage(AppLanguage.UR) },
                            label = { Text("${strings.languageUrdu} (RTL)") },
                            modifier = Modifier.testTag("lang_ur")
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    AuthManager.signOut(credentialManager, scope)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(strings.signOut)
            }
        }
    }
}
