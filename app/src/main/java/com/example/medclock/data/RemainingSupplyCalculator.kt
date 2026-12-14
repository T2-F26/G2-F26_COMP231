package com.example.medclock.data

/**
 * Provides calculations for estimated medication supply.
 */
object RemainingSupplyCalculator {
    /**
     * Calculates the estimated number of full days of medication supply remaining.
     *
     * @param supplyQuantity The recorded medication quantity.
     * @param dailyConsumption The scheduled daily consumption.
     * @return The number of full days remaining, or null if the inputs
     * are missing, invalid, or the result exceeds the supported range.
     */

    fun calculateRemainingDays(
        supplyQuantity: Double?,
        dailyConsumption: Double?
    ): Int? {

        // Return null when information is missing or invalid.
        if (supplyQuantity == null ||
            dailyConsumption == null
        ) {
            return null
        }

        if (!supplyQuantity.isFinite() ||
            !dailyConsumption.isFinite() ||
            supplyQuantity < 0 ||
            dailyConsumption <= 0
        ) {
            return null
        }

        val remainingDays = supplyQuantity / dailyConsumption

        if (!remainingDays.isFinite() ||
            remainingDays > Int.MAX_VALUE
        ) {
            return null
        }

        return remainingDays.toInt()
    }
}
