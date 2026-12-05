package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

enum class FoodType { VEG, NON_VEG, BEVERAGE, DESSERT }
enum class AddressLabel { HOME, WORK, FAMILY, OTHER }
enum class SubscriptionTier { BASIC, PREMIUM, VIP }
enum class MembershipTier { BRONZE, SILVER, GOLD, PLATINUM }
enum class FulfilmentType { DELIVERY, SELF_PICKUP }
enum class PaymentMethod { JAZZCASH_TRANSFER, EASYPAISA_TRANSFER, BANK_TRANSFER, GATEWAY_PENDING }
enum class OrderStatus {
    PAYMENT_SUBMITTED,
    PAYMENT_VERIFIED,
    AWAITING_OWNER_CONFIRMATION,
    CONFIRMED,
    PREPARING,
    READY,
    RIDER_ASSIGNMENT_PENDING,
    RIDER_ASSIGNED,
    RIDER_ACCEPTED,
    RIDER_PICKED_UP,
    OUT_FOR_DELIVERY,
    ARRIVED,
    DELIVERED,
    SELF_PICKUP_READY,
    COLLECTED,
    CANCELLED,
    REJECTED,
    FAILED
}

inline fun <reified T : Enum<T>> safeEnumValue(raw: String?, default: T): T {
    if (raw.isNullOrBlank()) return default
    return enumValues<T>().firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: default
}

