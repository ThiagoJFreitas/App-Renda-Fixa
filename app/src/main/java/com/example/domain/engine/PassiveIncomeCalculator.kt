package com.example.domain.engine

import com.example.domain.model.AssetCategory
import com.example.domain.model.PassiveIncomeComparison
import com.example.domain.model.PassiveIncomeItem
import com.example.domain.model.SimulationInput
import java.util.Locale
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Inverse Fixed-Income Calculator ("Viver de Renda").
 *
 * Given a target monthly net passive income, computes the exact capital required today
 * across all 10 Brazilian fixed-income instruments, both:
 *  - Real mode (preserving purchasing power above IPCA inflation forever)
 *  - Nominal mode (withdrawing the full net nominal monthly yield)
 */
object PassiveIncomeCalculator {

    private const val LONG_TERM_IR_RATE = 0.15 // Regressive IR bracket > 720 days

    fun calculate(
        rawInput: SimulationInput,
        targetMonthlyIncome: Double,
        preservePurchasingPower: Boolean
    ): PassiveIncomeComparison {
        val target = targetMonthlyIncome.coerceIn(0.0, 100_000_000.0)
        val ipcaAnnual = rawInput.ipcaRate.coerceIn(-20.0, 100.0) / 100.0
        val cdiAnnual = rawInput.cdiRate.coerceIn(0.0, 100.0) / 100.0
        val selicAnnual = rawInput.selicRate.coerceIn(0.0, 100.0) / 100.0
        val b3FeeAnnual = rawInput.b3CustodyFee.coerceIn(0.0, 5.0) / 100.0

        val poupancaAnnual = FixedIncomeCalculator.calculatePoupancaAnnualRate(
            rawInput.selicRate.coerceIn(0.0, 100.0),
            rawInput.trRate.coerceIn(0.0, 50.0)
        )

        val cdbPosAnnual = cdiAnnual * (rawInput.cdbCdiPercent.coerceIn(1.0, 500.0) / 100.0)
        val cdbPreAnnual = rawInput.cdbPrefixedRate.coerceIn(0.0, 100.0) / 100.0
        val cdbIpcaAnnual = (1.0 + ipcaAnnual) * (1.0 + rawInput.cdbIpcaSpread.coerceIn(0.0, 50.0) / 100.0) - 1.0
        val lciLcaAnnual = cdiAnnual * (rawInput.lciLcaCdiPercent.coerceIn(1.0, 500.0) / 100.0)
        val criCraAnnual = (1.0 + ipcaAnnual) * (1.0 + rawInput.criCraIpcaSpread.coerceIn(0.0, 50.0) / 100.0) - 1.0
        val tesouroSelicAnnual = (1.0 + selicAnnual) * (1.0 + rawInput.tesouroSelicSpread.coerceIn(-5.0, 20.0) / 100.0) - 1.0
        val tesouroPreAnnual = rawInput.tesouroPrefixedRate.coerceIn(0.0, 100.0) / 100.0
        val tesouroIpcaAnnual = (1.0 + ipcaAnnual) * (1.0 + rawInput.tesouroIpcaSpread.coerceIn(0.0, 50.0) / 100.0) - 1.0
        val fundoDiAnnual = max(0.0, cdiAnnual - (rawInput.fundoDiAdminFee.coerceIn(0.0, 15.0) / 100.0))

        val specs = listOf(
            InstrumentSpec("cdb_pos", "CDB Pós-fixado", "CDB % CDI", AssetCategory.CDB, "${formatRate(rawInput.cdbCdiPercent)}% do CDI", cdbPosAnnual, false, 0.0, 0),
            InstrumentSpec("lci_lca", "LCI / LCA", "LCI / LCA", AssetCategory.LCI_LCA, "${formatRate(rawInput.lciLcaCdiPercent)}% do CDI", lciLcaAnnual, true, 0.0, 1),
            InstrumentSpec("cri_cra", "CRI / CRA (IPCA+)", "CRI / CRA", AssetCategory.CRI_CRA, "IPCA + ${formatRate(rawInput.criCraIpcaSpread)}%", criCraAnnual, true, 0.0, 2),
            InstrumentSpec("tesouro_selic", "Tesouro Selic", "Tes. Selic", AssetCategory.TESOURO, "Selic + ${formatRate(rawInput.tesouroSelicSpread)}%", tesouroSelicAnnual, false, b3FeeAnnual, 3),
            InstrumentSpec("tesouro_pre", "Tesouro Prefixado", "Tes. Pré", AssetCategory.TESOURO, "${formatRate(rawInput.tesouroPrefixedRate)}% a.a.", tesouroPreAnnual, false, b3FeeAnnual, 4),
            InstrumentSpec("tesouro_ipca", "Tesouro IPCA+", "Tes. IPCA+", AssetCategory.TESOURO, "IPCA + ${formatRate(rawInput.tesouroIpcaSpread)}%", tesouroIpcaAnnual, false, b3FeeAnnual, 5),
            InstrumentSpec("cdb_pre", "CDB Prefixado", "CDB Pré", AssetCategory.CDB, "${formatRate(rawInput.cdbPrefixedRate)}% a.a.", cdbPreAnnual, false, 0.0, 6),
            InstrumentSpec("cdb_ipca", "CDB IPCA+", "CDB IPCA+", AssetCategory.CDB, "IPCA + ${formatRate(rawInput.cdbIpcaSpread)}%", cdbIpcaAnnual, false, 0.0, 7),
            InstrumentSpec("fundo_di", "Fundo DI", "Fundo DI", AssetCategory.FUNDO_DI, "100% CDI • Adm ${formatRate(rawInput.fundoDiAdminFee)}%", fundoDiAnnual, false, 0.0, 8),
            InstrumentSpec(
                "poupanca",
                "Poupança",
                "Poupança",
                AssetCategory.POUPANCA,
                if (rawInput.selicRate > 8.5) "0,5% a.m. + TR" else "70% Selic + TR",
                poupancaAnnual,
                true,
                0.0,
                9
            )
        )

        val evaluated = specs.map { spec ->
            evaluateInstrument(
                spec = spec,
                ipcaAnnual = ipcaAnnual,
                targetMonthly = target,
                preservePurchasingPower = preservePurchasingPower,
                currentInitial = rawInput.initialAmount.coerceAtLeast(0.0),
                currentMonthlyContribution = rawInput.monthlyContribution.coerceAtLeast(0.0)
            )
        }.sortedWith(
            compareBy<PassiveIncomeItem> { it.requiredCapitalActive == null }
                .thenBy { it.requiredCapitalActive ?: Double.MAX_VALUE }
        )

        val best = evaluated.firstOrNull { it.requiredCapitalActive != null }
        val poupanca = evaluated.firstOrNull { it.id == "poupanca" }
        val savedVsPoupanca = if (
            best?.requiredCapitalActive != null &&
            poupanca?.requiredCapitalActive != null
        ) {
            (poupanca.requiredCapitalActive - best.requiredCapitalActive).coerceAtLeast(0.0)
        } else {
            null
        }

        return PassiveIncomeComparison(
            input = rawInput,
            targetMonthlyIncome = target,
            preservePurchasingPower = preservePurchasingPower,
            items = evaluated,
            bestOption = best,
            poupancaOption = poupanca,
            capitalSavedVsPoupanca = savedVsPoupanca
        )
    }

