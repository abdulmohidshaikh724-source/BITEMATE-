package com.example.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.model.Order
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class WhatsAppDispatchOutcome(
    val status: String, // SENT, FAILED, NOT_CONFIGURED
    val errorDetail: String? = null
)

object WhatsAppDispatcher {
    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    fun formatOrderSummaryForOwner(order: Order, phoneVerified: Boolean = false): String {
        val dateText = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
            .format(order.createdAt?.toDate() ?: Date())
        val itemsBlock = order.items.joinToString("\n") { item ->
            val notePart = if (item.specialInstructions.isNotBlank()) " (${item.specialInstructions})" else ""
            "• ${item.quantity}x ${item.nameEn} @ Rs.${item.unitPricePkr} = Rs.${item.lineTotalPkr}$notePart"
        }
        val phoneBadge = if (phoneVerified) "Verified" else "Unverified"
        val addressBlock = if (order.fulfilmentType == "SELF_PICKUP") {
            "Self-Pickup at BITEMATE Latifabad Unit No. 8"
        } else {
            order.deliveryAddressText.ifBlank { order.deliveryArea }
        }
        val proofNote = buildString {
            if (order.paymentReference.isNotBlank()) append("Ref: ${order.paymentReference}")
            if (order.paymentProofUri.isNotBlank()) {
                if (isNotEmpty()) append(" | ")
                append("Receipt uploaded in Owner Dashboard")
            }
            if (isEmpty()) append("Not provided")
        }

        return buildString {
            appendLine("🍽️ *NEW BITEMATE ORDER*")
            appendLine("Order ID: *${order.orderNumber}*")
            appendLine("Time: $dateText")
            appendLine("Customer: ${order.customerName}")
            appendLine("Phone: ${order.customerPhone} ($phoneBadge)")
            appendLine("Fulfilment: ${order.fulfilmentType}")
            appendLine("Address: $addressBlock")
            appendLine("")
            appendLine("*Items:*")
            appendLine(itemsBlock)
            appendLine("")
            appendLine("Subtotal (incl. taxes): Rs. ${order.subtotalPkr}")
            if (order.discountPkr > 0) {
                appendLine("Discount (${order.couponCode}): -Rs. ${order.discountPkr}")
            }
            appendLine("Delivery Fee (100% to Rider): Rs. ${order.deliveryFeePkr}")
            appendLine("*Total: Rs. ${order.totalPkr}*")
            appendLine("Advance (${order.advancePercent}%): Rs. ${order.advanceAmountPkr} [${if (order.paymentVerified) "Verified" else "Awaiting Verification"}]")
            appendLine("Remaining Balance: Rs. ${order.remainingAmountPkr} (${order.remainingPaymentMethod})")
            appendLine("Payment Method: ${order.paymentMethod}")
            appendLine("Payment Proof: $proofNote")
            if (order.customerInstructions.isNotBlank()) {
                appendLine("Customer Instructions: ${order.customerInstructions}")
            }
            appendLine("Status: ${order.status} (Requires Owner Confirmation)")
        }
    }

    /**
     * Dispatches an idempotent order notification to the owner's configured WhatsApp Business webhook.
     * Never fabricates success when unconfigured.
     */
    suspend fun dispatchOrderToOwnerWebhook(
        order: Order,
        ownerWhatsappNumber: String,
        webhookUrl: String
    ): WhatsAppDispatchOutcome = withContext(Dispatchers.IO) {
        if (webhookUrl.isBlank() || ownerWhatsappNumber.isBlank()) {
            return@withContext WhatsAppDispatchOutcome(
                status = "NOT_CONFIGURED",
                errorDetail = "Owner WhatsApp number or WhatsApp Business API webhook URL is not configured."
            )
        }
        if (!webhookUrl.startsWith("https://")) {
            return@withContext WhatsAppDispatchOutcome(
                status = "FAILED",
                errorDetail = "WhatsApp Business webhook URL must use HTTPS."
            )
        }

        return@withContext try {
            val payload = JSONObject().apply {
                put("idempotencyKey", order.idempotencyKey)
                put("orderNumber", order.orderNumber)
                put("ownerWhatsappNumber", ownerWhatsappNumber)
                put("customerName", order.customerName)
                put("customerPhone", order.customerPhone)
                put("fulfilmentType", order.fulfilmentType)
                put("deliveryAddressText", order.deliveryAddressText)
                put("subtotalPkr", order.subtotalPkr)
                put("deliveryFeePkr", order.deliveryFeePkr)
                put("totalPkr", order.totalPkr)
                put("advancePercent", order.advancePercent)
                put("advanceAmountPkr", order.advanceAmountPkr)
                put("remainingAmountPkr", order.remainingAmountPkr)
                put("paymentMethod", order.paymentMethod)
                put("paymentReference", order.paymentReference)
                put("customerInstructions", order.customerInstructions)
                put("formattedMessage", formatOrderSummaryForOwner(order))
                put("items", JSONArray().apply {
                    order.items.forEach { item ->
                        put(JSONObject().apply {
                            put("name", item.nameEn)
                            put("qty", item.quantity)
                            put("unitPricePkr", item.unitPricePkr)
                            put("lineTotalPkr", item.lineTotalPkr)
                        })
                    }
                })
            }

            val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url(webhookUrl.trim())
                .addHeader("Idempotency-Key", order.idempotencyKey)
                .post(body)
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    WhatsAppDispatchOutcome(status = "SENT")
                } else {
                    WhatsAppDispatchOutcome(
                        status = "FAILED",
                        errorDetail = "Webhook HTTP ${response.code}: ${response.message}"
                    )
                }
            }
        } catch (e: Exception) {
            WhatsAppDispatchOutcome(
                status = "FAILED",
                errorDetail = e.localizedMessage ?: "Network error while dispatching to WhatsApp webhook."
            )
        }
    }

    fun openWhatsAppUrlIntent(phoneRaw: String, message: String): Intent? {
        val digits = phoneRaw.filter { it.isDigit() }
        if (digits.length < 7) return null
        val encoded = Uri.encode(message)
        return Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits?text=$encoded"))
    }

    fun openDialerIntent(phoneRaw: String): Intent? {
        val cleaned = phoneRaw.trim()
        if (cleaned.isBlank()) return null
        return Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned"))
    }

    fun openExternalUrlIntent(url: String): Intent? {
        val trimmed = url.trim()
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) return null
        return Intent(Intent.ACTION_VIEW, Uri.parse(trimmed))
    }

    fun launchSafe(context: Context, intent: Intent?): Boolean {
        if (intent == null) return false
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
