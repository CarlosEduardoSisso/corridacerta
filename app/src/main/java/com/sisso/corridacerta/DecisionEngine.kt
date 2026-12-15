package com.sisso.corridacerta

enum class Verdict { VERDE, AMARELO, VERMELHO }

data class Evaluation(
    val totalKm: Double,
    val totalMinutes: Double,
    val fuelCost: Double,
    val maintenanceCost: Double,
    val netProfit: Double,
    val netPerHour: Double,
    val netPerKm: Double,
    val verdict: Verdict
)

object DecisionEngine {

    /**
     * totalKm/totalMinutes somam o trecho até o passageiro + o trecho da
     * corrida: você roda (e gasta) os dois, mesmo que só receba pelo segundo.
     */
    fun evaluate(offer: RideOffer, c: Criteria): Evaluation {
        val totalKm = offer.pickupKm + offer.tripKm
        val totalMinutes = offer.pickupMinutes + offer.tripMinutes

        val fuelCost = if (c.consumptionKmPerLiter > 0)
            (totalKm / c.consumptionKmPerLiter) * c.fuelPricePerLiter else 0.0
        val maintenanceCost = totalKm * c.maintenanceCostPerKm

        val netProfit = offer.fareTotal - fuelCost - maintenanceCost
        val hours = totalMinutes / 60.0
        val netPerHour = if (hours > 0) netProfit / hours else 0.0
        val netPerKm = if (totalKm > 0) netProfit / totalKm else 0.0

        val verdict = when {
            netPerHour >= c.minNetPerHour && netPerKm >= c.minNetPerKm -> Verdict.VERDE
            netPerHour >= c.minNetPerHour * c.toleranceRatio ||
                netPerKm >= c.minNetPerKm * c.toleranceRatio -> Verdict.AMARELO
            else -> Verdict.VERMELHO
        }

        return Evaluation(totalKm, totalMinutes, fuelCost, maintenanceCost, netProfit, netPerHour, netPerKm, verdict)
    }
}
