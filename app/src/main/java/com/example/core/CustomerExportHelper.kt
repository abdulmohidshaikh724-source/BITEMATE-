package com.example.core

import com.example.data.model.CustomerAddress
import com.example.data.model.FavouriteItem
import com.example.data.model.Order
import com.example.data.model.UserProfile
import org.json.JSONArray
import org.json.JSONObject

data class ImportedCustomerData(
    val fullName: String?,
    val addresses: List<CustomerAddress>,
    val favouriteItemIds: List<Pair<String, String>>
)

object CustomerExportHelper {
    /**
     * Exports eligible customer data ONLY (profile summary, addresses, favourites, order history).
     * Never includes passwords, tokens, payment secrets, or identity credentials.
     */
    fun exportToJson(
        profile: UserProfile?,
        addresses: List<CustomerAddress>,
        favourites: List<FavouriteItem>,
        orders: List<Order>
    ): String {
        val root = JSONObject()
        root.put("schemaVersion", 1)
        root.put("app", "BITEMATE")
        root.put("exportedAtMillis", System.currentTimeMillis())

        if (profile != null) {
            root.put("profile", JSONObject().apply {
                put("fullName", profile.fullName)
                put("subscriptionTier", profile.subscriptionTier)
                put("membershipTier", profile.membershipTier)
                put("loyaltyPoints", profile.loyaltyPoints)
                put("referralCode", profile.referralCode)
            })
        }

        root.put("addresses", JSONArray().apply {
            addresses.forEach { addr ->
                put(JSONObject().apply {
                    put("label", addr.label)
                    put("recipientName", addr.recipientName)
                    put("area", addr.area)
                    put("houseNumber", addr.houseNumber)
                    put("street", addr.street)
                    put("landmark", addr.landmark)
                    put("instructions", addr.instructions)
                    put("distanceKm", addr.distanceKm)
                })
            }
        })

        root.put("favourites", JSONArray().apply {
            favourites.forEach { fav ->
                put(JSONObject().apply {
                    put("itemId", fav.itemId)
                    put("itemName", fav.itemName)
                })
            }
        })

        root.put("orderHistory", JSONArray().apply {
            orders.forEach { ord ->
                put(JSONObject().apply {
                    put("orderNumber", ord.orderNumber)
                    put("fulfilmentType", ord.fulfilmentType)
                    put("totalPkr", ord.totalPkr)
                    put("status", ord.status)
                    put("items", JSONArray().apply {
                        ord.items.forEach { item ->
                            put(JSONObject().apply {
                                put("nameEn", item.nameEn)
                                put("quantity", item.quantity)
                                put("unitPricePkr", item.unitPricePkr)
                            })
                        }
                    })
                })
            }
        })

        return root.toString(2)
    }

    /**
     * Validates and parses eligible imported data without bypassing phone/account verification or device binding.
     */
    fun parseValidatedImport(jsonText: String): Result<ImportedCustomerData> {
        return try {
            val root = JSONObject(jsonText)
            require(root.optString("app") == "BITEMATE") { "Invalid BITEMATE export file." }
            val profileObj = root.optJSONObject("profile")
            val fullName = profileObj?.optString("fullName")?.takeIf { it.isNotBlank() && it.length <= 100 }

            val addresses = mutableListOf<CustomerAddress>()
            val addrArr = root.optJSONArray("addresses") ?: JSONArray()
            for (i in 0 until addrArr.length().coerceAtMost(20)) {
                val obj = addrArr.getJSONObject(i)
                val label = obj.optString("label", "OTHER").let {
                    if (it in listOf("HOME", "WORK", "FAMILY", "OTHER")) it else "OTHER"
                }
                val area = obj.optString("area").trim().take(120)
                val house = obj.optString("houseNumber").trim().take(80)
                if (area.isNotBlank() && house.isNotBlank()) {
                    addresses.add(
                        CustomerAddress(
                            label = label,
                            recipientName = obj.optString("recipientName").take(100),
                            area = area,
                            houseNumber = house,
                            street = obj.optString("street").take(120),
                            landmark = obj.optString("landmark").take(160),
                            instructions = obj.optString("instructions").take(300),
                            distanceKm = obj.optDouble("distanceKm", 2.0).coerceIn(0.1, 100.0)
                        )
                    )
                }
            }

            val favs = mutableListOf<Pair<String, String>>()
            val favArr = root.optJSONArray("favourites") ?: JSONArray()
            for (i in 0 until favArr.length().coerceAtMost(100)) {
                val obj = favArr.getJSONObject(i)
                val id = obj.optString("itemId").trim()
                val name = obj.optString("itemName").trim()
                if (id.isNotBlank() && name.isNotBlank()) {
                    favs.add(id to name)
                }
            }

            Result.success(ImportedCustomerData(fullName, addresses, favs))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
