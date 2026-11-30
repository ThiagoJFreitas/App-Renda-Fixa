package com.example.domain.engine

import com.example.domain.model.AssetCategory
import com.example.domain.model.InvestmentResult
import com.example.domain.model.MonthlyPoint
import com.example.domain.model.SimulationComparison
import com.example.domain.model.SimulationInput
import com.example.domain.model.TermUnit
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.pow

object FixedIncomeCalculator {

    private val IOF_TABLE = intArrayOf(
        96, 93, 90, 86, 83, 80, 76, 73, 70, 66,
        63, 60, 56, 53, 50, 46, 43, 40, 36, 33,
        30, 26, 23, 20, 16, 13, 10, 6, 3, 0
    )

    fun calculate(rawInput: SimulationInput): SimulationComparison {
        val input = sanitize(rawInput)
        val totalDays = toTotalDays(input.termValue, input.termUnit)
        val totalMonthsExact = when (input.termUnit) {
            TermUnit.DAYS -> input.termValue / 30.0
            TermUnit.MONTHS -> input.termValue.toDouble()
            TermUnit.YEARS -> input.termValue * 12.0
        }
        val totalYears = totalDays / 365.0
        val ipcaAnnual = input.ipcaRate / 100.0
        val cdiAnnual = input.cdiRate / 100.0
        val selicAnnual = input.selicRate / 100.0
        val trAnnual = input.trRate / 100.0

        val poupancaAnnual = calculatePoupancaAnnualRate(input.selicRate, input.trRate)

        val cdbPosAnnual = cdiAnnual * (input.cdbCdiPercent / 100.0)
        val cdbPreAnnual = input.cdbPrefixedRate / 100.0
        val cdbIpcaAnnual = (1.0 + ipcaAnnual) * (1.0 + input.cdbIpcaSpread / 100.0) - 1.0
        val lciLcaAnnual = cdiAnnual * (input.lciLcaCdiPercent / 100.0)
        val criCraAnnual = (1.0 + ipcaAnnual) * (1.0 + input.criCraIpcaSpread / 100.0) - 1.0
        val tesouroSelicAnnual = (1.0 + selicAnnual) * (1.0 + input.tesouroSelicSpread / 100.0) - 1.0
        val tesouroPreAnnual = input.tesouroPrefixedRate / 100.0
        val tesouroIpcaAnnual = (1.0 + ipcaAnnual) * (1.0 + input.tesouroIpcaSpread / 100.0) - 1.0
        val fundoDiAnnual = max(0.0, cdiAnnual - (input.fundoDiAdminFee / 100.0))

        val b3FeeAnnual = input.b3CustodyFee / 100.0

        val results = listOf(
            simulateInstrument(
                id = "cdb_pos",
                name = "CDB Pós-fixado",
                shortName = "CDB % CDI",
                category = AssetCategory.CDB,
                rateBadge = "${formatRate(input.cdbCdiPercent)}% do CDI",
                annualNominalRate = cdbPosAnnual,
                taxExempt = false,
                annualFeeRate = 0.0,
                feeExemptBalanceCap = 0.0,
                input = input,
                totalDays = totalDays,
                totalMonthsExact = totalMonthsExact,
                ipcaAnnual = ipcaAnnual,
                colorIndex = 0
            ),
            simulateInstrument(
                id = "lci_lca",
                name = "LCI / LCA",
                shortName = "LCI / LCA",
                category = AssetCategory.LCI_LCA,
                rateBadge = "${formatRate(input.lciLcaCdiPercent)}% CDI • Isento IR",
                annualNominalRate = lciLcaAnnual,
                taxExempt = true,
                annualFeeRate = 0.0,
                feeExemptBalanceCap = 0.0,
                input = input,
                totalDays = totalDays,
                totalMonthsExact = totalMonthsExact,
                ipcaAnnual = ipcaAnnual,
                colorIndex = 1
            ),
            simulateInstrument(
                id = "cri_cra",
                name = "CRI / CRA (IPCA+)",
                shortName = "CRI / CRA",
                category = AssetCategory.CRI_CRA,
                rateBadge = "IPCA + ${formatRate(input.criCraIpcaSpread)}% • Isento IR",
                annualNominalRate = criCraAnnual,
                taxExempt = true,
                annualFeeRate = 0.0,
                feeExemptBalanceCap = 0.0,
                input = input,
                totalDays = totalDays,
                totalMonthsExact = totalMonthsExact,
                ipcaAnnual = ipcaAnnual,
                colorIndex = 2
            ),
            simulateInstrument(
                id = "tesouro_selic",
                name = "Tesouro Selic",
                shortName = "Tes. Selic",
                category = AssetCategory.TESOURO,
                rateBadge = "Selic + ${formatRate(input.tesouroSelicSpread)}%",
                annualNominalRate = tesouroSelicAnnual,
                taxExempt = false,
                annualFeeRate = b3FeeAnnual,
                feeExemptBalanceCap = 10000.0, // Official B3 exemption up to R$ 10k on Tesouro Selic
                input = input,
                totalDays = totalDays,
                totalMonthsExact = totalMonthsExact,
                ipcaAnnual = ipcaAnnual,
                colorIndex = 3
            ),
            simulateInstrument(
                id = "tesouro_pre",
                name = "Tesouro Prefixado",
                shortName = "Tes. Pré",
                category = AssetCategory.TESOURO,
                rateBadge = "${formatRate(input.tesouroPrefixedRate)}% a.a.",
                annualNominalRate = tesouroPreAnnual,
                taxExempt = false,
                annualFeeRate = b3FeeAnnual,
                feeExemptBalanceCap = 0.0,
                input = input,
                totalDays = totalDays,
                totalMonthsExact = totalMonthsExact,
                ipcaAnnual = ipcaAnnual,
                colorIndex = 4
            ),
            simulateInstrument(
                id = "tesouro_ipca",
                name = "Tesouro IPCA+",
                shortName = "Tes. IPCA+",
                category = AssetCategory.TESOURO,
                rateBadge = "IPCA + ${formatRate(input.tesouroIpcaSpread)}%",
                annualNominalRate = tesouroIpcaAnnual,
                taxExempt = false,
                annualFeeRate = b3FeeAnnual,
                feeExemptBalanceCap = 0.0,
                input = input,
                totalDays = totalDays,
                totalMonthsExact = totalMonthsExact,
                ipcaAnnual = ipcaAnnual,
                colorIndex = 5
            ),
            simulateInstrument(
                id = "cdb_pre",
                name = "CDB Prefixado",
                shortName = "CDB Pré",
                category = AssetCategory.CDB,
                rateBadge = "${formatRate(input.cdbPrefixedRate)}% a.a.",
                annualNominalRate = cdbPreAnnual,
                taxExempt = false,
                annualFeeRate = 0.0,
                feeExemptBalanceCap = 0.0,
                input = input,
                totalDays = totalDays,
                totalMonthsExact = totalMonthsExact,
                ipcaAnnual = ipcaAnnual,
                colorIndex = 6
            ),
            simulateInstrument(
                id = "cdb_ipca",
                name = "CDB IPCA+",
                shortName = "CDB IPCA+",
                category = AssetCategory.CDB,
                rateBadge = "IPCA + ${formatRate(input.cdbIpcaSpread)}%",
                annualNominalRate = cdbIpcaAnnual,
                taxExempt = false,
                annualFeeRate = 0.0,
                feeExemptBalanceCap = 0.0,
                input = input,
                totalDays = totalDays,
                totalMonthsExact = totalMonthsExact,
                ipcaAnnual = ipcaAnnual,
                colorIndex = 7
            ),
            simulateInstrument(
                id = "fundo_di",
                name = "Fundo DI",
                shortName = "Fundo DI",
                category = AssetCategory.FUNDO_DI,
                rateBadge = "100% CDI • Adm ${formatRate(input.fundoDiAdminFee)}%",
                annualNominalRate = fundoDiAnnual,
                taxExempt = false,
                annualFeeRate = 0.0, // Already deducted from gross CDI yield
                feeExemptBalanceCap = 0.0,
                input = input,
                totalDays = totalDays,
                totalMonthsExact = totalMonthsExact,
                ipcaAnnual = ipcaAnnual,
                colorIndex = 8
            ),
            simulateInstrument(
                id = "poupanca",
                name = "Poupança",
                shortName = "Poupança",
                category = AssetCategory.POUPANCA,
                rateBadge = if (input.selicRate > 8.5) "0,5% a.m. + TR • Isento" else "70% Selic + TR • Isento",
                annualNominalRate = poupancaAnnual,
                taxExempt = true,
                annualFeeRate = 0.0,
                feeExemptBalanceCap = 0.0,
                input = input,
                totalDays = totalDays,
                totalMonthsExact = totalMonthsExact,
                ipcaAnnual = ipcaAnnual,
                colorIndex = 9
            )
        ).sortedByDescending { it.netAmount }

        val winner = results.first()
        val poupanca = results.first { it.id == "poupanca" }
        val irForHorizon = regressiveIrRate(totalDays)
        val equivalentCdb = if (irForHorizon < 1.0) {
            input.lciLcaCdiPercent / (1.0 - irForHorizon)
        } else {
            input.lciLcaCdiPercent
        }

        val totalInvested = winner.totalInvested

        return SimulationComparison(
            input = input,
            totalInvested = totalInvested,
            totalDays = totalDays,
            totalMonthsExact = totalMonthsExact,
            results = results,
            winner = winner,
            poupancaResult = poupanca,
            gainOverPoupanca = winner.netAmount - poupanca.netAmount,
            equivalentCdbForLciPercent = equivalentCdb
        )
    }

