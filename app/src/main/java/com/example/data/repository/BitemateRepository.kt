package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.DeliveryCalculator
import com.example.core.OperationType
import com.example.core.WhatsAppDispatcher
import com.example.core.handleFirestoreError
import com.example.data.model.CartLineItem
import com.example.data.model.Coupon
import com.example.data.model.CustomerAddress
import com.example.data.model.CustomerNotification
import com.example.data.model.FavouriteItem
import com.example.data.model.FoodCategory
import com.example.data.model.FulfilmentType
import com.example.data.model.ItemReview
import com.example.data.model.MembershipTier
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
import com.example.data.model.SubscriptionTier
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest
import java.util.UUID

class BitemateRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> safeCollectionFlow(
        path: String,
        query: Query,
        mapper: (List<DocumentSnapshot>) -> T
    ): Flow<T> = flow {
        val uid = requireUserId()
        emitAll(
            query.snapshots()
                .map { snapshot -> mapper(snapshot.documents) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val exceptionToLog = fsError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observePublicConfig(): Flow<PublicBusinessConfig> = flow {
        val uid = requireUserId()
        val docRef = db.collection("public_config").document("main")
        emitAll(
            docRef.snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            PublicBusinessConfig::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: MenuCatalogDefaults.defaultPublicConfig
                    } else {
                        MenuCatalogDefaults.defaultPublicConfig
                    }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val exceptionToLog = fsError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, "public_config/main")
                    }
                    throw error
                }
        )
    }

    fun observeCategories(): Flow<List<FoodCategory>> =
        safeCollectionFlow(
            path = "categories",
            query = db.collection("categories")
        ) { docs ->
            val list = docs.mapNotNull {
                it.toObject(FoodCategory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.sortedBy { it.sortOrder }
            list.ifEmpty { MenuCatalogDefaults.categories }
        }

    fun observeMenuItems(): Flow<List<MenuItem>> =
        safeCollectionFlow(
            path = "menu_items",
            query = db.collection("menu_items")
        ) { docs ->
            val list = docs.mapNotNull {
                it.toObject(MenuItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.sortedByDescending { it.popularityScore }
            list.ifEmpty { MenuCatalogDefaults.menuItems }
        }

    fun observeCoupons(): Flow<List<Coupon>> =
        safeCollectionFlow(
            path = "coupons",
            query = db.collection("coupons")
        ) { docs ->
            val list = docs.mapNotNull {
                it.toObject(Coupon::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            list.ifEmpty { MenuCatalogDefaults.defaultCoupons }
        }

    fun observeReviews(): Flow<List<ItemReview>> =
        safeCollectionFlow(
            path = "reviews",
            query = db.collection("reviews")
        ) { docs ->
            docs.mapNotNull {
                it.toObject(ItemReview::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.sortedByDescending { it.createdAt?.seconds ?: 0L }
        }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch" }
        val docRef = db.collection("users").document(userId)
        emitAll(
            docRef.snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val exceptionToLog = fsError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, "users/$userId")
                    }
                    throw error
                }
        )
    }

    fun observeAddresses(userId: String): Flow<List<CustomerAddress>> =
        safeCollectionFlow(
            path = "users/$userId/addresses",
            query = db.collection("users").document(userId).collection("addresses")
        ) { docs ->
            docs.mapNotNull {
                it.toObject(CustomerAddress::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.sortedByDescending { it.defaultAddress }
        }

    fun observeSavedCarts(userId: String): Flow<List<SavedCart>> =
        safeCollectionFlow(
            path = "users/$userId/carts",
            query = db.collection("users").document(userId).collection("carts")
        ) { docs ->
            docs.mapNotNull {
                it.toObject(SavedCart::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.sortedByDescending { it.updatedAt?.seconds ?: 0L }
        }

    fun observeFavourites(userId: String): Flow<List<FavouriteItem>> =
        safeCollectionFlow(
            path = "users/$userId/favourites",
            query = db.collection("users").document(userId).collection("favourites")
        ) { docs ->
            docs.mapNotNull {
                it.toObject(FavouriteItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        }

    fun observeNotifications(userId: String): Flow<List<CustomerNotification>> =
        safeCollectionFlow(
            path = "users/$userId/notifications",
            query = db.collection("users").document(userId).collection("notifications")
        ) { docs ->
            docs.mapNotNull {
                it.toObject(CustomerNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.sortedByDescending { it.createdAt?.seconds ?: 0L }
        }

    fun observeCustomerOrders(userId: String): Flow<List<Order>> =
        safeCollectionFlow(
            path = "orders",
            query = db.collection("orders").whereEqualTo("userId", userId)
        ) { docs ->
            docs.mapNotNull {
                it.toObject(Order::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.sortedByDescending { it.createdAt?.seconds ?: 0L }
        }

    fun observeAllOrdersForOwner(): Flow<List<Order>> =
        safeCollectionFlow(
            path = "orders",
            query = db.collection("orders")
        ) { docs ->
            docs.mapNotNull {
                it.toObject(Order::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.sortedByDescending { it.createdAt?.seconds ?: 0L }
        }

    fun observeOwnerPrivateSettings(): Flow<OwnerPrivateSettings?> = flow {
        val uid = requireUserId()
        val docRef = db.collection("owner_private").document("settings")
        emitAll(
            docRef.snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(OwnerPrivateSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else OwnerPrivateSettings(id = "settings")
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val exceptionToLog = fsError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, "owner_private/settings")
                    }
                    throw error
                }
        )
    }

    fun observeReferrals(userId: String, isOwner: Boolean): Flow<List<ReferralRecord>> {
        val query = if (isOwner) {
            db.collection("referrals")
        } else {
            db.collection("referrals").whereEqualTo("referrerUserId", userId)
        }
        return safeCollectionFlow("referrals", query) { docs ->
            docs.mapNotNull {
                it.toObject(ReferralRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        }
    }

    fun observeRiderApplications(userId: String, isOwner: Boolean): Flow<List<RiderInterest>> {
        val query = if (isOwner) {
            db.collection("rider_applications")
        } else {
            db.collection("rider_applications").whereEqualTo("userId", userId)
        }
        return safeCollectionFlow("rider_applications", query) { docs ->
            docs.mapNotNull {
                it.toObject(RiderInterest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        }
    }

    suspend fun ensureCustomerProfileInitialized(user: FirebaseUser, deviceId: String): Result<Unit> {
        val path = "users/${user.uid}"
        return try {
            val uid = requireUserId()
            check(uid == user.uid)
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val referralCode = "BM-${uid.take(6).uppercase()}"
                val payload = mapOf(
                    "userId" to uid,
                    "fullName" to (user.displayName?.takeIf { it.isNotBlank() } ?: "BITEMATE Customer"),
                    "email" to (user.email ?: "customer@bitemate.pk"),
                    "phoneNumber" to (user.phoneNumber ?: ""),
                    "phoneVerified" to false,
                    "avatarKey" to "avatar_chef",
                    "photoUri" to (user.photoUrl?.toString() ?: ""),
                    "boundDeviceId" to deviceId,
                    "subscriptionTier" to SubscriptionTier.BASIC.name,
                    "loyaltyPoints" to 0L,
                    "membershipTier" to MembershipTier.BRONZE.name,
                    "referralCode" to referralCode,
                    "notifyOrders" to true,
                    "notifyOffers" to true,
                    "notifyRewards" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCustomerProfile(
        fullName: String,
        phoneNumber: String,
        phoneVerified: Boolean,
        avatarKey: String,
        photoUri: String,
        boundDeviceId: String,
        notifyOrders: Boolean,
        notifyOffers: Boolean,
        notifyRewards: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            require(fullName.trim().length in 1..100) { "Full name must be 1–100 characters." }
            require(phoneNumber.trim().length <= 32) { "Phone number is too long." }
            db.collection("users").document(uid).update(
                mapOf(
                    "fullName" to fullName.trim(),
                    "phoneNumber" to phoneNumber.trim(),
                    "phoneVerified" to phoneVerified,
                    "avatarKey" to avatarKey,
                    "photoUri" to photoUri,
                    "boundDeviceId" to boundDeviceId,
                    "notifyOrders" to notifyOrders,
                    "notifyOffers" to notifyOffers,
                    "notifyRewards" to notifyRewards,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveAddress(address: CustomerAddress, existingId: String? = null): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = existingId?.takeIf { it.isNotBlank() } ?: "addr_${UUID.randomUUID().toString().take(10)}"
        val path = "users/$uid/addresses/$docId"
        return try {
            require(address.area.isNotBlank() && address.houseNumber.isNotBlank()) {
                "Area and house/building number are required."
            }
            val ref = db.collection("users").document(uid).collection("addresses").document(docId)
            if (existingId.isNullOrBlank()) {
                ref.set(address.toCreateMap()).await()
            } else {
                ref.update(
                    mapOf(
                        "label" to address.label,
                        "recipientName" to address.recipientName.take(100),
                        "recipientPhone" to address.recipientPhone.take(32),
                        "area" to address.area.take(120),
                        "houseNumber" to address.houseNumber.take(80),
                        "street" to address.street.take(120),
                        "landmark" to address.landmark.take(160),
                        "instructions" to address.instructions.take(300),
                        "latitude" to address.latitude,
                        "longitude" to address.longitude,
                        "distanceKm" to address.distanceKm,
                        "defaultAddress" to address.defaultAddress,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAddress(addressId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/addresses/$addressId"
        return try {
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun createOrUpdateSavedCart(cart: SavedCart, existingCartId: String? = null): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cartId = existingCartId?.takeIf { it.isNotBlank() } ?: "cart_${UUID.randomUUID().toString().take(10)}"
        val path = "users/$uid/carts/$cartId"
        return try {
            require(cart.name.trim().length in 1..60) { "Cart name must be 1–60 characters." }
            val ref = db.collection("users").document(uid).collection("carts").document(cartId)
            if (existingCartId.isNullOrBlank()) {
                ref.set(cart.copy(name = cart.name.trim()).toCreateMap()).await()
            } else {
                ref.update(
                    mapOf(
                        "name" to cart.name.trim().take(60),
                        "items" to cart.items.take(50).map { it.toMap() },
                        "specialInstructions" to cart.specialInstructions.take(500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(cartId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSavedCart(cartId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/carts/$cartId"
        return try {
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleFavourite(item: MenuItem, currentlyFavourite: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/favourites/${item.id}"
        return try {
            val ref = db.document(path)
            if (currentlyFavourite) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "itemId" to item.id,
                        "itemName" to item.nameEn.take(120),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/notifications/$notificationId"
        return try {
            db.document(path).update(
                mapOf(
                    "readFlag" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Places an order using refreshed live menu prices, server-rules-aligned totals,
     * 70% or 100% advance requirement, and idempotency key.
     * Saves the order in Firestore BEFORE any WhatsApp dispatch attempt.
     */
    suspend fun placeOrderFromCart(
        cart: SavedCart,
        liveMenuItems: List<MenuItem>,
        publicConfig: PublicBusinessConfig,
        customerProfile: UserProfile,
        fulfilmentType: FulfilmentType,
        selectedAddress: CustomerAddress?,
        advancePercent: Int,
        paymentMethod: PaymentMethod,
        paymentReference: String,
        paymentProofUri: String,
        remainingPaymentMethod: String,
        customerInstructions: String,
        appliedCoupon: Coupon?,
        idempotencyKey: String
    ): Result<Order> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("User must be signed in."))
        val orderId = "ord_${idempotencyKey.take(24)}"
        val path = "orders/$orderId"
        return try {
            require(publicConfig.orderingOpen) {
                publicConfig.closureNotice.ifBlank { "BITEMATE is currently closed for new orders." }
            }
            require(customerProfile.phoneNumber.trim().length >= 7) {
                "Please add a valid phone number in your profile before placing an order."
            }
            require(cart.items.isNotEmpty()) { "Your cart is empty." }
            require(advancePercent == 70 || advancePercent == 100) { "Advance must be 70% or 100%." }

            // 1. Refresh every cart line item against latest live prices & availability
            val menuById = liveMenuItems.associateBy { it.id }
            val refreshedItems = cart.items.map { line ->
                val liveItem = menuById[line.itemId]
                    ?: throw IllegalStateException("${line.nameEn} is no longer on the menu.")
                require(liveItem.available) { "${liveItem.nameEn} is currently sold out." }
                line.copy(
                    nameEn = liveItem.nameEn,
                    nameUr = liveItem.nameUr,
                    unitPricePkr = liveItem.pricePkr
                )
            }

            val subtotalPkr = refreshedItems.sumOf { it.lineTotalPkr }
            require(subtotalPkr > 0L) { "Order subtotal must be greater than Rs. 0." }

            // 2. Validate discount
            val discountPkr = if (appliedCoupon != null && appliedCoupon.active && subtotalPkr >= appliedCoupon.minOrderPkr) {
                val rawDiscount = if (appliedCoupon.discountType == "PERCENTAGE") {
                    (subtotalPkr * appliedCoupon.discountValue) / 100L
                } else {
                    appliedCoupon.discountValue
                }
                rawDiscount.coerceAtMost(appliedCoupon.maxDiscountPkr.coerceAtLeast(1L)).coerceAtMost(subtotalPkr - 1L)
            } else 0L

            // 3. Validate delivery coverage & fee
            var deliveryFeePkr = 0L
            var deliveryAddressText = "Self-Pickup at ${publicConfig.outletAddress}"
            var deliveryArea = "Latifabad Unit No. 8"
            var distanceKm = 0.0
            if (fulfilmentType == FulfilmentType.DELIVERY) {
                val addr = selectedAddress ?: throw IllegalStateException("Please select a delivery address.")
                val quote = DeliveryCalculator.quoteDelivery(
                    distanceKm = addr.distanceKm,
                    maxDeliveryKm = publicConfig.maxDeliveryKm,
                    baseFeeUnder1Km = publicConfig.baseFeeUnder1Km.toInt(),
                    extraKmStepFee = publicConfig.extraKmStepFee.toInt()
                )
                require(quote.withinCoverage) {
                    "Address is ${quote.distanceKm} km away, outside our ${publicConfig.maxDeliveryKm} km Hyderabad delivery coverage."
                }
                deliveryFeePkr = quote.feePkr.toLong()
                deliveryAddressText = addr.formattedAddress()
                deliveryArea = addr.area
                distanceKm = quote.distanceKm
            }

            val totalPkr = (subtotalPkr - discountPkr + deliveryFeePkr).coerceAtLeast(1L)
            val advanceAmountPkr = if (advancePercent == 100) totalPkr else ((totalPkr * 70L + 99L) / 100L).coerceAtMost(totalPkr)
            val remainingAmountPkr = (totalPkr - advanceAmountPkr).coerceAtLeast(0L)

            val initialStatus = if (paymentReference.isNotBlank() || paymentProofUri.isNotBlank()) {
                OrderStatus.PAYMENT_SUBMITTED.name
            } else {
                OrderStatus.AWAITING_OWNER_CONFIRMATION.name
            }
            val orderNumber = "BM-${(100000..999999).random()}"

            // Check idempotency so retries never create duplicate orders
            val existingSnap = db.document(path).get().await()
            if (existingSnap.exists()) {
                val existingOrder = existingSnap.toObject(Order::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (existingOrder != null) return Result.success(existingOrder)
            }

            val orderPayload = mutableMapOf<String, Any>(
                "orderNumber" to orderNumber,
                "userId" to uid,
                "customerName" to customerProfile.fullName.take(100),
                "customerPhone" to customerProfile.phoneNumber.take(32),
                "customerEmail" to customerProfile.email.take(160),
                "fulfilmentType" to fulfilmentType.name,
                "deliveryAddressText" to deliveryAddressText.take(500),
                "deliveryArea" to deliveryArea.take(120),
                "distanceKm" to distanceKm,
                "items" to refreshedItems.map { it.toMap() },
                "subtotalPkr" to subtotalPkr,
                "discountPkr" to discountPkr,
                "deliveryFeePkr" to deliveryFeePkr,
                "totalPkr" to totalPkr,
                "advancePercent" to advancePercent.toLong(),
                "advanceAmountPkr" to advanceAmountPkr,
                "remainingAmountPkr" to remainingAmountPkr,
                "remainingPaymentMethod" to remainingPaymentMethod.take(60),
                "paymentMethod" to paymentMethod.name,
                "paymentVerified" to false,
                "status" to initialStatus,
                "customerAcknowledged" to false,
                "idempotencyKey" to idempotencyKey,
                "whatsappDispatchStatus" to "NOT_CONFIGURED",
                "whatsappAttempts" to 0L,
                "whatsappLastError" to "Pending owner WhatsApp Business API webhook dispatch",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (discountPkr > 0 && appliedCoupon != null) {
                orderPayload["couponCode"] = appliedCoupon.code.take(32)
            }
            if (paymentReference.isNotBlank()) {
                orderPayload["paymentReference"] = paymentReference.trim().take(120)
            }
            if (paymentProofUri.isNotBlank()) {
                orderPayload["paymentProofUri"] = paymentProofUri.trim().take(600)
            }
            val combinedInstructions = listOf(cart.specialInstructions, customerInstructions)
                .filter { it.isNotBlank() }
                .joinToString(" | ")
                .take(500)
            if (combinedInstructions.isNotBlank()) {
                orderPayload["customerInstructions"] = combinedInstructions
            }

            // Save order FIRST so it is never lost
            db.document(path).set(orderPayload).await()

            // Create initial customer in-app notification
            val notifId = "notif_${UUID.randomUUID().toString().take(10)}"
            db.collection("users").document(uid).collection("notifications").document(notifId)
                .set(
                    mapOf(
                        "title" to "Order $orderNumber Submitted",
                        "body" to "Your order (Rs. $totalPkr) has been saved and queued for owner verification and confirmation.",
                        "category" to "ORDER_SUBMITTED",
                        "orderId" to orderId,
                        "readFlag" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            // Clear submitted cart items after successful save
            if (cart.id.isNotBlank()) {
                db.collection("users").document(uid).collection("carts").document(cart.id).delete().await()
            }

            val savedOrder = db.document(path).get().await()
                .toObject(Order::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: Order(
                    id = orderId,
                    orderNumber = orderNumber,
                    userId = uid,
                    customerName = customerProfile.fullName,
                    customerPhone = customerProfile.phoneNumber,
                    fulfilmentType = fulfilmentType.name,
                    deliveryAddressText = deliveryAddressText,
                    items = refreshedItems,
                    subtotalPkr = subtotalPkr,
                    discountPkr = discountPkr,
                    deliveryFeePkr = deliveryFeePkr,
                    totalPkr = totalPkr,
                    advancePercent = advancePercent.toLong(),
                    advanceAmountPkr = advanceAmountPkr,
                    remainingAmountPkr = remainingAmountPkr,
                    paymentMethod = paymentMethod.name,
                    status = initialStatus,
                    idempotencyKey = idempotencyKey,
                    whatsappDispatchStatus = "NOT_CONFIGURED"
                )

            // If owner is placing/testing on their own account and webhook is configured, dispatch now
            if (AuthManager.isVerifiedOwner(auth.currentUser)) {
                val settingsSnap = db.collection("owner_private").document("settings").get().await()
                val settings = settingsSnap.toObject(OwnerPrivateSettings::class.java)
                if (settings != null && settings.whatsappWebhookUrl.isNotBlank() && settings.ownerWhatsappNumber.isNotBlank()) {
                    retryWhatsAppDispatchForOrder(savedOrder, settings)
                }
            }

            Result.success(savedOrder)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelOrderWithinWindow(order: Order, reason: String): Result<Unit> {
        val path = "orders/${order.id}"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "status" to OrderStatus.CANCELLED.name,
                    "cancellationReason" to reason.ifBlank { "Cancelled by customer within allowed window" }.take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun acknowledgeOrderDelivery(orderId: String): Result<Unit> {
        val path = "orders/$orderId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "customerAcknowledged" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitReview(
        itemId: String,
        orderId: String,
        authorName: String,
        rating: Int,
        comment: String,
        photoUri: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val reviewId = "rev_${UUID.randomUUID().toString().take(12)}"
        val path = "reviews/$reviewId"
        return try {
            require(rating in 1..5) { "Rating must be 1 to 5 stars." }
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "authorName" to authorName.take(100),
                "itemId" to itemId,
                "orderId" to orderId,
                "rating" to rating.toLong(),
                "hiddenByOwner" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (comment.isNotBlank()) payload["comment"] = comment.trim().take(1000)
            if (photoUri.isNotBlank()) payload["photoUri"] = photoUri.trim().take(600)
            db.document(path).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitReferralCode(referrerUid: String, code: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val refId = "ref_${UUID.randomUUID().toString().take(12)}"
        val path = "referrals/$refId"
        return try {
            require(referrerUid != uid) { "Self-referral is not allowed." }
            db.document(path).set(
                mapOf(
                    "referrerUserId" to referrerUid,
                    "refereeUserId" to uid,
                    "referralCode" to code.trim().uppercase().take(32),
                    "rewardStatus" to "PENDING",
                    "rewardPoints" to 100L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitRiderInterest(
        applicantName: String,
        phone: String,
        area: String,
        vehicleType: String,
        note: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val appId = "rider_${UUID.randomUUID().toString().take(12)}"
        val path = "rider_applications/$appId"
        return try {
            require(applicantName.trim().length >= 2) { "Applicant name is required." }
            require(phone.trim().length >= 5) { "Valid phone is required." }
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "applicantName" to applicantName.trim().take(100),
                "phone" to phone.trim().take(32),
                "area" to area.trim().take(120),
                "vehicleType" to vehicleType.trim().take(60),
                "status" to "SUBMITTED",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (note.isNotBlank()) payload["note"] = note.trim().take(500)
            db.document(path).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- PRIVATE OWNER MANAGEMENT OPERATIONS ---

    suspend fun seedDefaultCatalogIfEmpty(): Result<Unit> {
        return try {
            requireUserId()
            val catSnap = db.collection("categories").limit(1).get().await()
            if (catSnap.isEmpty) {
                MenuCatalogDefaults.categories.forEach { cat ->
                    db.collection("categories").document(cat.id).set(cat.toCreateMap()).await()
                }
            }
            val menuSnap = db.collection("menu_items").limit(1).get().await()
            if (menuSnap.isEmpty) {
                MenuCatalogDefaults.menuItems.forEach { item ->
                    db.collection("menu_items").document(item.id).set(item.toCreateMap()).await()
                }
            }
            val cfgSnap = db.collection("public_config").document("main").get().await()
            if (!cfgSnap.exists()) {
                db.collection("public_config").document("main")
                    .set(MenuCatalogDefaults.defaultPublicConfig.toWriteMap()).await()
            }
            val couponSnap = db.collection("coupons").limit(1).get().await()
            if (couponSnap.isEmpty) {
                MenuCatalogDefaults.defaultCoupons.forEach { c ->
                    db.collection("coupons").document(c.id).set(
                        mapOf(
                            "code" to c.code,
                            "title" to c.title,
                            "discountType" to c.discountType,
                            "discountValue" to c.discountValue,
                            "minOrderPkr" to c.minOrderPkr,
                            "maxDiscountPkr" to c.maxDiscountPkr,
                            "usageLimit" to c.usageLimit,
                            "usedCount" to c.usedCount,
                            "active" to c.active,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "seedDefaultCatalog")
            Result.failure(e)
        }
    }

    suspend fun ownerUpdatePublicConfig(config: PublicBusinessConfig): Result<Unit> {
        val path = "public_config/main"
        return try {
            requireUserId()
            db.document(path).set(config.toWriteMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun ownerSavePrivateSettings(settings: OwnerPrivateSettings): Result<Unit> {
        val path = "owner_private/settings"
        return try {
            requireUserId()
            val configured = settings.ownerWhatsappNumber.isNotBlank() &&
                settings.whatsappWebhookUrl.startsWith("https://")
            db.document(path).set(
                mapOf(
                    "ownerWhatsappNumber" to settings.ownerWhatsappNumber.trim().take(40),
                    "whatsappWebhookUrl" to settings.whatsappWebhookUrl.trim().take(500),
                    "whatsappConfigured" to configured,
                    "jazzcashAccountTitle" to settings.jazzcashAccountTitle.trim().take(100),
                    "jazzcashAccountNumber" to settings.jazzcashAccountNumber.trim().take(40),
                    "easypaisaAccountTitle" to settings.easypaisaAccountTitle.trim().take(100),
                    "easypaisaAccountNumber" to settings.easypaisaAccountNumber.trim().take(40),
                    "bankIban" to settings.bankIban.trim().take(60),
                    "bankName" to settings.bankName.trim().take(100),
                    "securityPinHash" to settings.securityPinHash.take(128),
                    "recoveryCodeHash" to settings.recoveryCodeHash.take(128),
                    "futureOutletsJson" to settings.futureOutletsJson.take(4000),
                    "futureStaffRolesJson" to settings.futureStaffRolesJson.take(4000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun ownerSaveMenuItem(item: MenuItem, isNew: Boolean): Result<Unit> {
        val id = if (isNew || item.id.isBlank()) "item_${UUID.randomUUID().toString().take(10)}" else item.id
        val path = "menu_items/$id"
        return try {
            requireUserId()
            if (isNew) {
                db.document(path).set(item.toCreateMap()).await()
            } else {
                db.document(path).update(
                    mapOf(
                        "nameEn" to item.nameEn.take(120),
                        "nameUr" to item.nameUr.take(140),
                        "descriptionEn" to item.descriptionEn.take(800),
                        "descriptionUr" to item.descriptionUr.take(800),
                        "categoryId" to item.categoryId,
                        "pricePkr" to item.pricePkr,
                        "originalPricePkr" to item.originalPricePkr,
                        "foodType" to item.foodType,
                        "ingredients" to item.ingredients.take(600),
                        "allergens" to item.allergens.take(400),
                        "available" to item.available,
                        "featured" to item.featured,
                        "popular" to item.popular,
                        "promoBadge" to item.promoBadge.take(60),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun ownerSaveCategory(cat: FoodCategory, isNew: Boolean): Result<Unit> {
        val id = if (isNew || cat.id.isBlank()) "cat_${UUID.randomUUID().toString().take(10)}" else cat.id
        val path = "categories/$id"
        return try {
            requireUserId()
            if (isNew) {
                db.document(path).set(cat.toCreateMap()).await()
            } else {
                db.document(path).update(
                    mapOf(
                        "nameEn" to cat.nameEn.take(80),
                        "nameUr" to cat.nameUr.take(100),
                        "sortOrder" to cat.sortOrder,
                        "visible" to cat.visible,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun ownerDeleteCategory(categoryId: String): Result<Unit> {
        val path = "categories/$categoryId"
        return try {
            requireUserId()
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun ownerBulkAdjustPrices(percentChange: Int): Result<Int> {
        return try {
            requireUserId()
            val snap = db.collection("menu_items").get().await()
            var count = 0
            for (doc in snap.documents) {
                val current = doc.getLong("pricePkr") ?: continue
                val adjusted = ((current * (100 + percentChange)) / 100.0).toLong().coerceAtLeast(10L)
                doc.reference.update(
                    mapOf(
                        "pricePkr" to adjusted,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                count++
            }
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "menu_items")
            Result.failure(e)
        }
    }

    suspend fun ownerUpdateOrder(
        order: Order,
        newStatus: OrderStatus? = null,
        verifyPayment: Boolean? = null,
        rejectionReason: String? = null,
        refundAmountPkr: Long? = null,
        refundStatus: String? = null,
        refundReason: String? = null
    ): Result<Unit> {
        val path = "orders/${order.id}"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (newStatus != null) {
                updates["status"] = newStatus.name
                if (newStatus == OrderStatus.CONFIRMED && order.confirmedAt == null) {
                    updates["confirmedAt"] = FieldValue.serverTimestamp()
                }
            }
            if (verifyPayment != null) updates["paymentVerified"] = verifyPayment
            if (!rejectionReason.isNullOrBlank()) updates["rejectionReason"] = rejectionReason.take(300)
            if (refundAmountPkr != null) updates["refundAmountPkr"] = refundAmountPkr
            if (!refundStatus.isNullOrBlank()) updates["refundStatus"] = refundStatus.take(40)
            if (!refundReason.isNullOrBlank()) updates["refundReason"] = refundReason.take(300)

            db.document(path).update(updates).await()

            // Push customer in-app notification for status change
            if (newStatus != null) {
                val notifId = "notif_${UUID.randomUUID().toString().take(10)}"
                db.collection("users").document(order.userId).collection("notifications").document(notifId)
                    .set(
                        mapOf(
                            "title" to "Order ${order.orderNumber}: ${newStatus.name.replace('_', ' ')}",
                            "body" to when (newStatus) {
                                OrderStatus.CONFIRMED -> "Your order was confirmed by the owner. You have 5 minutes if you need to cancel."
                                OrderStatus.REJECTED -> "Order rejected: ${rejectionReason.orEmpty()}"
                                OrderStatus.PREPARING -> "Your freshly cooked meal is now being prepared."
                                OrderStatus.SELF_PICKUP_READY -> "Ready for self-pickup! Present Order ID ${order.orderNumber}."
                                OrderStatus.COLLECTED, OrderStatus.DELIVERED -> "Completed! You may now confirm receipt and review dishes."
                                else -> "Order status updated to ${newStatus.name.replace('_', ' ')}."
                            },
                            "category" to "ORDER_STATUS",
                            "orderId" to order.id,
                            "readFlag" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun retryWhatsAppDispatchForOrder(
        order: Order,
        settings: OwnerPrivateSettings
    ): Result<String> {
        val path = "orders/${order.id}"
        return try {
            requireUserId()
            if (order.whatsappDispatchStatus == "SENT") {
                return Result.success("SENT (Already delivered — duplicate blocked)")
            }
            val outcome = WhatsAppDispatcher.dispatchOrderToOwnerWebhook(
                order = order,
                ownerWhatsappNumber = settings.ownerWhatsappNumber,
                webhookUrl = settings.whatsappWebhookUrl
            )
            val updates = mutableMapOf<String, Any>(
                "whatsappDispatchStatus" to outcome.status,
                "whatsappAttempts" to (order.whatsappAttempts + 1L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!outcome.errorDetail.isNullOrBlank()) {
                updates["whatsappLastError"] = outcome.errorDetail.take(400)
            }
            db.document(path).update(updates).await()
            Result.success(outcome.status)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun ownerSaveCoupon(coupon: Coupon): Result<Unit> {
        val id = coupon.id.ifBlank { "cpn_${UUID.randomUUID().toString().take(8)}" }
        val path = "coupons/$id"
        return try {
            requireUserId()
            db.document(path).set(
                mapOf(
                    "code" to coupon.code.trim().uppercase().take(32),
                    "title" to coupon.title.trim().take(120),
                    "discountType" to coupon.discountType,
                    "discountValue" to coupon.discountValue,
                    "minOrderPkr" to coupon.minOrderPkr,
                    "maxDiscountPkr" to coupon.maxDiscountPkr,
                    "usageLimit" to coupon.usageLimit,
                    "usedCount" to coupon.usedCount,
                    "active" to coupon.active,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun ownerModerateReview(reviewId: String, hidden: Boolean, reply: String): Result<Unit> {
        val path = "reviews/$reviewId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "hiddenByOwner" to hidden,
                    "ownerReply" to reply.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
