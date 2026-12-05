package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppPreferences
import com.example.core.CustomerExportHelper
import com.example.data.model.CartLineItem
import com.example.data.model.Coupon
import com.example.data.model.CustomerAddress
import com.example.data.model.CustomerNotification
import com.example.data.model.FavouriteItem
import com.example.data.model.FoodCategory
import com.example.data.model.FulfilmentType
import com.example.data.model.ItemReview
import com.example.data.model.MenuCatalogDefaults
import com.example.data.model.MenuItem
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.OwnerPrivateSettings
import com.example.data.model.PaymentMethod
import com.example.data.model.PublicBusinessConfig
import com.example.data.model.ReferralRecord
import com.example.data.model.RiderInterest
import com.example.data.model.SavedCart
import com.example.data.model.UserProfile
import com.example.data.repository.AiDraftCartSuggestion
import com.example.data.repository.AiFoodAssistantRepository
import com.example.data.repository.BitemateRepository
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiChatUiState {
    data object Idle : AiChatUiState
    data object Loading : AiChatUiState
    data class Streaming(val partialText: String) : AiChatUiState
    data class Error(val message: String) : AiChatUiState
}

data class ChatBubble(
    val isUser: Boolean,
    val text: String
)

enum class MenuSortOption { POPULAR, RATING, PRICE_ASC, PRICE_DESC }

