package io.github.volt997.healthcenter.domain

import java.util.Locale
import kotlin.math.roundToInt

enum class GlucoseUnit(val label: String) {
    MG_DL("mg/dL"),
    MMOL_L("mmol/L"),
}

enum class WeightUnit(val label: String) {
    KG("kg"),
    LB("lb"),
}

data class HealthUnits(
    val glucose: GlucoseUnit = GlucoseUnit.MG_DL,
    val weight: WeightUnit = WeightUnit.KG,
)

/**
 * The stored values never depend on the units on screen.
 *
 * Blood glucose is always stored in mg/dL and weight always in kg. The conversions live in one
 * place so an edit made in mmol/L and a later read made in mg/dL describe the same measurement.
 */
object UnitConversion {
    private const val MG_DL_PER_MMOL_L = 18.0182
    private const val POUNDS_PER_KILOGRAM = 2.2046226218

    fun glucoseToMgDl(value: Double, unit: GlucoseUnit): Double =
        if (unit == GlucoseUnit.MMOL_L) value * MG_DL_PER_MMOL_L else value

    fun glucoseFromMgDl(mgDl: Double, unit: GlucoseUnit): Double =
        if (unit == GlucoseUnit.MMOL_L) mgDl / MG_DL_PER_MMOL_L else mgDl

    fun weightToKg(value: Double, unit: WeightUnit): Double =
        if (unit == WeightUnit.LB) value / POUNDS_PER_KILOGRAM else value

    fun weightFromKg(kg: Double, unit: WeightUnit): Double =
        if (unit == WeightUnit.LB) kg * POUNDS_PER_KILOGRAM else kg
}

/** Display conversion, including the precision each metric conventionally uses. */
object HealthFormat {
    fun glucose(mgDl: Double, unit: GlucoseUnit, locale: Locale = Locale.getDefault()): String =
        when (unit) {
            GlucoseUnit.MG_DL -> mgDl.roundToInt().toString()
            GlucoseUnit.MMOL_L -> oneDecimal(UnitConversion.glucoseFromMgDl(mgDl, unit), locale)
        }

    fun weight(kg: Double, unit: WeightUnit, locale: Locale = Locale.getDefault()): String =
        oneDecimal(UnitConversion.weightFromKg(kg, unit), locale)

    fun bodyFat(percent: Double, locale: Locale = Locale.getDefault()): String =
        oneDecimal(percent, locale)

    fun oneDecimal(value: Double, locale: Locale = Locale.getDefault()): String =
        String.format(locale, "%.1f", value)
}
