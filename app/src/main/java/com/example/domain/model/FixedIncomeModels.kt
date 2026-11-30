package com.example.domain.model

enum class TermUnit(val label: String, val shortLabel: String) {
    DAYS("Dias", "d"),
    MONTHS("Meses", "m"),
    YEARS("Anos", "a");

    companion object {
        fun fromNameSafe(raw: String?): TermUnit =
            entries.firstOrNull { it.name == raw } ?: MONTHS
    }
}

enum class AssetCategory(val label: String) {
    CDB("CDB"),
    LCI_LCA("LCI / LCA"),
    TESOURO("Tesouro Direto"),
    CRI_CRA("CRI / CRA"),
    FUNDO_DI("Fundo DI"),
    POUPANCA("Poupança")
}

data class SimulationInput(
    val initialAmount: Double = 10000.0,
    val monthlyContribution: Double = 500.0,
    val termValue: Int = 24,
    val termUnit: TermUnit = TermUnit.MONTHS,
    val selicRate: Double = 14.25,
    val cdiRate: Double = 14.15,
    val ipcaRate: Double = 4.50,
    val trRate: Double = 0.90,
    val cdbCdiPercent: Double = 110.0,
    val cdbPrefixedRate: Double = 14.80,
    val cdbIpcaSpread: Double = 7.40,
    val lciLcaCdiPercent: Double = 92.0,
    val criCraIpcaSpread: Double = 7.60,
    val tesouroSelicSpread: Double = 0.08,
    val tesouroPrefixedRate: Double = 14.40,
    val tesouroIpcaSpread: Double = 7.15,
    val fundoDiAdminFee: Double = 0.30,
    val b3CustodyFee: Double = 0.20
)

data class MonthlyPoint(
    val monthIndex: Int,
    val label: String,
    val totalInvested: Double,
    val grossBalance: Double,
    val netBalance: Double,
    val realNetBalance: Double,
    val totalTaxesAndFees: Double
)

data class InvestmentResult(
    val id: String,
    val name: String,
    val shortName: String,
    val category: AssetCategory,
    val rateBadge: String,
    val taxExempt: Boolean,
    val grossAmount: Double,
    val netAmount: Double,
    val realNetAmount: Double,
    val totalInvested: Double,
    val grossProfit: Double,
    val netProfit: Double,
    val irTax: Double,
    val iofTax: Double,
    val fees: Double,
    val effectiveIrRatePercent: Double,
    val nominalNetReturnPercent: Double,
    val realNetReturnPercent: Double,
    val equivalentMonthlyPercent: Double,
    val effectiveAnnualRatePercent: Double,
    val monthlySeries: List<MonthlyPoint>,
    val colorIndex: Int
)

data class SimulationComparison(
    val input: SimulationInput,
    val totalInvested: Double,
    val totalDays: Int,
    val totalMonthsExact: Double,
    val results: List<InvestmentResult>,
    val winner: InvestmentResult,
    val poupancaResult: InvestmentResult,
    val gainOverPoupanca: Double,
    val equivalentCdbForLciPercent: Double
)

data class TreasuryBondItem(
    val code: String,
    val name: String,
    val category: String,
    val annualBuyRate: Double,
    val rateDisplay: String,
    val maturityDate: String,
    val maturityYears: Double,
    val minInvestment: Double,
    val unitPrice: Double
)

data class MarketSnapshot(
    val selicRate: Double,
    val cdiRate: Double,
    val ipcaRate: Double,
    val trRate: Double,
    val referenceDate: String,
    val sourceLabel: String,
    val isLive: Boolean,
    val treasuryBonds: List<TreasuryBondItem> = emptyList(),
    val selicOverRate: Double? = null,
    val lastUpdatedMillis: Long? = null
)

data class PassiveIncomeItem(
    val id: String,
    val name: String,
    val shortName: String,
    val category: AssetCategory,
    val rateBadge: String,
    val taxExempt: Boolean,
    val annualGrossRatePercent: Double,
    val annualNetNominalRatePercent: Double,
    val monthlyNetNominalRatePercent: Double,
    val annualRealNetRatePercent: Double,
    val monthlyRealNetRatePercent: Double,
    val requiredCapitalActive: Double?,
    val requiredCapitalReal: Double?,
    val requiredCapitalNominal: Double?,
    val monthlyInflationReinvestment: Double,
    val monthlyTaxAndFeesEstimate: Double,
    val estimatedMonthsToGoal: Int?,
    val isSustainable: Boolean,
    val colorIndex: Int
)

data class PassiveIncomeComparison(
    val input: SimulationInput,
    val targetMonthlyIncome: Double,
    val preservePurchasingPower: Boolean,
    val items: List<PassiveIncomeItem>,
    val bestOption: PassiveIncomeItem?,
    val poupancaOption: PassiveIncomeItem?,
    val capitalSavedVsPoupanca: Double?
)
