package com.example

import com.example.core.CustomerExportHelper
import com.example.core.DeliveryCalculator
import com.example.core.WhatsAppDispatcher
import com.example.data.model.CartLineItem
import com.example.data.model.CustomerAddress
import com.example.data.model.FavouriteItem
import com.example.data.model.FulfilmentType
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BitemateUnitTest {

    @Test
    fun deliveryFeeBands_matchHyderabadPricingSpec() {
        assertEquals(80, DeliveryCalculator.calculateFeePkr(0.5))
        assertEquals(80, DeliveryCalculator.calculateFeePkr(1.0))
        assertEquals(110, DeliveryCalculator.calculateFeePkr(1.01))
        assertEquals(110, DeliveryCalculator.calculateFeePkr(2.0))
        assertEquals(140, DeliveryCalculator.calculateFeePkr(2.1))
        assertEquals(260, DeliveryCalculator.calculateFeePkr(6.5))
        assertEquals(320, DeliveryCalculator.calculateFeePkr(8.2))
    }

    @Test
    fun deliveryQuote_respectsMaxCoverageRadius() {
        val inside = DeliveryCalculator.quoteDelivery(distanceKm = 8.2, maxDeliveryKm = 15.0)
        assertTrue(inside.withinCoverage)
        assertEquals(320, inside.feePkr)
        assertEquals("8–9 km", inside.bandLabel)

        val outside = DeliveryCalculator.quoteDelivery(distanceKm = 18.5, maxDeliveryKm = 15.0)
        assertFalse(outside.withinCoverage)
    }

    @Test
    fun customerExport_excludesSecretsAndValidatesImport() {
        val profile = UserProfile(
            id = "u1",
            userId = "u1",
            fullName = "Zainab Ali",
            email = "zainab@example.com",
            phoneNumber = "+923001234567",
            boundDeviceId = "secret-device-id",
            loyaltyPoints = 150L,
            membershipTier = "SILVER",
            subscriptionTier = "PREMIUM",
            referralCode = "BM-ZAINAB"
        )
        val addresses = listOf(
            CustomerAddress(
                id = "a1",
                label = "HOME",
                recipientName = "Zainab Ali",
                area = "Latifabad Unit No. 8",
                houseNumber = "House 42-B",
                street = "Main Road",
                landmark = "Near Park",
                distanceKm = 0.8
            )
        )
        val favs = listOf(FavouriteItem(id = "item_1", itemId = "item_1", itemName = "Sindhi Mutton Biryani"))
        val orders = listOf(
            Order(
                id = "ord_1",
                orderNumber = "BM-123456",
                fulfilmentType = FulfilmentType.DELIVERY.name,
                totalPkr = 980L,
                status = OrderStatus.DELIVERED.name,
                items = listOf(CartLineItem("item_1", "Sindhi Mutton Biryani", "", 900L, 1L))
            )
        )

        val json = CustomerExportHelper.exportToJson(profile, addresses, favs, orders)
        assertFalse(json.contains("secret-device-id"))
        assertFalse(json.contains("password"))
        assertFalse(json.contains("token"))

        val imported = CustomerExportHelper.parseValidatedImport(json)
        assertTrue(imported.isSuccess)
        val data = imported.getOrThrow()
        assertEquals("Zainab Ali", data.fullName)
        assertEquals(1, data.addresses.size)
        assertEquals("Latifabad Unit No. 8", data.addresses.first().area)
        assertEquals(1, data.favouriteItemIds.size)

        val invalid = CustomerExportHelper.parseValidatedImport("""{"app":"OTHER"}""")
        assertTrue(invalid.isFailure)
    }

    @Test
    fun whatsappOrderSummary_formatsTruthfulAdvanceAndRiderFeeNote() {
        val order = Order(
            id = "ord_abc",
            orderNumber = "BM-778899",
            userId = "u1",
            customerName = "Bilal Ahmed",
            customerPhone = "+923112223344",
            fulfilmentType = FulfilmentType.DELIVERY.name,
            deliveryAddressText = "House 12, Latifabad Unit No. 8, Hyderabad",
            items = listOf(CartLineItem("item_1", "Chicken Tikka Biryani", "", 550L, 2L)),
            subtotalPkr = 1100L,
            deliveryFeePkr = 80L,
            totalPkr = 1180L,
            advancePercent = 70L,
            advanceAmountPkr = 826L,
            remainingAmountPkr = 354L,
            remainingPaymentMethod = "Cash to Rider",
            paymentMethod = PaymentMethod.EASYPAISA_TRANSFER.name,
            paymentReference = "EP-998877",
            paymentVerified = false,
            status = OrderStatus.PAYMENT_SUBMITTED.name
        )

        val summary = WhatsAppDispatcher.formatOrderSummaryForOwner(order, phoneVerified = false)
        assertTrue(summary.contains("BM-778899"))
        assertTrue(summary.contains("2x Chicken Tikka Biryani"))
        assertTrue(summary.contains("Delivery Fee (100% to Rider): Rs. 80"))
        assertTrue(summary.contains("Advance (70%): Rs. 826 [Awaiting Verification]"))
        assertTrue(summary.contains("Ref: EP-998877"))
        assertTrue(summary.contains("Requires Owner Confirmation"))
    }
}