    private data class InstrumentSpec(
        val id: String,
        val name: String,
        val shortName: String,
        val category: AssetCategory,
        val rateBadge: String,
        val annualGrossRate: Double,
        val taxExempt: Boolean,
        val annualCustodyFee: Double,
        val colorIndex: Int
    )

    private fun evaluateInstrument(
        spec: InstrumentSpec,
        ipcaAnnual: Double,
        targetMonthly: Double,
        preservePurchasingPower: Boolean,
        currentInitial: Double,
        currentMonthlyContribution: Double
    ): PassiveIncomeItem {
        val irRate = if (spec.taxExempt) 0.0 else LONG_TERM_IR_RATE
        val annualNetNominal = max(0.0, spec.annualGrossRate * (1.0 - irRate) - spec.annualCustodyFee)
        val monthlyNetNominal = (1.0 + annualNetNominal).pow(1.0 / 12.0) - 1.0
        val monthlyGross = (1.0 + max(0.0, spec.annualGrossRate)).pow(1.0 / 12.0) - 1.0

        val annualRealNet = ((1.0 + annualNetNominal) / (1.0 + ipcaAnnual).coerceAtLeast(0.01)) - 1.0
        val monthlyRealNet = if (annualRealNet > -0.99) {
            (1.0 + annualRealNet).pow(1.0 / 12.0) - 1.0
        } else {
            -1.0
        }

        val requiredNominal = if (targetMonthly <= 0.0) {
            0.0
        } else if (monthlyNetNominal > 0.00001) {
            targetMonthly / monthlyNetNominal
        } else {
            null
        }

        val requiredReal = if (targetMonthly <= 0.0) {
            0.0
        } else if (monthlyRealNet > 0.00001) {
            targetMonthly / monthlyRealNet
        } else {
            null
        }

        val activeRequired = if (preservePurchasingPower) requiredReal else requiredNominal
        val isSustainable = activeRequired != null

        val monthlyReinvestment = if (preservePurchasingPower && activeRequired != null) {
            (activeRequired * (monthlyNetNominal - monthlyRealNet)).coerceAtLeast(0.0)
        } else {
            0.0
        }

        val monthlyTaxAndFees = if (activeRequired != null) {
            (activeRequired * (monthlyGross - monthlyNetNominal)).coerceAtLeast(0.0)
        } else {
            0.0
        }

        val accumulationMonthlyRate = if (preservePurchasingPower) monthlyRealNet else monthlyNetNominal
        val monthsToGoal = if (activeRequired != null && activeRequired > 0.0) {
            estimateMonthsToTarget(
                currentCapital = currentInitial,
                monthlyContribution = currentMonthlyContribution,
                targetCapital = activeRequired,
                monthlyRate = accumulationMonthlyRate
            )
        } else {
            null
        }

        return PassiveIncomeItem(
            id = spec.id,
            name = spec.name,
            shortName = spec.shortName,
            category = spec.category,
            rateBadge = spec.rateBadge,
            taxExempt = spec.taxExempt,
            annualGrossRatePercent = spec.annualGrossRate * 100.0,
            annualNetNominalRatePercent = annualNetNominal * 100.0,
            monthlyNetNominalRatePercent = monthlyNetNominal * 100.0,
            annualRealNetRatePercent = annualRealNet * 100.0,
            monthlyRealNetRatePercent = monthlyRealNet * 100.0,
            requiredCapitalActive = activeRequired,
            requiredCapitalReal = requiredReal,
            requiredCapitalNominal = requiredNominal,
            monthlyInflationReinvestment = monthlyReinvestment,
            monthlyTaxAndFeesEstimate = monthlyTaxAndFees,
            estimatedMonthsToGoal = monthsToGoal,
            isSustainable = isSustainable,
            colorIndex = spec.colorIndex
        )
    }

