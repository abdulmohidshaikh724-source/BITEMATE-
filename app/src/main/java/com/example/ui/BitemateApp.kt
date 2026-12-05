package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Help
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.core.AppLanguage
import com.example.core.AppPreferences
import com.example.data.model.MenuCatalogDefaults
import com.example.data.model.SavedCart
import com.example.data.repository.AiFoodAssistantRepository
import com.example.data.repository.AuthManager
import com.example.data.repository.BitemateRepository
import com.example.localization.stringsFor
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.BusinessInfoScreen
import com.example.ui.screens.BusinessInfoTopic
import com.example.ui.screens.CheckoutScreen
import com.example.ui.screens.FavouritesScreen
import com.example.ui.screens.GuestBrowseScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MenuCatalogScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.OwnerManagementScreen
import com.example.ui.screens.ProfileAndAddressesScreen
import com.example.ui.screens.RewardsAndSubscriptionsScreen
import com.example.ui.screens.SavedCartsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.BitemateTheme
import com.example.ui.theme.ThemePreference
import com.example.ui.viewmodel.BitemateViewModel
import com.example.ui.viewmodel.UiState
import androidx.compose.runtime.withFrameNanos
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class PrimaryTab { HOME, MENU, CARTS, ORDERS, AI_CHEF }

sealed interface AppRoute {
    data class Tab(val tab: PrimaryTab) : AppRoute
    data class Checkout(val cartId: String) : AppRoute
    data class Info(val topic: BusinessInfoTopic) : AppRoute
    data object Favourites : AppRoute
    data object Profile : AppRoute
    data object Rewards : AppRoute
    data object Notifications : AppRoute
    data object Settings : AppRoute
    data object OwnerAdmin : AppRoute
}

