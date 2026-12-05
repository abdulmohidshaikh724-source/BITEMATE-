package com.example.data.repository

import android.util.Log
import com.example.core.DeliveryCalculator
import com.example.data.model.MenuItem
import com.example.data.model.Order
import com.example.data.model.PublicBusinessConfig
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class AiDraftCartSuggestion(
    val cartName: String,
    val items: List<Pair<String, Int>>, // itemId to qty
    val note: String
)

class AiFoodAssistantRepository {

    companion object {
        private const val TAG = "AiFoodAssistantRepo"
        private const val PRIMARY_MODEL = "gemini-4-hydrogen"
        private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L

        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable", "overloaded", "high demand", "resource exhausted",
            "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
        )
    }

    private fun buildSystemPrompt(
        menuItems: List<MenuItem>,
        config: PublicBusinessConfig,
        favouriteIds: Set<String>,
        recentOrders: List<Order>
    ): String {
        val menuLines = menuItems.joinToString("\n") { item ->
            val avail = if (item.available) "Available" else "SOLD OUT"
            val favMark = if (item.id in favouriteIds) " [Customer Favourite]" else ""
            "- ID:${item.id} | ${item.nameEn} (${item.nameUr}) | Rs.${item.pricePkr} | Type:${item.foodType} | $avail$favMark | Ingredients: ${item.ingredients} | Allergens: ${item.allergens}"
        }
        val orderLines = recentOrders.take(3).joinToString("\n") { ord ->
            "- Order ${ord.orderNumber}: ${ord.status}, Total Rs.${ord.totalPkr}, Advance Rs.${ord.advanceAmountPkr}, Remaining Rs.${ord.remainingAmountPkr}, Items: ${ord.items.joinToString { "${it.quantity}x ${it.nameEn}" }}"
        }

        return """
            You are BITEMATE's helpful AI Food Assistant for an owner-operated kitchen in ${config.outletAddress}.
            Tagline: "${config.tagline}".
            Ordering currently: ${if (config.orderingOpen) "OPEN" else "CLOSED (${config.closureNotice})"}.
            Hours: ${config.weeklyHoursJson}
            Delivery fee rules: Up to 1 km Rs.${config.baseFeeUnder1Km}; each extra km or part thereof +Rs.${config.extraKmStepFee}; max coverage ${config.maxDeliveryKm} km. Rider keeps 100% of delivery fee in cash.
            Payment policy: Minimum 70% advance payment (or 100%). No full cash-on-delivery. All prices include applicable taxes.
            Cancellation policy: 5-minute in-app cancellation window after owner confirmation.

            STRICT GROUNDING RULES:
            1. NEVER invent menu items, prices, ingredients, discounts, availability, delivery coverage, or business details.
            2. Use ONLY the live BITEMATE menu listed below. If an item is SOLD OUT, explicitly state it is sold out.
            3. You CANNOT place, confirm, or pay for orders automatically. You can only advise, explain order status, calculate estimates, and help prepare a draft cart for the customer to review and submit.

            LIVE BITEMATE MENU:
            $menuLines

            CUSTOMER RECENT ORDERS:
            ${orderLines.ifBlank { "No recent orders." }}

            FAQ REFERENCE:
            ${config.faqText}
        """.trimIndent()
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamChatReply(
        userMessage: String,
        history: List<Content>,
        menuItems: List<MenuItem>,
        config: PublicBusinessConfig,
        favouriteIds: Set<String>,
        recentOrders: List<Order>,
        onChunk: (String) -> Unit
    ): String {
        val sysPrompt = buildSystemPrompt(menuItems, config, favouriteIds, recentOrders)
        val primary by lazy {
            Firebase.ai.generativeModel(
                modelName = PRIMARY_MODEL,
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
                },
                systemInstruction = content { text(sysPrompt) }
            )
        }
        val fallback by lazy {
            Firebase.ai.generativeModel(
                modelName = FALLBACK_MODEL,
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                },
                systemInstruction = content { text(sysPrompt) }
            )
        }

        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    private val draftCartSchema = Schema.obj(
        properties = mapOf(
            "cartName" to Schema.string(description = "Short descriptive name for the draft cart"),
            "note" to Schema.string(description = "Brief explanation of totals, delivery/payment breakdown, and choices"),
            "items" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "itemId" to Schema.string(description = "Exact ID from the LIVE BITEMATE MENU"),
                        "quantity" to Schema.integer(description = "Quantity >= 1")
                    )
                ),
                description = "Available menu items matching customer budget and taste"
            )
        )
    )

    suspend fun generateDraftCart(
        userRequest: String,
        menuItems: List<MenuItem>,
        config: PublicBusinessConfig,
        favouriteIds: Set<String>,
        recentOrders: List<Order>,
        estimatedDistanceKm: Double
    ): AiDraftCartSuggestion {
        val availableItems = menuItems.filter { it.available }
        val sysPrompt = buildSystemPrompt(availableItems, config, favouriteIds, recentOrders)
        val feeQuote = DeliveryCalculator.quoteDelivery(
            estimatedDistanceKm,
            config.maxDeliveryKm,
            config.baseFeeUnder1Km.toInt(),
            config.extraKmStepFee.toInt()
        )

        val promptText = """
            Prepare a draft cart using ONLY exact item IDs from the available menu above for this request:
            "$userRequest"
            For delivery breakdown context: estimated distance is ${feeQuote.distanceKm} km (Delivery Fee Rs.${feeQuote.feePkr}).
            Return JSON strictly matching the schema. Do not include sold-out items.
        """.trimIndent()

        fun buildJsonModel(modelName: String, level: ThinkingLevel) =
            Firebase.ai.generativeModel(
                modelName = modelName,
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                    responseSchema = draftCartSchema
                    maxOutputTokens = 4096
                    thinkingConfig = thinkingConfig { thinkingLevel = level }
                },
                systemInstruction = content { text(sysPrompt) }
            )

        val primary by lazy { buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
        val fallback by lazy { buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

        val jsonStr = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptText).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        val json = JSONObject(jsonStr)
        val cartName = json.optString("cartName", "AI Suggested Cart").take(45)
        val note = json.optString("note", "")
        val arr = json.optJSONArray("items")
        val validIds = availableItems.map { it.id }.toSet()
        val parsedItems = mutableListOf<Pair<String, Int>>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("itemId")
                val qty = obj.optInt("quantity", 1).coerceIn(1, 20)
                if (id in validIds) {
                    parsedItems.add(id to qty)
                }
            }
        }
        return AiDraftCartSuggestion(cartName = cartName, items = parsedItems, note = note)
    }
}