    /**
     * Closed-form estimate of months required to grow [currentCapital] + [monthlyContribution]
     * at compound [monthlyRate] up to [targetCapital]. Returns null if unreachable within 80 years.
     */
    internal fun estimateMonthsToTarget(
        currentCapital: Double,
        monthlyContribution: Double,
        targetCapital: Double,
        monthlyRate: Double
    ): Int? {
        if (currentCapital >= targetCapital) return 0
        if (currentCapital <= 0.0 && monthlyContribution <= 0.0) return null
        if (monthlyRate <= 0.00001) {
            if (monthlyContribution <= 0.0) return null
            val months = ((targetCapital - currentCapital) / monthlyContribution).roundToInt()
            return months.takeIf { it in 1..960 }
        }
        val num = targetCapital * monthlyRate + monthlyContribution
        val den = currentCapital * monthlyRate + monthlyContribution
        if (den <= 0.0 || num <= den) return null
        val exactMonths = ln(num / den) / ln(1.0 + monthlyRate)
        if (!exactMonths.isFinite() || exactMonths < 0.0 || exactMonths > 960.0) return null
        return exactMonths.roundToInt().coerceAtLeast(1)
    }

    private fun formatRate(value: Double): String {
        val rounded = String.format(Locale("pt", "BR"), "%.2f", value)
        return rounded.removeSuffix(",00")
    }
}
