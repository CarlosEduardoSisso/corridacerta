package com.sisso.corridacerta

import android.content.Context

data class Criteria(
    val fuelPricePerLiter: Double,
    val consumptionKmPerLiter: Double,
    val maintenanceCostPerKm: Double,
    val minNetPerHour: Double,
    val minNetPerKm: Double,
    val toleranceRatio: Double = 0.9 // abaixo da meta mas acima disso = amarelo
)

object CriteriaStore {
    private const val PREFS = "criteria_prefs"

    // valores iniciais só para não começar vazio — ajuste na tela de critérios
    private val defaults = Criteria(
        fuelPricePerLiter = 6.00,
        consumptionKmPerLiter = 12.0,
        maintenanceCostPerKm = 0.10,
        minNetPerHour = 20.0,
        minNetPerKm = 0.80
    )

    fun load(context: Context): Criteria {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return Criteria(
            fuelPricePerLiter = p.getFloat("fuel_price", defaults.fuelPricePerLiter.toFloat()).toDouble(),
            consumptionKmPerLiter = p.getFloat("consumption", defaults.consumptionKmPerLiter.toFloat()).toDouble(),
            maintenanceCostPerKm = p.getFloat("maintenance", defaults.maintenanceCostPerKm.toFloat()).toDouble(),
            minNetPerHour = p.getFloat("min_hour", defaults.minNetPerHour.toFloat()).toDouble(),
            minNetPerKm = p.getFloat("min_km", defaults.minNetPerKm.toFloat()).toDouble()
        )
    }

    fun save(context: Context, c: Criteria) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putFloat("fuel_price", c.fuelPricePerLiter.toFloat())
            .putFloat("consumption", c.consumptionKmPerLiter.toFloat())
            .putFloat("maintenance", c.maintenanceCostPerKm.toFloat())
            .putFloat("min_hour", c.minNetPerHour.toFloat())
            .putFloat("min_km", c.minNetPerKm.toFloat())
            .apply()
    }
}
