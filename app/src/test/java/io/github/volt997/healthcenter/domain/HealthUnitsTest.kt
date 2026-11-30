package io.github.volt997.healthcenter.domain

import com.google.common.truth.Truth.assertThat
import java.util.Locale
import org.junit.Test

class HealthUnitsTest {
    @Test
    fun glucoseConvertsBothWays() {
        val mmol = UnitConversion.glucoseFromMgDl(96.0, GlucoseUnit.MMOL_L)

        assertThat(mmol).isWithin(0.01).of(5.33)
        assertThat(UnitConversion.glucoseToMgDl(mmol, GlucoseUnit.MMOL_L))
            .isWithin(0.01)
            .of(96.0)
    }

    @Test
    fun weightConvertsBothWays() {
        val pounds = UnitConversion.weightFromKg(72.4, WeightUnit.LB)

        assertThat(pounds).isWithin(0.01).of(159.61)
        assertThat(UnitConversion.weightToKg(pounds, WeightUnit.LB))
            .isWithin(0.01)
            .of(72.4)
    }

    @Test
    fun displayUsesConventionalPrecision() {
        assertThat(HealthFormat.glucose(96.4, GlucoseUnit.MG_DL, Locale.US)).isEqualTo("96")
        assertThat(HealthFormat.glucose(96.0, GlucoseUnit.MMOL_L, Locale.US)).isEqualTo("5.3")
        assertThat(HealthFormat.weight(72.44, WeightUnit.KG, Locale.US)).isEqualTo("72.4")
        assertThat(HealthFormat.bodyFat(21.84, Locale.US)).isEqualTo("21.8")
    }

    @Test
    fun editableNumberKeepsStoredPrecision() {
        assertThat(HealthFormat.editableNumber(96.4)).isEqualTo("96.4")
        assertThat(HealthFormat.editableNumber(72.4)).isEqualTo("72.4")
        assertThat(HealthFormat.editableNumber(21.84)).isEqualTo("21.84")
        assertThat(HealthFormat.editableNumber(0.0)).isEqualTo("0")
    }

    @Test
    fun editorPrefillRoundTripsThroughAUnitConversion() {
        val storedMgDl = 96.4
        val mmolText = HealthFormat.editableNumber(
            UnitConversion.glucoseFromMgDl(storedMgDl, GlucoseUnit.MMOL_L),
        )
        val restoredMgDl = UnitConversion.glucoseToMgDl(
            mmolText.toDouble(),
            GlucoseUnit.MMOL_L,
        )
        assertThat(restoredMgDl).isWithin(0.001).of(storedMgDl)

        val storedKg = 72.44
        val poundText = HealthFormat.editableNumber(
            UnitConversion.weightFromKg(storedKg, WeightUnit.LB),
        )
        val restoredKg = UnitConversion.weightToKg(
            poundText.toDouble(),
            WeightUnit.LB,
        )
        assertThat(restoredKg).isWithin(0.001).of(storedKg)
    }
}