    fun regressiveIrRate(days: Int): Double = when {
        days <= 180 -> 0.225
        days <= 360 -> 0.200
        days <= 720 -> 0.175
        else -> 0.150
    }

    fun regressiveIofRate(days: Int): Double {
        if (days <= 0) return 0.96
        if (days >= 30) return 0.0
        return IOF_TABLE[days - 1] / 100.0
    }

    fun calculatePoupancaAnnualRate(selicRatePercent: Double, trRatePercent: Double): Double {
        val trAnnual = trRatePercent / 100.0
        return if (selicRatePercent > 8.5) {
            val baseAnnual = (1.0 + 0.005).pow(12.0) - 1.0
            (1.0 + baseAnnual) * (1.0 + trAnnual) - 1.0
        } else {
            val baseAnnual = (selicRatePercent * 0.70) / 100.0
            (1.0 + baseAnnual) * (1.0 + trAnnual) - 1.0
        }
    }

    private fun simulateInstrument(
        id: String,
        name: String,
        shortName: String,
        category: AssetCategory,
        rateBadge: String,
        annualNominalRate: Double,
        taxExempt: Boolean,
        annualFeeRate: Double,
        feeExemptBalanceCap: Double,
        input: SimulationInput,
        totalDays: Int,
        totalMonthsExact: Double,
        ipcaAnnual: Double,
        colorIndex: Int
    ): InvestmentResult {
        val fullMonths = when (input.termUnit) {
            TermUnit.DAYS -> (input.termValue / 30).coerceAtLeast(0)
            TermUnit.MONTHS -> input.termValue
            TermUnit.YEARS -> input.termValue * 12
        }
        val stepCount = max(1, ceil(totalMonthsExact).toInt())

        // Contribution cohorts: (amount, dayDeposited)
        val cohorts = mutableListOf<Pair<Double, Int>>()
        if (input.initialAmount > 0.0) {
            cohorts.add(input.initialAmount to 0)
        }
        if (input.monthlyContribution > 0.0 && fullMonths >= 1) {
            for (m in 1..fullMonths) {
                val depositDay = (m * 30).coerceAtMost(totalDays)
                if (depositDay < totalDays || (input.termUnit != TermUnit.DAYS && m < fullMonths)) {
                    cohorts.add(input.monthlyContribution to depositDay)
                }
            }
        }
        if (cohorts.isEmpty()) {
            cohorts.add(0.0 to 0)
        }

        // Build monthly trajectory points (capped cleanly for chart density, always including 0 and end)
        val rawPoints = mutableListOf<MonthlyPoint>()
        val initialInvested = input.initialAmount
        rawPoints.add(
            MonthlyPoint(
                monthIndex = 0,
                label = "Início",
                totalInvested = initialInvested,
                grossBalance = initialInvested,
                netBalance = initialInvested,
                realNetBalance = initialInvested,
                totalTaxesAndFees = 0.0
            )
        )

        var finalSnapshot = evaluateAtDay(
            targetDay = totalDays,
            cohorts = cohorts,
            annualNominalRate = annualNominalRate,
            taxExempt = taxExempt,
            annualFeeRate = annualFeeRate,
            feeExemptBalanceCap = feeExemptBalanceCap,
            ipcaAnnual = ipcaAnnual
        )

        val sampleStride = when {
            stepCount <= 36 -> 1
            stepCount <= 120 -> 2
            stepCount <= 240 -> 4
            else -> 6
        }

        for (step in 1..stepCount) {
            val isLast = step == stepCount
            if (!isLast && step % sampleStride != 0) continue
            val dayAtStep = if (isLast) totalDays else ((step / stepCount.toDouble()) * totalDays).toInt().coerceAtLeast(1)
            val snap = if (isLast) finalSnapshot else evaluateAtDay(
                targetDay = dayAtStep,
                cohorts = cohorts,
                annualNominalRate = annualNominalRate,
                taxExempt = taxExempt,
                annualFeeRate = annualFeeRate,
                feeExemptBalanceCap = feeExemptBalanceCap,
                ipcaAnnual = ipcaAnnual
            )
            val label = when {
                input.termUnit == TermUnit.DAYS && totalDays < 60 -> "${dayAtStep}d"
                step >= 12 && step % 12 == 0 -> "${step / 12}a"
                else -> "${step}m"
            }
            rawPoints.add(
                MonthlyPoint(
                    monthIndex = step,
                    label = label,
                    totalInvested = snap.invested,
                    grossBalance = snap.gross,
                    netBalance = snap.net,
                    realNetBalance = snap.realNet,
                    totalTaxesAndFees = snap.ir + snap.iof + snap.fees
                )
            )
        }

        val invested = finalSnapshot.invested
        val grossProfit = (finalSnapshot.gross - invested).coerceAtLeast(0.0)
        val netProfit = finalSnapshot.net - invested
        val nominalNetReturnPercent = if (invested > 0.0) (netProfit / invested) * 100.0 else 0.0
        val ipcaFactor = (1.0 + ipcaAnnual).pow(totalDays / 365.0)
        val realNetReturnPercent = if (invested > 0.0 && ipcaFactor > 0.0) {
            (((finalSnapshot.net / invested) / ipcaFactor) - 1.0) * 100.0
        } else {
            0.0
        }
        val equivalentMonthly = if (invested > 0.0 && totalMonthsExact > 0.0 && finalSnapshot.net > 0.0) {
            ((finalSnapshot.net / invested).pow(1.0 / totalMonthsExact) - 1.0) * 100.0
        } else {
            0.0
        }
        val effectiveIrPercent = if (taxExempt) 0.0 else regressiveIrRate(totalDays) * 100.0

        return InvestmentResult(
            id = id,
            name = name,
            shortName = shortName,
            category = category,
            rateBadge = rateBadge,
            taxExempt = taxExempt,
            grossAmount = finalSnapshot.gross,
            netAmount = finalSnapshot.net,
            realNetAmount = finalSnapshot.realNet,
            totalInvested = invested,
            grossProfit = grossProfit,
            netProfit = netProfit,
            irTax = finalSnapshot.ir,
            iofTax = finalSnapshot.iof,
            fees = finalSnapshot.fees,
            effectiveIrRatePercent = effectiveIrPercent,
            nominalNetReturnPercent = nominalNetReturnPercent,
            realNetReturnPercent = realNetReturnPercent,
            equivalentMonthlyPercent = equivalentMonthly,
            effectiveAnnualRatePercent = annualNominalRate * 100.0,
            monthlySeries = rawPoints,
            colorIndex = colorIndex
        )
    }

