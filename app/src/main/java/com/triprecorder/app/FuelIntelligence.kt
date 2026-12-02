package com.triprecorder.app

data class FuelIntelligence(
    val totalFuelLitres: Double,
    val totalFuelSpend: Double,
    val averagePricePerLitre: Double?,
    val distanceKm: Double,
    val kmPerLitre: Double?,
    val fuelCostPerKm: Double?,
    val fuelCostPer100Km: Double?,
    val fuelEventCount: Int,
    val averageLitresPerFuelEvent: Double?,
    val completenessNote: String
)

object FuelIntelligenceCalculator {

    fun calculate(
        expenses: List<ExpenseRecord>,
        distanceMeters: Double
    ): FuelIntelligence {
        val fuelExpenses = expenses.filter { it.type == ExpenseType.FUEL }

        val litres = fuelExpenses.mapNotNull { it.quantity }.sum()
        val spend = fuelExpenses.mapNotNull { it.amount }.sum()
        val distanceKm = distanceMeters / 1000.0

        val averagePrice =
            if (litres > 0.0 && spend > 0.0) spend / litres else null

        val kmPerLitre =
            if (litres > 0.0 && distanceKm > 0.0) distanceKm / litres else null

        val fuelCostPerKm =
            if (spend > 0.0 && distanceKm > 0.0) spend / distanceKm else null

        val fuelCostPer100Km =
            fuelCostPerKm?.times(100.0)

        val averageLitresPerEvent =
            if (fuelExpenses.isNotEmpty() && litres > 0.0) {
                litres / fuelExpenses.size
            } else {
                null
            }

        val completenessNote = when {
            fuelExpenses.isEmpty() ->
                "No fuel expenses are recorded."
            litres <= 0.0 ->
                "Fuel spend is recorded, but fuel quantity/litres are missing."
            distanceKm <= 0.0 ->
                "Fuel quantity is recorded, but trip distance is unavailable."
            else ->
                "Calculated from recorded fuel expenses and recorded GPS distance. " +
                        "This is not an odometer-based measurement."
        }

        return FuelIntelligence(
            totalFuelLitres = litres,
            totalFuelSpend = spend,
            averagePricePerLitre = averagePrice,
            distanceKm = distanceKm,
            kmPerLitre = kmPerLitre,
            fuelCostPerKm = fuelCostPerKm,
            fuelCostPer100Km = fuelCostPer100Km,
            fuelEventCount = fuelExpenses.size,
            averageLitresPerFuelEvent = averageLitresPerEvent,
            completenessNote = completenessNote
        )
    }
}