@Composable
fun BitemateAppRoot() {
    val context = LocalContext.current
    val preferences = remember(context) { AppPreferences(context.applicationContext) }
    val themePreference by preferences.themePreference.collectAsStateWithLifecycle(initialValue = ThemePreference.AUTO)
    val language by preferences.language.collectAsStateWithLifecycle(initialValue = AppLanguage.EN)
    val strings = remember(language) { stringsFor(language) }
    val scope = rememberCoroutineScope()

    val authFlow = remember { AuthManager.authStateFlow() }
    val initialAuthUser = remember { Firebase.auth.currentUser }
    val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = initialAuthUser)
    var deviceId by remember { mutableStateOf("BM-DEV-INIT") }

    LaunchedEffect(Unit) {
        // Offload DataStore disk read and wait until first frame draws before CredentialManager IPC
        // so MainActivity completes its initial SurfaceSyncGroup transaction well within 1000ms.
        deviceId = withContext(Dispatchers.IO) { preferences.getOrCreateDeviceId() }
        withFrameNanos { }
        delay(350)
        val credMgr = CredentialManager.create(context)
        AuthManager.attemptAutoSignIn(
            context = context,
            credentialManager = credMgr,
            scope = scope,
            onAuthSuccess = {},
            onUnauthenticated = {}
        )
    }

    val layoutDir = if (language == AppLanguage.UR) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
        BitemateTheme(themePreference = themePreference, isUrdu = language == AppLanguage.UR) {
            val user = currentUser
            if (user == null) {
                GuestBrowseScreen(
                    language = language,
                    strings = strings,
                    onToggleLanguage = {
                        scope.launch {
                            preferences.setLanguage(if (language == AppLanguage.EN) AppLanguage.UR else AppLanguage.EN)
                        }
                    },
                    onAuthSuccess = {}
                )
            } else {
                val uid = user.uid
                key(uid) {
                    AuthenticatedBitemateShell(
                        firebaseUser = user,
                        currentUserId = uid,
                        isOwner = AuthManager.isVerifiedOwner(user),
                        deviceId = deviceId,
                        preferences = preferences,
                        themePreference = themePreference,
                        language = language
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedBitemateShell(
    firebaseUser: FirebaseUser,
    currentUserId: String,
    isOwner: Boolean,
    deviceId: String,
    preferences: AppPreferences,
    themePreference: ThemePreference,
    language: AppLanguage
) {
    val strings = remember(language) { stringsFor(language) }
    val scope = rememberCoroutineScope()

    val viewModel: BitemateViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                BitemateViewModel(
                    repository = BitemateRepository(db),
                    aiRepository = AiFoodAssistantRepository(),
                    preferences = preferences,
                    currentUserId = currentUserId,
                    isOwner = isOwner,
                    deviceId = deviceId,
                    firebaseUser = firebaseUser
                )
            }
        }
    )

    val publicConfigState by viewModel.publicConfigState.collectAsStateWithLifecycle()
    val categoriesState by viewModel.categoriesState.collectAsStateWithLifecycle()
    val menuItemsState by viewModel.menuItemsState.collectAsStateWithLifecycle()
    val couponsState by viewModel.couponsState.collectAsStateWithLifecycle()
    val reviewsState by viewModel.reviewsState.collectAsStateWithLifecycle()
    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val addressesState by viewModel.addressesState.collectAsStateWithLifecycle()
    val cartsState by viewModel.savedCartsState.collectAsStateWithLifecycle()
    val favouritesState by viewModel.favouritesState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val ordersState by viewModel.ordersState.collectAsStateWithLifecycle()
    val ownerOrdersState by viewModel.ownerOrdersState.collectAsStateWithLifecycle()
    val ownerPrivateState by viewModel.ownerPrivateSettingsState.collectAsStateWithLifecycle()
    val recentlyViewed by viewModel.recentlyViewedIds.collectAsStateWithLifecycle()
    val selectedCartId by viewModel.selectedCartId.collectAsStateWithLifecycle()
    val snackbarMsg by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val lastSubmittedOrder by viewModel.lastSubmittedOrder.collectAsStateWithLifecycle()

    val aiMessages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val aiChatState by viewModel.aiChatState.collectAsStateWithLifecycle()
    val aiDraftCart by viewModel.aiDraftCart.collectAsStateWithLifecycle()

    val config = (publicConfigState as? UiState.Success)?.data ?: MenuCatalogDefaults.defaultPublicConfig
    val categories = (categoriesState as? UiState.Success)?.data ?: MenuCatalogDefaults.categories
    val menuItems = (menuItemsState as? UiState.Success)?.data ?: MenuCatalogDefaults.menuItems
    val coupons = (couponsState as? UiState.Success)?.data ?: MenuCatalogDefaults.defaultCoupons
    val reviews = (reviewsState as? UiState.Success)?.data.orEmpty()
    val profile = (profileState as? UiState.Success)?.data
    val addresses = (addressesState as? UiState.Success)?.data.orEmpty()
    val savedCarts = (cartsState as? UiState.Success)?.data.orEmpty()
    val favourites = (favouritesState as? UiState.Success)?.data.orEmpty()
    val favouriteIds = remember(favourites) { favourites.map { it.itemId }.toSet() }
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
    val orders = (ordersState as? UiState.Success)?.data.orEmpty()
    val ownerOrders = (ownerOrdersState as? UiState.Success)?.data.orEmpty()
    val ownerPrivate = (ownerPrivateState as? UiState.Success)?.data

    var currentRoute by remember { mutableStateOf<AppRoute>(AppRoute.Tab(PrimaryTab.HOME)) }
    var menuCategoryFilter by remember { mutableStateOf("ALL") }
    var checkoutCartSnapshot by remember { mutableStateOf<SavedCart?>(null) }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMsg) {
        if (!snackbarMsg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(snackbarMsg!!)
            viewModel.clearSnackbar()
        }
    }

    LaunchedEffect(lastSubmittedOrder) {
        if (lastSubmittedOrder != null) {
            currentRoute = AppRoute.Tab(PrimaryTab.ORDERS)
            viewModel.clearLastSubmittedOrder()
        }
    }

    if (currentRoute !is AppRoute.Tab || (currentRoute as AppRoute.Tab).tab != PrimaryTab.HOME) {
        BackHandler {
            currentRoute = when (currentRoute) {
                is AppRoute.Checkout -> AppRoute.Tab(PrimaryTab.CARTS)
                else -> AppRoute.Tab(PrimaryTab.HOME)
            }
        }
    }

    fun navigateDrawer(route: AppRoute) {
        currentRoute = route
        scope.launch { drawerState.close() }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    Text(strings.brandName, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                    Text(strings.tagline, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(6.dp))

                    NavigationDrawerItem(label = { Text(strings.aboutBitemate) }, selected = false, icon = { Icon(Icons.Filled.Info, null) }, onClick = { navigateDrawer(AppRoute.Info(BusinessInfoTopic.ABOUT)) })
                    NavigationDrawerItem(label = { Text(strings.businessDetails) }, selected = false, icon = { Icon(Icons.Filled.Storefront, null) }, onClick = { navigateDrawer(AppRoute.Info(BusinessInfoTopic.BUSINESS_DETAILS)) })
                    NavigationDrawerItem(label = { Text(strings.openingHours) }, selected = false, icon = { Icon(Icons.Filled.Schedule, null) }, onClick = { navigateDrawer(AppRoute.Info(BusinessInfoTopic.OPENING_HOURS)) })
                    NavigationDrawerItem(label = { Text(strings.contactUs) }, selected = false, icon = { Icon(Icons.Filled.Phone, null) }, onClick = { navigateDrawer(AppRoute.Info(BusinessInfoTopic.CONTACT_US)) })
                    NavigationDrawerItem(label = { Text(strings.helpFaq) }, selected = false, icon = { Icon(Icons.Filled.Help, null) }, onClick = { navigateDrawer(AppRoute.Info(BusinessInfoTopic.HELP_FAQ)) })
                    NavigationDrawerItem(label = { Text(strings.aiFoodAssistant) }, selected = false, icon = { Icon(Icons.Filled.AutoAwesome, null) }, onClick = { navigateDrawer(AppRoute.Tab(PrimaryTab.AI_CHEF)) })
                    NavigationDrawerItem(label = { Text(strings.myOrders) }, selected = false, icon = { Icon(Icons.Filled.ReceiptLong, null) }, onClick = { navigateDrawer(AppRoute.Tab(PrimaryTab.ORDERS)) })
                    NavigationDrawerItem(label = { Text(strings.favourites) }, selected = false, icon = { Icon(Icons.Filled.Favorite, null) }, onClick = { navigateDrawer(AppRoute.Favourites) })
                    NavigationDrawerItem(label = { Text(strings.deliveryAreas) }, selected = false, icon = { Icon(Icons.Filled.LocalShipping, null) }, onClick = { navigateDrawer(AppRoute.Info(BusinessInfoTopic.DELIVERY_AREAS)) })
                    NavigationDrawerItem(label = { Text(strings.profileAndAddresses) }, selected = false, icon = { Icon(Icons.Filled.Person, null) }, onClick = { navigateDrawer(AppRoute.Profile) })
                    NavigationDrawerItem(label = { Text(strings.loyaltyAndCoupons) }, selected = false, icon = { Icon(Icons.Filled.CardGiftcard, null) }, onClick = { navigateDrawer(AppRoute.Rewards) })
                    NavigationDrawerItem(label = { Text(strings.notifications) }, selected = false, icon = { Icon(Icons.Filled.Notifications, null) }, onClick = { navigateDrawer(AppRoute.Notifications) })
                    NavigationDrawerItem(label = { Text(strings.termsAndConditions) }, selected = false, icon = { Icon(Icons.Filled.Description, null) }, onClick = { navigateDrawer(AppRoute.Info(BusinessInfoTopic.TERMS)) })
                    NavigationDrawerItem(label = { Text(strings.privacyPolicy) }, selected = false, icon = { Icon(Icons.Filled.Policy, null) }, onClick = { navigateDrawer(AppRoute.Info(BusinessInfoTopic.PRIVACY)) })
                    NavigationDrawerItem(label = { Text(strings.settings) }, selected = false, icon = { Icon(Icons.Filled.Settings, null) }, onClick = { navigateDrawer(AppRoute.Settings) })

                    if (config.riderApplicationEnabled) {
                        NavigationDrawerItem(
                            label = { Text(strings.becomeARider) },
                            selected = false,
                            icon = { Icon(Icons.Filled.TwoWheeler, null) },
                            onClick = { navigateDrawer(AppRoute.Info(BusinessInfoTopic.BECOME_RIDER)) }
                        )
                    }

                    // Strictly private owner-only management entry (invisible to customers)
                    if (isOwner) {
                        HorizontalDivider()
                        NavigationDrawerItem(
                            label = { Text(strings.privateOwnerManagement) },
                            selected = currentRoute == AppRoute.OwnerAdmin,
                            icon = { Icon(Icons.Filled.AdminPanelSettings, null) },
                            onClick = { navigateDrawer(AppRoute.OwnerAdmin) },
                            modifier = Modifier.testTag("owner_management_nav")
                        )
                    }
                }
            }
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 700.dp
            val navItems = listOf(
                PrimaryTab.HOME to (strings.navHome to Icons.Filled.Home),
                PrimaryTab.MENU to (strings.navMenu to Icons.Filled.RestaurantMenu),
                PrimaryTab.CARTS to (strings.navCarts to Icons.Filled.ShoppingCart),
                PrimaryTab.ORDERS to (strings.navOrders to Icons.Filled.ReceiptLong),
                PrimaryTab.AI_CHEF to (strings.navAssistant to Icons.Filled.AutoAwesome)
            )

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text(strings.brandName, style = MaterialTheme.typography.headlineSmall)
                                Text(
                                    text = if (config.orderingOpen) strings.openNow else strings.closedNow,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (config.orderingOpen) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                                )
                            }
                        },
                        actions = {
                            IconButton(onClick = { currentRoute = AppRoute.Notifications }) {
                                Icon(Icons.Filled.Notifications, contentDescription = strings.notifications)
                            }
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.testTag("hamburger_menu_button")
                            ) {
                                Icon(Icons.Filled.Menu, contentDescription = "Open Menu")
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!useRail && currentRoute !is AppRoute.Checkout) {
                        NavigationBar {
                            navItems.forEach { (tab, pair) ->
                                val active = (currentRoute as? AppRoute.Tab)?.tab == tab
                                NavigationBarItem(
                                    selected = active,
                                    onClick = { currentRoute = AppRoute.Tab(tab) },
                                    icon = { Icon(pair.second, contentDescription = pair.first) },
                                    label = { Text(pair.first) },
                                    modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail && currentRoute !is AppRoute.Checkout) {
                        NavigationRail {
                            navItems.forEach { (tab, pair) ->
                                val active = (currentRoute as? AppRoute.Tab)?.tab == tab
                                NavigationRailItem(
                                    selected = active,
                                    onClick = { currentRoute = AppRoute.Tab(tab) },
                                    icon = { Icon(pair.second, contentDescription = pair.first) },
                                    label = { Text(pair.first) }
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        when (val route = currentRoute) {
                            is AppRoute.Tab -> when (route.tab) {
                                PrimaryTab.HOME -> HomeScreen(
                                    config = config,
                                    categories = categories,
                                    menuItems = menuItems,
                                    favouriteIds = favouriteIds,
                                    recentlyViewedIds = recentlyViewed,
                                    savedCarts = savedCarts,
                                    reviews = reviews,
                                    language = language,
                                    strings = strings,
                                    onOpenMenuWithCategory = { catId ->
                                        menuCategoryFilter = catId
                                        currentRoute = AppRoute.Tab(PrimaryTab.MENU)
                                    },
                                    onOpenCarts = { currentRoute = AppRoute.Tab(PrimaryTab.CARTS) },
                                    onOpenAiAssistant = { currentRoute = AppRoute.Tab(PrimaryTab.AI_CHEF) },
                                    onToggleFavourite = viewModel::toggleFavourite,
                                    onRecordViewed = viewModel::recordViewedItem,
                                    onAddToCart = { dish, qty, opt, note ->
                                        viewModel.addItemToCart(dish, qty, opt, note)
                                    }
                                )
                                PrimaryTab.MENU -> MenuCatalogScreen(
                                    initialCategoryId = menuCategoryFilter,
                                    categories = categories,
                                    menuItems = menuItems,
                                    favouriteIds = favouriteIds,
                                    reviews = reviews,
                                    language = language,
                                    strings = strings,
                                    onToggleFavourite = viewModel::toggleFavourite,
                                    onRecordViewed = viewModel::recordViewedItem,
                                    onAddToCart = { dish, qty, opt, note ->
                                        viewModel.addItemToCart(dish, qty, opt, note)
                                    }
                                )
                                PrimaryTab.CARTS -> SavedCartsScreen(
                                    carts = savedCarts,
                                    selectedCartId = selectedCartId,
                                    menuItems = menuItems,
                                    maxCartsAllowed = viewModel.currentCartLimit(profile, config),
                                    strings = strings,
                                    onSelectCart = viewModel::selectCart,
                                    onCreateCart = viewModel::createNamedCart,
                                    onRenameCart = viewModel::renameCart,
                                    onDuplicateCart = viewModel::duplicateCart,
                                    onDeleteCart = viewModel::deleteCart,
                                    onUpdateQty = viewModel::updateCartItemQuantity,
                                    onUpdateInstructions = viewModel::updateCartInstructions,
                                    onCheckoutCart = { cart ->
                                        checkoutCartSnapshot = cart
                                        currentRoute = AppRoute.Checkout(cart.id)
                                    },
                                    onBrowseMenu = { currentRoute = AppRoute.Tab(PrimaryTab.MENU) }
                                )
                                PrimaryTab.ORDERS -> OrdersScreen(
                                    orders = orders,
                                    strings = strings,
                                    onCancelOrder = viewModel::cancelOrderWithinWindow,
                                    onAcknowledgeOrder = viewModel::acknowledgeOrder,
                                    onReorder = { ord ->
                                        viewModel.reorderToNewCart(ord)
                                        currentRoute = AppRoute.Tab(PrimaryTab.CARTS)
                                    },
                                    onSubmitReview = viewModel::submitReview,
                                    onShowMessage = viewModel::showMessage,
                                    onBrowseMenu = { currentRoute = AppRoute.Tab(PrimaryTab.MENU) }
                                )
                                PrimaryTab.AI_CHEF -> AiAssistantScreen(
                                    messages = aiMessages,
                                    chatState = aiChatState,
                                    draftCart = aiDraftCart,
                                    menuItems = menuItems,
                                    onSendMessage = viewModel::sendAiMessage,
                                    onGenerateDraftCart = viewModel::requestAiDraftCart,
                                    onSaveDraftCart = { draft ->
                                        viewModel.saveAiDraftToNewCart(draft)
                                        currentRoute = AppRoute.Tab(PrimaryTab.CARTS)
                                    }
                                )
                            }
                            is AppRoute.Checkout -> {
                                val cart = savedCarts.firstOrNull { it.id == route.cartId } ?: checkoutCartSnapshot
                                if (cart == null) {
                                    currentRoute = AppRoute.Tab(PrimaryTab.CARTS)
                                } else {
                                    CheckoutScreen(
                                        cart = cart,
                                        menuItems = menuItems,
                                        config = config,
                                        profile = profile,
                                        addresses = addresses,
                                        coupons = coupons,
                                        strings = strings,
                                        onBack = { currentRoute = AppRoute.Tab(PrimaryTab.CARTS) },
                                        onAddAddress = { viewModel.saveAddress(it) },
                                        onUpdatePhoneInProfile = { phone ->
                                            viewModel.saveProfile(
                                                fullName = profile?.fullName ?: "BITEMATE Customer",
                                                phoneNumber = phone,
                                                phoneVerified = false,
                                                avatarKey = profile?.avatarKey ?: "avatar_chef",
                                                photoUri = profile?.photoUri.orEmpty(),
                                                notifyOrders = profile?.notifyOrders ?: true,
                                                notifyOffers = profile?.notifyOffers ?: true,
                                                notifyRewards = profile?.notifyRewards ?: true
                                            )
                                        },
                                        onSubmitOrder = { fulf, addr, adv, pay, ref, proof, rem, inst, cpn, idemp ->
                                            viewModel.submitOrder(
                                                cart = cart,
                                                fulfilmentType = fulf,
                                                address = addr,
                                                advancePercent = adv,
                                                paymentMethod = pay,
                                                paymentReference = ref,
                                                paymentProofUri = proof,
                                                remainingPaymentMethod = rem,
                                                customerInstructions = inst,
                                                coupon = cpn,
                                                idempotencyKey = idemp
                                            )
                                        },
                                        newIdempotencyKey = viewModel::newIdempotencyKey
                                    )
                                }
                            }
                            is AppRoute.Info -> BusinessInfoScreen(
                                topic = route.topic,
                                config = config,
                                strings = strings,
                                onSubmitRiderInterest = viewModel::submitRiderInterest,
                                onShowMessage = viewModel::showMessage
                            )
                            AppRoute.Favourites -> FavouritesScreen(
                                menuItems = menuItems,
                                favouriteIds = favouriteIds,
                                language = language,
                                strings = strings,
                                onToggleFavourite = viewModel::toggleFavourite,
                                onAddToCart = { dish -> viewModel.addItemToCart(dish, 1, "", "") },
                                onBrowseMenu = { currentRoute = AppRoute.Tab(PrimaryTab.MENU) }
                            )
                            AppRoute.Profile -> ProfileAndAddressesScreen(
                                profile = profile,
                                addresses = addresses,
                                config = config,
                                maxAddresses = viewModel.currentAddressLimit(profile, config),
                                deviceId = deviceId,
                                strings = strings,
                                onSaveProfile = viewModel::saveProfile,
                                onSaveAddress = { viewModel.saveAddress(it) },
                                onDeleteAddress = viewModel::deleteAddress,
                                onExportJson = viewModel::exportCustomerJson,
                                onImportJson = viewModel::importCustomerJson,
                                onShowMessage = viewModel::showMessage
                            )
                            AppRoute.Rewards -> RewardsAndSubscriptionsScreen(
                                profile = profile,
                                config = config,
                                coupons = coupons,
                                onShowMessage = viewModel::showMessage
                            )
                            AppRoute.Notifications -> NotificationsScreen(
                                notifications = notifications,
                                profile = profile,
                                onMarkRead = viewModel::markNotificationRead,
                                onUpdatePrefs = { o, f, r ->
                                    viewModel.saveProfile(
                                        fullName = profile?.fullName ?: "BITEMATE Customer",
                                        phoneNumber = profile?.phoneNumber.orEmpty(),
                                        phoneVerified = profile?.phoneVerified ?: false,
                                        avatarKey = profile?.avatarKey ?: "avatar_chef",
                                        photoUri = profile?.photoUri.orEmpty(),
                                        notifyOrders = o,
                                        notifyOffers = f,
                                        notifyRewards = r
                                    )
                                }
                            )
                            AppRoute.Settings -> SettingsScreen(
                                themePreference = themePreference,
                                language = language,
                                strings = strings,
                                onChangeTheme = { t -> scope.launch { preferences.setThemePreference(t) } },
                                onChangeLanguage = { l -> scope.launch { preferences.setLanguage(l) } }
                            )
                            AppRoute.OwnerAdmin -> if (isOwner) {
                                OwnerManagementScreen(
                                    orders = ownerOrders,
                                    menuItems = menuItems,
                                    categories = categories,
                                    coupons = coupons,
                                    reviews = reviews,
                                    publicConfig = config,
                                    privateSettings = ownerPrivate,
                                    onSavePublicConfig = viewModel::ownerSavePublicConfig,
                                    onSavePrivateSettings = viewModel::ownerSavePrivateSettings,
                                    onToggleDishAvailability = viewModel::ownerToggleMenuAvailability,
                                    onSaveMenuItem = viewModel::ownerSaveMenuItem,
                                    onSaveCategory = viewModel::ownerSaveCategory,
                                    onDeleteCategory = viewModel::ownerDeleteCategory,
                                    onBulkPriceUpdate = viewModel::ownerBulkPriceUpdate,
                                    onUpdateOrder = viewModel::ownerUpdateOrder,
                                    onRetryWhatsApp = viewModel::ownerRetryWhatsApp,
                                    onSaveCoupon = viewModel::ownerSaveCoupon,
                                    onModerateReview = viewModel::ownerModerateReview,
                                    hashSecret = viewModel::hashSecret,
                                    onShowMessage = viewModel::showMessage
                                )
                            } else {
                                currentRoute = AppRoute.Tab(PrimaryTab.HOME)
                            }
                        }
                    }
                }
            }
        }
    }
}