    private data class DayEvaluation(
        val invested: Double,
        val gross: Double,
        val iof: Double,
        val ir: Double,
        val fees: Double,
        val net: Double,
        val realNet: Double
    )

    private fun evaluateAtDay(
        targetDay: Int,
        cohorts: List<Pair<Double, Int>>,
        annualNominalRate: Double,
        taxExempt: Boolean,
        annualFeeRate: Double,
        feeExemptBalanceCap: Double,
        ipcaAnnual: Double
    ): DayEvaluation {
        var totalInvested = 0.0
        var totalGross = 0.0
        var totalIof = 0.0
        var totalIr = 0.0

        for ((amount, depositDay) in cohorts) {
            if (depositDay > targetDay) continue
            val heldDays = (targetDay - depositDay).coerceAtLeast(0)
            val heldYears = heldDays / 365.0
            val gross = amount * (1.0 + annualNominalRate).pow(heldYears)
            val profit = (gross - amount).coerceAtLeast(0.0)

            val iof = if (taxExempt) 0.0 else profit * regressiveIofRate(heldDays)
            val taxableAfterIof = (profit - iof).coerceAtLeast(0.0)
            val ir = if (taxExempt) 0.0 else taxableAfterIof * regressiveIrRate(heldDays)

            totalInvested += amount
            totalGross += gross
            totalIof += iof
            totalIr += ir
        }

        val elapsedYears = targetDay / 365.0
        val avgBalance = (totalInvested + totalGross) / 2.0
        val taxableFeeBase = (avgBalance - feeExemptBalanceCap).coerceAtLeast(0.0)
        val totalFees = if (annualFeeRate > 0.0) taxableFeeBase * annualFeeRate * elapsedYears else 0.0

        val net = (totalGross - totalIof - totalIr - totalFees).coerceAtLeast(totalInvested.coerceAtMost(totalGross))
        val deflationFactor = (1.0 + ipcaAnnual).pow(elapsedYears).coerceAtLeast(0.01)
        val realNet = net / deflationFactor

        return DayEvaluation(
            invested = totalInvested,
            gross = totalGross,
            iof = totalIof,
            ir = totalIr,
            fees = totalFees,
            net = net,
            realNet = realNet
        )
    }