class BitemateViewModel(
    private val repository: BitemateRepository,
    private val aiRepository: AiFoodAssistantRepository,
    private val preferences: AppPreferences,
    val currentUserId: String,
    val isOwner: Boolean,
    val deviceId: String,
    firebaseUser: FirebaseUser
) : ViewModel() {

    private companion object {
        const val TAG = "BitemateVM"
        const val STOP_TIMEOUT_MS = 5000L
    }

    private fun <T> Flow<T>.toUiStateFlow(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val publicConfigState: StateFlow<UiState<PublicBusinessConfig>> =
        repository.observePublicConfig().toUiStateFlow("public config")

    val categoriesState: StateFlow<UiState<List<FoodCategory>>> =
        repository.observeCategories().toUiStateFlow("categories")

    val menuItemsState: StateFlow<UiState<List<MenuItem>>> =
        repository.observeMenuItems().toUiStateFlow("menu items")

    val couponsState: StateFlow<UiState<List<Coupon>>> =
        repository.observeCoupons().toUiStateFlow("coupons")

    val reviewsState: StateFlow<UiState<List<ItemReview>>> =
        repository.observeReviews().toUiStateFlow("reviews")

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toUiStateFlow("user profile")

    val addressesState: StateFlow<UiState<List<CustomerAddress>>> =
        repository.observeAddresses(currentUserId).toUiStateFlow("addresses")

    val savedCartsState: StateFlow<UiState<List<SavedCart>>> =
        repository.observeSavedCarts(currentUserId).toUiStateFlow("saved carts")

    val favouritesState: StateFlow<UiState<List<FavouriteItem>>> =
        repository.observeFavourites(currentUserId).toUiStateFlow("favourites")

    val notificationsState: StateFlow<UiState<List<CustomerNotification>>> =
        repository.observeNotifications(currentUserId).toUiStateFlow("notifications")

    val ordersState: StateFlow<UiState<List<Order>>> =
        repository.observeCustomerOrders(currentUserId).toUiStateFlow("orders")

    val ownerOrdersState: StateFlow<UiState<List<Order>>> = if (isOwner) {
        repository.observeAllOrdersForOwner().toUiStateFlow("owner orders")
    } else {
        flowOf<UiState<List<Order>>>(UiState.Success(emptyList())).stateIn(
            viewModelScope, SharingStarted.Lazily, UiState.Success(emptyList())
        )
    }

    val ownerPrivateSettingsState: StateFlow<UiState<OwnerPrivateSettings?>> = if (isOwner) {
        repository.observeOwnerPrivateSettings().toUiStateFlow("owner private settings")
    } else {
        flowOf<UiState<OwnerPrivateSettings?>>(UiState.Success(null)).stateIn(
            viewModelScope, SharingStarted.Lazily, UiState.Success(null)
        )
    }

    val referralsState: StateFlow<UiState<List<ReferralRecord>>> =
        repository.observeReferrals(currentUserId, isOwner).toUiStateFlow("referrals")

    val riderApplicationsState: StateFlow<UiState<List<RiderInterest>>> =
        repository.observeRiderApplications(currentUserId, isOwner).toUiStateFlow("rider applications")

    val recentlyViewedIds: StateFlow<List<String>> = preferences.recentlyViewedIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val _selectedCartId = MutableStateFlow<String?>(null)
    val selectedCartId: StateFlow<String?> = _selectedCartId.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _lastSubmittedOrder = MutableStateFlow<Order?>(null)
    val lastSubmittedOrder: StateFlow<Order?> = _lastSubmittedOrder.asStateFlow()

    // AI Food Assistant state
    private val _aiChatState = MutableStateFlow<AiChatUiState>(AiChatUiState.Idle)
    val aiChatState: StateFlow<AiChatUiState> = _aiChatState.asStateFlow()

    private val _aiMessages = MutableStateFlow<List<ChatBubble>>(
        listOf(
            ChatBubble(
                isUser = false,
                text = "Assalam-o-Alaikum! I'm BITEMATE's AI Food Assistant. Ask me for meal recommendations by budget or taste, ingredients/allergens, delivery fees, or ask me to build a draft cart for you to review!"
            )
        )
    )
    val aiMessages: StateFlow<List<ChatBubble>> = _aiMessages.asStateFlow()

    private val _aiDraftCart = MutableStateFlow<AiDraftCartSuggestion?>(null)
    val aiDraftCart: StateFlow<AiDraftCartSuggestion?> = _aiDraftCart.asStateFlow()

    private val aiHistory = mutableListOf<Content>()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            repository.ensureCustomerProfileInitialized(firebaseUser, deviceId)
            if (isOwner) {
                repository.seedDefaultCatalogIfEmpty()
            }
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun selectCart(cartId: String?) {
        _selectedCartId.value = cartId
    }

    fun clearLastSubmittedOrder() {
        _lastSubmittedOrder.value = null
    }

    fun recordViewedItem(itemId: String) {
        viewModelScope.launch {
            preferences.recordRecentlyViewed(itemId)
        }
    }

    fun currentConfig(): PublicBusinessConfig =
        (publicConfigState.value as? UiState.Success)?.data ?: MenuCatalogDefaults.defaultPublicConfig

    fun currentMenu(): List<MenuItem> =
        (menuItemsState.value as? UiState.Success)?.data ?: MenuCatalogDefaults.menuItems

    fun currentCategories(): List<FoodCategory> =
        (categoriesState.value as? UiState.Success)?.data ?: MenuCatalogDefaults.categories

    fun currentCartLimit(profile: UserProfile?, config: PublicBusinessConfig): Int {
        return when (profile?.subscriptionTier) {
            "VIP" -> 20
            "PREMIUM" -> 10
            else -> config.freeCartLimit.toInt().coerceAtLeast(1)
        }
    }

    fun currentAddressLimit(profile: UserProfile?, config: PublicBusinessConfig): Int {
        return when (profile?.subscriptionTier) {
            "VIP" -> 12
            "PREMIUM" -> 6
            else -> config.freeAddressLimit.toInt().coerceAtLeast(1)
        }
    }

    fun addItemToCart(
        item: MenuItem,
        quantity: Int,
        selectedOption: String,
        specialInstructions: String,
        targetCartId: String? = _selectedCartId.value
    ) {
        if (!item.available) {
            _snackbarMessage.value = "${item.nameEn} is currently sold out."
            return
        }
        viewModelScope.launch {
            val carts = (savedCartsState.value as? UiState.Success)?.data.orEmpty()
            val profile = (userProfileState.value as? UiState.Success)?.data
            val limit = currentCartLimit(profile, currentConfig())

            val targetCart = carts.firstOrNull { it.id == targetCartId } ?: carts.firstOrNull()
            if (targetCart == null) {
                if (carts.size >= limit) {
                    _snackbarMessage.value = "Cart limit reached ($limit). Delete an old cart or upgrade your plan."
                    return@launch
                }
                val newLine = CartLineItem(
                    itemId = item.id,
                    nameEn = item.nameEn,
                    nameUr = item.nameUr,
                    unitPricePkr = item.pricePkr,
                    quantity = quantity.toLong().coerceAtLeast(1L),
                    selectedOption = selectedOption,
                    specialInstructions = specialInstructions
                )
                val res = repository.createOrUpdateSavedCart(
                    SavedCart(name = "Order Cart 1", items = listOf(newLine))
                )
                res.onSuccess { id ->
                    _selectedCartId.value = id
                    _snackbarMessage.value = "Added ${item.nameEn} to Order Cart 1"
                }.onFailure { e ->
                    _snackbarMessage.value = e.localizedMessage ?: "Failed to create cart"
                }
            } else {
                val updatedItems = targetCart.items.toMutableList()
                val idx = updatedItems.indexOfFirst {
                    it.itemId == item.id && it.selectedOption == selectedOption && it.specialInstructions == specialInstructions
                }
                if (idx >= 0) {
                    val existing = updatedItems[idx]
                    updatedItems[idx] = existing.copy(
                        unitPricePkr = item.pricePkr,
                        quantity = (existing.quantity + quantity).coerceAtMost(50L)
                    )
                } else {
                    updatedItems.add(
                        CartLineItem(
                            itemId = item.id,
                            nameEn = item.nameEn,
                            nameUr = item.nameUr,
                            unitPricePkr = item.pricePkr,
                            quantity = quantity.toLong().coerceAtLeast(1L),
                            selectedOption = selectedOption,
                            specialInstructions = specialInstructions
                        )
                    )
                }
                repository.createOrUpdateSavedCart(targetCart.copy(items = updatedItems), targetCart.id)
                    .onSuccess {
                        _selectedCartId.value = targetCart.id
                        _snackbarMessage.value = "Added ${item.nameEn} to ${targetCart.name}"
                    }
                    .onFailure { e ->
                        _snackbarMessage.value = e.localizedMessage ?: "Failed to update cart"
                    }
            }
        }
    }

    fun createNamedCart(name: String) {
        viewModelScope.launch {
            val carts = (savedCartsState.value as? UiState.Success)?.data.orEmpty()
            val profile = (userProfileState.value as? UiState.Success)?.data
            val limit = currentCartLimit(profile, currentConfig())
            if (carts.size >= limit) {
                _snackbarMessage.value = "Cart limit reached ($limit). Upgrade subscription or remove a cart."
                return@launch
            }
            repository.createOrUpdateSavedCart(SavedCart(name = name))
                .onSuccess { id ->
                    _selectedCartId.value = id
                    _snackbarMessage.value = "Created cart '$name'"
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not create cart" }
        }
    }

    fun renameCart(cart: SavedCart, newName: String) {
        viewModelScope.launch {
            repository.createOrUpdateSavedCart(cart.copy(name = newName), cart.id)
                .onSuccess { _snackbarMessage.value = "Cart renamed" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Rename failed" }
        }
    }

    fun duplicateCart(cart: SavedCart) {
        viewModelScope.launch {
            val carts = (savedCartsState.value as? UiState.Success)?.data.orEmpty()
            val profile = (userProfileState.value as? UiState.Success)?.data
            val limit = currentCartLimit(profile, currentConfig())
            if (carts.size >= limit) {
                _snackbarMessage.value = "Cart limit reached ($limit)."
                return@launch
            }
            repository.createOrUpdateSavedCart(
                SavedCart(
                    name = "${cart.name.take(45)} (Copy)",
                    items = cart.items,
                    specialInstructions = cart.specialInstructions
                )
            ).onSuccess {
                _snackbarMessage.value = "Duplicated cart"
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Duplicate failed"
            }
        }
    }

    fun updateCartItemQuantity(cart: SavedCart, index: Int, newQty: Long) {
        viewModelScope.launch {
            val list = cart.items.toMutableList()
            if (index !in list.indices) return@launch
            if (newQty <= 0L) {
                list.removeAt(index)
            } else {
                list[index] = list[index].copy(quantity = newQty.coerceAtMost(50L))
            }
            repository.createOrUpdateSavedCart(cart.copy(items = list), cart.id)
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to update quantity" }
        }
    }

    fun updateCartInstructions(cart: SavedCart, instructions: String) {
        viewModelScope.launch {
            repository.createOrUpdateSavedCart(cart.copy(specialInstructions = instructions), cart.id)
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to save note" }
        }
    }

    fun deleteCart(cartId: String) {
        viewModelScope.launch {
            repository.deleteSavedCart(cartId)
                .onSuccess { _snackbarMessage.value = "Cart deleted" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    fun toggleFavourite(item: MenuItem, isFav: Boolean) {
        viewModelScope.launch {
            repository.toggleFavourite(item, isFav)
                .onSuccess {
                    _snackbarMessage.value = if (isFav) "Removed from favourites" else "Saved to favourites"
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to update favourites" }
        }
    }

    fun saveProfile(
        fullName: String,
        phoneNumber: String,
        phoneVerified: Boolean,
        avatarKey: String,
        photoUri: String,
        notifyOrders: Boolean,
        notifyOffers: Boolean,
        notifyRewards: Boolean
    ) {
        viewModelScope.launch {
            repository.updateCustomerProfile(
                fullName = fullName,
                phoneNumber = phoneNumber,
                phoneVerified = phoneVerified,
                avatarKey = avatarKey,
                photoUri = photoUri,
                boundDeviceId = deviceId,
                notifyOrders = notifyOrders,
                notifyOffers = notifyOffers,
                notifyRewards = notifyRewards
            ).onSuccess {
                _snackbarMessage.value = "Profile saved"
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to save profile"
            }
        }
    }

    fun saveAddress(address: CustomerAddress, existingId: String? = null) {
        viewModelScope.launch {
            val addrs = (addressesState.value as? UiState.Success)?.data.orEmpty()
            val profile = (userProfileState.value as? UiState.Success)?.data
            val limit = currentAddressLimit(profile, currentConfig())
            if (existingId == null && addrs.size >= limit) {
                _snackbarMessage.value = "Address limit reached ($limit). Remove one or upgrade subscription."
                return@launch
            }
            repository.saveAddress(address, existingId)
                .onSuccess { _snackbarMessage.value = "Address saved" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to save address" }
        }
    }

    fun deleteAddress(addressId: String) {
        viewModelScope.launch {
            repository.deleteAddress(addressId)
                .onSuccess { _snackbarMessage.value = "Address removed" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to remove address" }
        }
    }

    fun submitOrder(
        cart: SavedCart,
        fulfilmentType: FulfilmentType,
        address: CustomerAddress?,
        advancePercent: Int,
        paymentMethod: PaymentMethod,
        paymentReference: String,
        paymentProofUri: String,
        remainingPaymentMethod: String,
        customerInstructions: String,
        coupon: Coupon?,
        idempotencyKey: String
    ) {
        val profile = (userProfileState.value as? UiState.Success)?.data
        if (profile == null) {
            _snackbarMessage.value = "Loading profile, please try again."
            return
        }
        viewModelScope.launch {
            repository.placeOrderFromCart(
                cart = cart,
                liveMenuItems = currentMenu(),
                publicConfig = currentConfig(),
                customerProfile = profile,
                fulfilmentType = fulfilmentType,
                selectedAddress = address,
                advancePercent = advancePercent,
                paymentMethod = paymentMethod,
                paymentReference = paymentReference,
                paymentProofUri = paymentProofUri,
                remainingPaymentMethod = remainingPaymentMethod,
                customerInstructions = customerInstructions,
                appliedCoupon = coupon,
                idempotencyKey = idempotencyKey
            ).onSuccess { order ->
                _lastSubmittedOrder.value = order
                _snackbarMessage.value = "Order ${order.orderNumber} submitted! Owner notified in queue."
            }.onFailure { e ->
                _snackbarMessage.value = e.localizedMessage ?: "Order submission failed"
            }
        }
    }

    fun reorderToNewCart(order: Order) {
        viewModelScope.launch {
            val menuById = currentMenu().associateBy { it.id }
            val refreshed = order.items.mapNotNull { line ->
                val live = menuById[line.itemId]
                if (live != null && live.available) {
                    line.copy(
                        nameEn = live.nameEn,
                        nameUr = live.nameUr,
                        unitPricePkr = live.pricePkr
                    )
                } else null
            }
            if (refreshed.isEmpty()) {
                _snackbarMessage.value = "None of those items are currently available."
                return@launch
            }
            repository.createOrUpdateSavedCart(
                SavedCart(
                    name = "Reorder ${order.orderNumber}",
                    items = refreshed,
                    specialInstructions = order.customerInstructions
                )
            ).onSuccess { id ->
                _selectedCartId.value = id
                _snackbarMessage.value = "Created cart with latest menu prices!"
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Reorder failed"
            }
        }
    }

    fun cancelOrderWithinWindow(order: Order, reason: String) {
        viewModelScope.launch {
            repository.cancelOrderWithinWindow(order, reason)
                .onSuccess { _snackbarMessage.value = "Order ${order.orderNumber} cancelled." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Cancellation window expired or denied." }
        }
    }

    fun acknowledgeOrder(orderId: String) {
        viewModelScope.launch {
            repository.acknowledgeOrderDelivery(orderId)
                .onSuccess { _snackbarMessage.value = "Thank you for confirming receipt!" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to confirm receipt" }
        }
    }

    fun submitReview(itemId: String, orderId: String, rating: Int, comment: String, photoUri: String) {
        val name = (userProfileState.value as? UiState.Success)?.data?.fullName ?: "BITEMATE Customer"
        viewModelScope.launch {
            repository.submitReview(itemId, orderId, name, rating, comment, photoUri)
                .onSuccess { _snackbarMessage.value = "Review published!" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Review requires a completed order for this item." }
        }
    }

    fun submitRiderInterest(name: String, phone: String, area: String, vehicleType: String, note: String) {
        viewModelScope.launch {
            repository.submitRiderInterest(name, phone, area, vehicleType, note)
                .onSuccess { _snackbarMessage.value = "Rider interest submitted to BITEMATE management." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Submission failed" }
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { repository.markNotificationRead(id) }
    }

    fun exportCustomerJson(): String {
        val profile = (userProfileState.value as? UiState.Success)?.data
        val addrs = (addressesState.value as? UiState.Success)?.data.orEmpty()
        val favs = (favouritesState.value as? UiState.Success)?.data.orEmpty()
        val orders = (ordersState.value as? UiState.Success)?.data.orEmpty()
        return CustomerExportHelper.exportToJson(profile, addrs, favs, orders)
    }

    fun importCustomerJson(json: String) {
        viewModelScope.launch {
            CustomerExportHelper.parseValidatedImport(json).onSuccess { imported ->
                var importedAddrs = 0
                for (addr in imported.addresses.take(3)) {
                    repository.saveAddress(addr)
                    importedAddrs++
                }
                _snackbarMessage.value = "Validated import complete ($importedAddrs addresses)."
            }.onFailure { e ->
                _snackbarMessage.value = e.localizedMessage ?: "Invalid JSON export"
            }
        }
    }

    // --- AI FOOD ASSISTANT ---
    fun sendAiMessage(userText: String) {
        val trimmed = userText.trim()
        if (trimmed.isBlank()) return
        _aiMessages.value = _aiMessages.value + ChatBubble(isUser = true, text = trimmed)
        _aiChatState.value = AiChatUiState.Loading

        val menu = currentMenu()
        val config = currentConfig()
        val favIds = (favouritesState.value as? UiState.Success)?.data.orEmpty().map { it.itemId }.toSet()
        val orders = (ordersState.value as? UiState.Success)?.data.orEmpty()

        viewModelScope.launch {
            try {
                val reply = aiRepository.streamChatReply(
                    userMessage = trimmed,
                    history = aiHistory.toList(),
                    menuItems = menu,
                    config = config,
                    favouriteIds = favIds,
                    recentOrders = orders,
                    onChunk = { partial ->
                        _aiChatState.value = AiChatUiState.Streaming(partial)
                    }
                )
                if (reply.isNotBlank()) {
                    aiHistory.add(content("user") { text(trimmed) })
                    aiHistory.add(content("model") { text(reply) })
                    _aiMessages.value = _aiMessages.value + ChatBubble(isUser = false, text = reply)
                    _aiChatState.value = AiChatUiState.Idle
                } else {
                    _aiChatState.value = AiChatUiState.Error("AI assistant returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                _aiChatState.value = AiChatUiState.Error("Request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI chat failed", e)
                _aiChatState.value = AiChatUiState.Error(e.localizedMessage ?: "AI request failed.")
            }
        }
    }

    fun requestAiDraftCart(requestText: String) {
        val menu = currentMenu()
        val config = currentConfig()
        val favIds = (favouritesState.value as? UiState.Success)?.data.orEmpty().map { it.itemId }.toSet()
        val orders = (ordersState.value as? UiState.Success)?.data.orEmpty()
        val defaultDist = (addressesState.value as? UiState.Success)?.data?.firstOrNull()?.distanceKm ?: 2.0

        _aiChatState.value = AiChatUiState.Loading
        viewModelScope.launch {
            try {
                val draft = aiRepository.generateDraftCart(
                    userRequest = requestText,
                    menuItems = menu,
                    config = config,
                    favouriteIds = favIds,
                    recentOrders = orders,
                    estimatedDistanceKm = defaultDist
                )
                _aiDraftCart.value = draft
                _aiChatState.value = AiChatUiState.Idle
            } catch (e: TimeoutCancellationException) {
                _aiChatState.value = AiChatUiState.Error("Draft cart timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI draft cart failed", e)
                _aiChatState.value = AiChatUiState.Error(e.localizedMessage ?: "Could not prepare draft cart.")
            }
        }
    }

    fun saveAiDraftToNewCart(draft: AiDraftCartSuggestion) {
        val menuById = currentMenu().associateBy { it.id }
        val lines = draft.items.mapNotNull { (id, qty) ->
            val item = menuById[id] ?: return@mapNotNull null
            if (!item.available) return@mapNotNull null
            CartLineItem(
                itemId = item.id,
                nameEn = item.nameEn,
                nameUr = item.nameUr,
                unitPricePkr = item.pricePkr,
                quantity = qty.toLong()
            )
        }
        if (lines.isEmpty()) {
            _snackbarMessage.value = "No available items in draft cart."
            return
        }
        viewModelScope.launch {
            repository.createOrUpdateSavedCart(
                SavedCart(name = draft.cartName.ifBlank { "AI Draft Cart" }, items = lines)
            ).onSuccess { id ->
                _selectedCartId.value = id
                _aiDraftCart.value = null
                _snackbarMessage.value = "Draft cart saved for your review & checkout!"
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to save draft cart"
            }
        }
    }

    // --- OWNER PRIVATE MANAGEMENT ACTIONS ---
    fun ownerSavePublicConfig(config: PublicBusinessConfig) {
        viewModelScope.launch {
            repository.ownerUpdatePublicConfig(config)
                .onSuccess { _snackbarMessage.value = "Public business settings updated" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Update failed" }
        }
    }

    fun ownerSavePrivateSettings(settings: OwnerPrivateSettings) {
        viewModelScope.launch {
            repository.ownerSavePrivateSettings(settings)
                .onSuccess { _snackbarMessage.value = "Private owner settings saved" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to save private settings" }
        }
    }

    fun ownerToggleMenuAvailability(item: MenuItem) {
        viewModelScope.launch {
            repository.ownerSaveMenuItem(item.copy(available = !item.available), isNew = false)
                .onSuccess { _snackbarMessage.value = "${item.nameEn} marked ${if (!item.available) "Available" else "Sold Out"}" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Update failed" }
        }
    }

    fun ownerSaveMenuItem(item: MenuItem, isNew: Boolean) {
        viewModelScope.launch {
            repository.ownerSaveMenuItem(item, isNew)
                .onSuccess { _snackbarMessage.value = "Saved ${item.nameEn}" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Save failed" }
        }
    }

    fun ownerSaveCategory(cat: FoodCategory, isNew: Boolean) {
        viewModelScope.launch {
            repository.ownerSaveCategory(cat, isNew)
                .onSuccess { _snackbarMessage.value = "Category saved" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Category save failed" }
        }
    }

    fun ownerDeleteCategory(catId: String) {
        viewModelScope.launch {
            repository.ownerDeleteCategory(catId)
                .onSuccess { _snackbarMessage.value = "Category deleted" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    fun ownerBulkPriceUpdate(percent: Int) {
        viewModelScope.launch {
            repository.ownerBulkAdjustPrices(percent)
                .onSuccess { count -> _snackbarMessage.value = "Updated prices for $count items ($percent%)" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Bulk update failed" }
        }
    }

    fun ownerUpdateOrder(
        order: Order,
        newStatus: OrderStatus? = null,
        verifyPayment: Boolean? = null,
        rejectionReason: String? = null,
        refundAmountPkr: Long? = null,
        refundStatus: String? = null,
        refundReason: String? = null
    ) {
        viewModelScope.launch {
            repository.ownerUpdateOrder(
                order = order,
                newStatus = newStatus,
                verifyPayment = verifyPayment,
                rejectionReason = rejectionReason,
                refundAmountPkr = refundAmountPkr,
                refundStatus = refundStatus,
                refundReason = refundReason
            ).onSuccess {
                _snackbarMessage.value = "Order ${order.orderNumber} updated"
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Order update failed"
            }
        }
    }

    fun ownerRetryWhatsApp(order: Order) {
        val settings = (ownerPrivateSettingsState.value as? UiState.Success)?.data
        if (settings == null) {
            _snackbarMessage.value = "Private settings not loaded yet."
            return
        }
        viewModelScope.launch {
            repository.retryWhatsAppDispatchForOrder(order, settings)
                .onSuccess { status -> _snackbarMessage.value = "WhatsApp dispatch: $status" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Retry failed" }
        }
    }

    fun ownerSaveCoupon(coupon: Coupon) {
        viewModelScope.launch {
            repository.ownerSaveCoupon(coupon)
                .onSuccess { _snackbarMessage.value = "Coupon ${coupon.code} saved" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Coupon save failed" }
        }
    }

    fun ownerModerateReview(reviewId: String, hidden: Boolean, reply: String) {
        viewModelScope.launch {
            repository.ownerModerateReview(reviewId, hidden, reply)
                .onSuccess { _snackbarMessage.value = "Review moderation saved" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Moderation failed" }
        }
    }

    fun hashSecret(raw: String): String = repository.sha256(raw)

    fun newIdempotencyKey(): String = "IDEMP-${UUID.randomUUID()}"
}
