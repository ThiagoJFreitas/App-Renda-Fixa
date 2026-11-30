package com.example

import com.example.domain.engine.PassiveIncomeCalculator
import com.example.domain.model.SimulationInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PassiveIncomeCalculatorTest {

    @Test
    fun realModeRequiresMoreCapitalThanNominalModeWhenIpcaPositive() {
        val input = SimulationInput(
            selicRate = 13.75,
            cdiRate = 13.65,
            ipcaRate = 4.63,
            trRate = 1.73
        )
        val realComp = PassiveIncomeCalculator.calculate(
            rawInput = input,
            targetMonthlyIncome = 5000.0,
            preservePurchasingPower = true
        )
        val nominalComp = PassiveIncomeCalculator.calculate(
            rawInput = input,
            targetMonthlyIncome = 5000.0,
            preservePurchasingPower = false
        )

        assertEquals(10, realComp.items.size)
        assertNotNull(realComp.bestOption)
        assertNotNull(nominalComp.bestOption)
        assertTrue(realComp.bestOption!!.requiredCapitalActive!! > nominalComp.bestOption!!.requiredCapitalActive!!)

        // Verify exact inverse identity: requiredCapital * monthlyRealRate == targetMonthlyIncome
        val cri = realComp.items.first { it.id == "cri_cra" }
        val generatedMonthly = cri.requiredCapitalReal!! * (cri.monthlyRealNetRatePercent / 100.0)
        assertEquals(5000.0, generatedMonthly, 0.01)

        // Results must be sorted ascending by required capital (lowest capital first)
        val capitals = realComp.items.mapNotNull { it.requiredCapitalActive }
        assertTrue(capitals.zipWithNext().all { (a, b) -> a <= b })

        // Best option must require less capital than Poupança
        assertNotNull(realComp.capitalSavedVsPoupanca)
        assertTrue(realComp.capitalSavedVsPoupanca!! > 0.0)
    }

    @Test
    fun marksAssetUnsustainableWhenRealRateIsBelowZero() {
        val highInflationInput = SimulationInput(
            selicRate = 10.0,
            cdiRate = 9.9,
            ipcaRate = 12.0,
            trRate = 0.0
        )
        val comp = PassiveIncomeCalculator.calculate(
            rawInput = highInflationInput,
            targetMonthlyIncome = 3000.0,
            preservePurchasingPower = true
        )
        val poupanca = comp.items.first { it.id == "poupanca" }
        assertFalse(poupanca.isSustainable)
        assertNull(poupanca.requiredCapitalActive)
        // Still has valid nominal capital
        assertNotNull(poupanca.requiredCapitalNominal)
    }

    @Test
    fun estimatesMonthsToReachGoalAccurately() {
        val months = PassiveIncomeCalculator.estimateMonthsToTarget(
            currentCapital = 10_000.0,
            monthlyContribution = 2_000.0,
            targetCapital = 500_000.0,
            monthlyRate = 0.006 // ~0.6% real monthly
        )
        assertNotNull(months)
        assertTrue(months!! in 120..180)
    }
}
