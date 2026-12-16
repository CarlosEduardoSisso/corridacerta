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
        return try {
            Criteria(
                fuelPricePerLiter = p.getString("fuel_price", null)?.toDoubleOrNull()
                    ?: defaults.fuelPricePerLiter,
                consumptionKmPerLiter = p.getString("consumption", null)?.toDoubleOrNull()
                    ?: defaults.consumptionKmPerLiter,
                maintenanceCostPerKm = p.getString("maintenance", null)?.toDoubleOrNull()
                    ?: defaults.maintenanceCostPerKm,
                minNetPerHour = p.getString("min_hour", null)?.toDoubleOrNull()
                    ?: defaults.minNetPerHour,
                minNetPerKm = p.getString("min_km", null)?.toDoubleOrNull()
                    ?: defaults.minNetPerKm
            )
        } catch (e: ClassCastException) {
            // versão anterior guardava como Float; descarta o formato antigo e usa os padrões
            p.edit().clear().apply()
            defaults
        }
    }

    fun save(context: Context, c: Criteria) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("fuel_price", c.fuelPricePerLiter.toString())
            .putString("consumption", c.consumptionKmPerLiter.toString())
            .putString("maintenance", c.maintenanceCostPerKm.toString())
            .putString("min_hour", c.minNetPerHour.toString())
            .putString("min_km", c.minNetPerKm.toString())
            .apply()
    }
}
