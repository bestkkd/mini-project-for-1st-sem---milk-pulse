package com.example

import com.example.data.model.QualityGrade
import com.example.data.model.QualityStandards
import com.example.domain.QualityCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QualityCalculatorTest {

    private val standards = QualityStandards()

    @Test
    fun gradeA_optimalMilk_calculatesBonusRateAndPayable() {
        val eval = QualityCalculator.evaluate(
            quantityLiters = 40.0,
            fatPercent = 4.6,
            snfPercent = 8.7,
            temperatureC = 5.0,
            phLevel = 6.65,
            acidityPercent = 0.14,
            standards = standards
        )
        assertEquals(QualityGrade.A, eval.grade)
        assertTrue(eval.score >= 90)
        assertTrue(eval.ratePerLiter > standards.baseRatePerLiter)
        assertEquals(eval.ratePerLiter * 40.0, eval.payableAmount, 0.05)
        assertTrue(eval.alertFlags.isEmpty())
    }

    @Test
    fun highTemperature_exceedsRejectThreshold_marksRejectAndZeroPayout() {
        val eval = QualityCalculator.evaluate(
            quantityLiters = 25.0,
            fatPercent = 4.5,
            snfPercent = 8.6,
            temperatureC = 14.2,
            phLevel = 6.6,
            acidityPercent = 0.14,
            standards = standards
        )
        assertEquals(QualityGrade.REJECT, eval.grade)
        assertEquals(0.0, eval.payableAmount, 0.001)
        assertTrue(eval.alertFlags.contains("HIGH_TEMP_REJECT"))
    }

    @Test
    fun unusualYieldDrop_flagsQtyDropAlert() {
        val eval = QualityCalculator.evaluate(
            quantityLiters = 15.0,
            fatPercent = 4.4,
            snfPercent = 8.6,
            temperatureC = 5.5,
            phLevel = 6.65,
            acidityPercent = 0.14,
            standards = standards,
            farmerHistoricalAvgLiters = 40.0
        )
        assertTrue(eval.alertFlags.contains("QTY_DROP"))
    }
}
