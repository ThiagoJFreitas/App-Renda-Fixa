package com.example

import com.example.domain.engine.FixedIncomeCalculator
import com.example.domain.model.SimulationInput
import com.example.domain.model.TermUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FixedIncomeCalculatorTest {

    @Test
    fun regressiveIrBracketsMatchBrazilianTaxLaw() {
        assertEquals(0.225, FixedIncomeCalculator.regressiveIrRate(90), 0.0001)
        assertEquals(0.225, FixedIncomeCalculator.regressiveIrRate(180), 0.0001)
        assertEquals(0.200, FixedIncomeCalculator.regressiveIrRate(181), 0.0001)
        assertEquals(0.200, FixedIncomeCalculator.regressiveIrRate(360), 0.0001)
        assertEquals(0.175, FixedIncomeCalculator.regressiveIrRate(361), 0.0001)
        assertEquals(0.175, FixedIncomeCalculator.regressiveIrRate(720), 0.0001)
        assertEquals(0.150, FixedIncomeCalculator.regressiveIrRate(721), 0.0001)
    }

    @Test
    fun iofAppliesUnderThirtyDaysAndIsZeroAtThirtyDays() {
        assertEquals(0.96, FixedIncomeCalculator.regressiveIofRate(1), 0.0001)
        assertEquals(0.50, FixedIncomeCalculator.regressiveIofRate(15), 0.0001)
        assertEquals(0.03, FixedIncomeCalculator.regressiveIofRate(29), 0.0001)
        assertEquals(0.0, FixedIncomeCalculator.regressiveIofRate(30), 0.0001)
    }

    @Test
    fun lciLcaAndCriCraAreTaxExemptWhileCdbIsTaxed() {
        val comp = FixedIncomeCalculator.calculate(
            SimulationInput(
                initialAmount = 10000.0,
                monthlyContribution = 0.0,
                termValue = 2,
                termUnit = TermUnit.YEARS
            )
        )
        assertEquals(10, comp.results.size)
        val lci = comp.results.first { it.id == "lci_lca" }
        val cri = comp.results.first { it.id == "cri_cra" }
        val cdb = comp.results.first { it.id == "cdb_pos" }
        val poupanca = comp.results.first { it.id == "poupanca" }

        assertEquals(0.0, lci.irTax, 0.001)
        assertEquals(0.0, cri.irTax, 0.001)
        assertEquals(0.0, poupanca.irTax, 0.001)
        assertTrue(cdb.irTax > 0.0)
        assertTrue(comp.winner.netAmount >= poupanca.netAmount)
        assertTrue(comp.results.zipWithNext().all { (a, b) -> a.netAmount >= b.netAmount })
    }

    @Test
    fun poupancaDualRuleSwitchesAtSelicEightPointFive() {
        val highSelicRate = FixedIncomeCalculator.calculatePoupancaAnnualRate(14.25, 0.0)
        val lowSelicRate = FixedIncomeCalculator.calculatePoupancaAnnualRate(6.0, 0.0)
        // 0.5% monthly compounded = ~6.1678% a.a.
        assertEquals(0.061678, highSelicRate, 0.001)
        // 70% of 6% = 4.2% a.a.
        assertEquals(0.042, lowSelicRate, 0.001)
    }
}