@Keep
@IgnoreExtraProperties
data class PublicBusinessConfig(
    @DocumentId val id: String = "",
    val docType: String = "main",
    val brandName: String = "BITEMATE",
    val tagline: String = "Freshly Made. Happily Delivered.",
    val representativeName: String = "BITEMATE Management",
    val publicPhone: String = "",
    val publicWhatsapp: String = "",
    val publicEmail: String = "",
    val outletAddress: String = "Latifabad Unit No. 8, Hyderabad, Sindh, Pakistan",
    val mapUrl: String = "https://maps.google.com/?q=Latifabad+Unit+8+Hyderabad+Pakistan",
    val aboutStory: String = "",
    val mission: String = "",
    val howOrderingWorks: String = "",
    val serviceAreaSummary: String = "",
    val pickupInfo: String = "",
    val websiteUrl: String = "",
    val socialLinks: String = "",
    val orderingOpen: Boolean = true,
    val closureNotice: String = "",
    val nextOpeningText: String = "",
    val weeklyHoursJson: String = "",
    val holidaysNotice: String = "",
    val baseLat: Double = 25.3792,
    val baseLng: Double = 68.3683,
    val maxDeliveryKm: Double = 15.0,
    val baseFeeUnder1Km: Long = 80L,
    val extraKmStepFee: Long = 30L,
    val coverageAreas: List<String> = emptyList(),
    val riderApplicationEnabled: Boolean = true,
    val deviceBindingEnforced: Boolean = false,
    val freeCartLimit: Long = 5L,
    val freeAddressLimit: Long = 3L,
    val pointsPer100Pkr: Long = 2L,
    val pointValuePkr: Double = 1.0,
    val termsText: String = "",
    val privacyText: String = "",
    val faqText: String = "",
    val plansSummary: String = "",
    val updatedAt: Timestamp? = null
) {
    fun toWriteMap(): Map<String, Any> {
        val raw: Map<String, Any?> = mapOf(
            "docType" to docType,
            "brandName" to brandName,
            "tagline" to tagline,
            "representativeName" to representativeName,
            "publicPhone" to publicPhone,
            "publicWhatsapp" to publicWhatsapp,
            "publicEmail" to publicEmail,
            "outletAddress" to outletAddress,
            "mapUrl" to mapUrl,
            "aboutStory" to aboutStory,
            "mission" to mission,
            "howOrderingWorks" to howOrderingWorks,
            "serviceAreaSummary" to serviceAreaSummary,
            "pickupInfo" to pickupInfo,
            "websiteUrl" to websiteUrl,
            "socialLinks" to socialLinks,
            "orderingOpen" to orderingOpen,
            "closureNotice" to closureNotice,
            "nextOpeningText" to nextOpeningText,
            "weeklyHoursJson" to weeklyHoursJson,
            "holidaysNotice" to holidaysNotice,
            "baseLat" to baseLat,
            "baseLng" to baseLng,
            "maxDeliveryKm" to maxDeliveryKm,
            "baseFeeUnder1Km" to baseFeeUnder1Km,
            "extraKmStepFee" to extraKmStepFee,
            "coverageAreas" to coverageAreas,
            "riderApplicationEnabled" to riderApplicationEnabled,
            "deviceBindingEnforced" to deviceBindingEnforced,
            "freeCartLimit" to freeCartLimit,
            "freeAddressLimit" to freeAddressLimit,
            "pointsPer100Pkr" to pointsPer100Pkr,
            "pointValuePkr" to pointValuePkr,
            "termsText" to termsText,
            "privacyText" to privacyText,
            "faqText" to faqText,
            "plansSummary" to plansSummary,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class FoodCategory(
    @DocumentId val id: String = "",
    val nameEn: String = "",
    val nameUr: String = "",
    val iconKey: String = "restaurant",
    val sortOrder: Long = 0L,
    val visible: Boolean = true,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val raw: Map<String, Any?> = mapOf(
            "nameEn" to nameEn,
            "nameUr" to nameUr,
            "iconKey" to iconKey,
            "sortOrder" to sortOrder,
            "visible" to visible,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class MenuItem(
    @DocumentId val id: String = "",
    val nameEn: String = "",
    val nameUr: String = "",
    val descriptionEn: String = "",
    val descriptionUr: String = "",
    val categoryId: String = "",
    val pricePkr: Long = 0L,
    val originalPricePkr: Long = 0L,
    val foodType: String = FoodType.NON_VEG.name,
    val ingredients: String = "",
    val allergens: String = "",
    val keywords: List<String> = emptyList(),
    val customOptions: List<String> = emptyList(),
    val imageKey: String = "biryani",
    val imageUrl: String = "",
    val available: Boolean = true,
    val featured: Boolean = false,
    val popular: Boolean = false,
    val promoBadge: String = "",
    val popularityScore: Long = 0L,
    val ratingAvg: Double = 4.7,
    val ratingCount: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val raw: Map<String, Any?> = mapOf(
            "nameEn" to nameEn,
            "nameUr" to nameUr,
            "descriptionEn" to descriptionEn,
            "descriptionUr" to descriptionUr,
            "categoryId" to categoryId,
            "pricePkr" to pricePkr,
            "originalPricePkr" to originalPricePkr,
            "foodType" to foodType,
            "ingredients" to ingredients,
            "allergens" to allergens,
            "keywords" to keywords.take(20),
            "customOptions" to customOptions.take(20),
            "imageKey" to imageKey,
            "imageUrl" to imageUrl,
            "available" to available,
            "featured" to featured,
            "popular" to popular,
            "promoBadge" to promoBadge,
            "popularityScore" to popularityScore,
            "ratingAvg" to ratingAvg,
            "ratingCount" to ratingCount,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class CartLineItem(
    val itemId: String = "",
    val nameEn: String = "",
    val nameUr: String = "",
    val unitPricePkr: Long = 0L,
    val quantity: Long = 1L,
    val selectedOption: String = "",
    val specialInstructions: String = ""
) {
    val lineTotalPkr: Long get() = unitPricePkr * quantity

    fun toMap(): Map<String, Any> = mapOf(
        "itemId" to itemId,
        "nameEn" to nameEn,
        "nameUr" to nameUr,
        "unitPricePkr" to unitPricePkr,
        "quantity" to quantity,
        "selectedOption" to selectedOption,
        "specialInstructions" to specialInstructions
    )
}

@Keep
@IgnoreExtraProperties
data class SavedCart(
    @DocumentId val id: String = "",
    val name: String = "My Cart",
    val items: List<CartLineItem> = emptyList(),
    val specialInstructions: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "name" to name.take(60),
        "items" to items.take(50).map { it.toMap() },
        "specialInstructions" to specialInstructions.take(500),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val phoneVerified: Boolean = false,
    val avatarKey: String = "avatar_chef",
    val photoUri: String = "",
    val boundDeviceId: String = "",
    val subscriptionTier: String = SubscriptionTier.BASIC.name,
    val loyaltyPoints: Long = 0L,
    val membershipTier: String = MembershipTier.BRONZE.name,
    val referralCode: String = "",
    val referredByCode: String = "",
    val notifyOrders: Boolean = true,
    val notifyOffers: Boolean = true,
    val notifyRewards: Boolean = true,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CustomerAddress(
    @DocumentId val id: String = "",
    val label: String = AddressLabel.HOME.name,
    val recipientName: String = "",
    val recipientPhone: String = "",
    val area: String = "Latifabad Unit No. 8",
    val houseNumber: String = "",
    val street: String = "",
    val landmark: String = "",
    val instructions: String = "",
    val latitude: Double = 25.3792,
    val longitude: Double = 68.3683,
    val distanceKm: Double = 0.8,
    val defaultAddress: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun formattedAddress(): String = listOfNotNull(
        houseNumber.takeIf { it.isNotBlank() },
        street.takeIf { it.isNotBlank() },
        area.takeIf { it.isNotBlank() },
        landmark.takeIf { it.isNotBlank() }?.let { "Near $it" },
        "Hyderabad"
    ).joinToString(", ")

    fun toCreateMap(): Map<String, Any> = mapOf(
        "label" to label,
        "recipientName" to recipientName.take(100),
        "recipientPhone" to recipientPhone.take(32),
        "area" to area.take(120),
        "houseNumber" to houseNumber.take(80),
        "street" to street.take(120),
        "landmark" to landmark.take(160),
        "instructions" to instructions.take(300),
        "latitude" to latitude,
        "longitude" to longitude,
        "distanceKm" to distanceKm,
        "defaultAddress" to defaultAddress,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class FavouriteItem(
    @DocumentId val id: String = "",
    val itemId: String = "",
    val itemName: String = "",
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CustomerNotification(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "ORDER_STATUS",
    val orderId: String = "",
    val readFlag: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Order(
    @DocumentId val id: String = "",
    val orderNumber: String = "",
    val userId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val customerEmail: String = "",
    val fulfilmentType: String = FulfilmentType.DELIVERY.name,
    val deliveryAddressText: String = "",
    val deliveryArea: String = "",
    val distanceKm: Double = 0.0,
    val items: List<CartLineItem> = emptyList(),
    val subtotalPkr: Long = 0L,
    val discountPkr: Long = 0L,
    val couponCode: String = "",
    val deliveryFeePkr: Long = 0L,
    val totalPkr: Long = 0L,
    val advancePercent: Long = 70L,
    val advanceAmountPkr: Long = 0L,
    val remainingAmountPkr: Long = 0L,
    val remainingPaymentMethod: String = "Cash to Rider",
    val paymentMethod: String = PaymentMethod.JAZZCASH_TRANSFER.name,
    val paymentReference: String = "",
    val paymentProofUri: String = "",
    val paymentVerified: Boolean = false,
    val status: String = OrderStatus.AWAITING_OWNER_CONFIRMATION.name,
    val customerInstructions: String = "",
    val cancellationReason: String = "",
    val rejectionReason: String = "",
    val refundAmountPkr: Long = 0L,
    val refundStatus: String = "NONE",
    val refundReason: String = "",
    val customerAcknowledged: Boolean = false,
    val idempotencyKey: String = "",
    val whatsappDispatchStatus: String = "PENDING",
    val whatsappAttempts: Long = 0L,
    val whatsappLastError: String = "",
    val confirmedAt: Timestamp? = null,
    // Future BITEMATE Rider integration fields (nullable; unused in Phase 1 UI)
    val riderAssignmentId: String? = null,
    val riderStatus: String? = null,
    val pickupTimestamp: Timestamp? = null,
    val locationReference: String? = null,
    val deliveryProofReference: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Coupon(
    @DocumentId val id: String = "",
    val code: String = "",
    val title: String = "",
    val discountType: String = "PERCENTAGE",
    val discountValue: Long = 10L,
    val minOrderPkr: Long = 500L,
    val maxDiscountPkr: Long = 500L,
    val usageLimit: Long = 100L,
    val usedCount: Long = 0L,
    val active: Boolean = true,
    val applicableCategoryId: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ItemReview(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val itemId: String = "",
    val orderId: String = "",
    val rating: Long = 5L,
    val comment: String = "",
    val photoUri: String = "",
    val hiddenByOwner: Boolean = false,
    val ownerReply: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReferralRecord(
    @DocumentId val id: String = "",
    val referrerUserId: String = "",
    val refereeUserId: String = "",
    val referralCode: String = "",
    val rewardStatus: String = "PENDING",
    val rewardPoints: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RiderInterest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val applicantName: String = "",
    val phone: String = "",
    val area: String = "",
    val vehicleType: String = "Motorcycle",
    val note: String = "",
    val status: String = "SUBMITTED",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OwnerPrivateSettings(
    @DocumentId val id: String = "",
    val ownerWhatsappNumber: String = "",
    val whatsappWebhookUrl: String = "",
    val whatsappConfigured: Boolean = false,
    val jazzcashAccountTitle: String = "",
    val jazzcashAccountNumber: String = "",
    val easypaisaAccountTitle: String = "",
    val easypaisaAccountNumber: String = "",
    val bankIban: String = "",
    val bankName: String = "",
    val securityPinHash: String = "",
    val recoveryCodeHash: String = "",
    val futureOutletsJson: String = "[{\"id\":\"hyd-lu8\",\"name\":\"Latifabad Unit No. 8 (HQ)\",\"active\":true}]",
    val futureStaffRolesJson: String = "[\"SUPER_ADMIN\",\"KITCHEN_SUPERVISOR\",\"ORDER_VERIFIER\"]",
    val updatedAt: Timestamp? = null
)
