package com.example.core

import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class DeliveryFeeQuote(
    val distanceKm: Double,
    val withinCoverage: Boolean,
    val feePkr: Int,
    val bandLabel: String
)

object DeliveryCalculator {
    const val DEFAULT_BASE_LAT = 25.3792
    const val DEFAULT_BASE_LNG = 68.3683
    const val DEFAULT_MAX_KM = 15.0
    const val DEFAULT_BASE_FEE_UNDER_1_KM = 80
    const val DEFAULT_EXTRA_KM_STEP_FEE = 30

    /**
     * Exact BITEMATE Hyderabad delivery fee bands:
     * - <= 1.0 km: Rs. 80
     * - > 1 km up to 2 km: Rs. 110
     * - > 2 km up to 3 km: Rs. 140
     * - ...
     * - Each additional km or part thereof: + Rs. 30
     */
    fun calculateFeePkr(
        distanceKm: Double,
        baseFeeUnder1Km: Int = DEFAULT_BASE_FEE_UNDER_1_KM,
        extraKmStepFee: Int = DEFAULT_EXTRA_KM_STEP_FEE
    ): Int {
        if (distanceKm <= 0.0) return baseFeeUnder1Km
        if (distanceKm <= 1.0) return baseFeeUnder1Km
        val extraBands = ceil(distanceKm - 1.0).toInt().coerceAtLeast(1)
        return baseFeeUnder1Km + (extraBands * extraKmStepFee)
    }

    fun quoteDelivery(
        distanceKm: Double,
        maxDeliveryKm: Double = DEFAULT_MAX_KM,
        baseFeeUnder1Km: Int = DEFAULT_BASE_FEE_UNDER_1_KM,
        extraKmStepFee: Int = DEFAULT_EXTRA_KM_STEP_FEE
    ): DeliveryFeeQuote {
        val safeDistance = distanceKm.coerceAtLeast(0.1)
        val within = safeDistance <= maxDeliveryKm
        val fee = calculateFeePkr(safeDistance, baseFeeUnder1Km, extraKmStepFee)
        val upperBand = if (safeDistance <= 1.0) 1 else ceil(safeDistance).toInt()
        val label = if (upperBand <= 1) "Up to 1 km" else "${upperBand - 1}–$upperBand km"
        return DeliveryFeeQuote(
            distanceKm = safeDistance,
            withinCoverage = within,
            feePkr = fee,
            bandLabel = label
        )
    }

    fun haversineKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val earthRadiusKm = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return (earthRadiusKm * c).let { (it * 100).toInt() / 100.0 }
    }

    fun estimateDistanceForHyderabadArea(area: String): Double {
        val lower = area.lowercase()
        return when {
            "unit no. 8" in lower || "unit 8" in lower || "unit no 8" in lower -> 0.8
            "unit no. 7" in lower || "unit 7" in lower || "unit no. 6" in lower || "unit 6" in lower -> 1.4
            "unit no. 5" in lower || "unit no. 9" in lower || "unit no. 10" in lower -> 2.0
            "unit no. 2" in lower || "unit no. 11" in lower || "unit no. 12" in lower -> 2.8
            "autobahn" in lower || "saddar" in lower -> 3.6
            "qasimabad" in lower || "wahdat" in lower -> 5.4
            "hirabad" in lower || "pretamabad" in lower || "tilak" in lower -> 4.5
            "citizon" in lower || "citizen" in lower || "nasim nagar" in lower -> 6.8
            "jamshoro" in lower || "kotri" in lower -> 11.5
            else -> 3.0
        }
    }
}