    private fun toTotalDays(termValue: Int, unit: TermUnit): Int = when (unit) {
        TermUnit.DAYS -> termValue.coerceIn(1, 36500)
        TermUnit.MONTHS -> (termValue.coerceIn(1, 1200) * 30.4167).toInt().coerceAtLeast(1)
        TermUnit.YEARS -> (termValue.coerceIn(1, 100) * 365).coerceAtLeast(1)
    }

    private fun sanitize(input: SimulationInput): SimulationInput = input.copy(
        initialAmount = input.initialAmount.coerceIn(0.0, 1_000_000_000.0),
        monthlyContribution = input.monthlyContribution.coerceIn(0.0, 100_000_000.0),
        termValue = input.termValue.coerceIn(1, 36500),
        selicRate = input.selicRate.coerceIn(0.0, 100.0),
        cdiRate = input.cdiRate.coerceIn(0.0, 100.0),
        ipcaRate = input.ipcaRate.coerceIn(-20.0, 100.0),
        trRate = input.trRate.coerceIn(0.0, 50.0),
        cdbCdiPercent = input.cdbCdiPercent.coerceIn(1.0, 500.0),
        cdbPrefixedRate = input.cdbPrefixedRate.coerceIn(0.0, 100.0),
        cdbIpcaSpread = input.cdbIpcaSpread.coerceIn(0.0, 50.0),
        lciLcaCdiPercent = input.lciLcaCdiPercent.coerceIn(1.0, 500.0),
        criCraIpcaSpread = input.criCraIpcaSpread.coerceIn(0.0, 50.0),
        tesouroSelicSpread = input.tesouroSelicSpread.coerceIn(-5.0, 20.0),
        tesouroPrefixedRate = input.tesouroPrefixedRate.coerceIn(0.0, 100.0),
        tesouroIpcaSpread = input.tesouroIpcaSpread.coerceIn(0.0, 50.0),
        fundoDiAdminFee = input.fundoDiAdminFee.coerceIn(0.0, 15.0),
        b3CustodyFee = input.b3CustodyFee.coerceIn(0.0, 5.0)
    )

    private fun formatRate(value: Double): String {
        val rounded = String.format(java.util.Locale("pt", "BR"), "%.2f", value)
        return rounded.removeSuffix(",00")
    }
}
