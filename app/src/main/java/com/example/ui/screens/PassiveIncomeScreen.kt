package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.format.BrFormatters
import com.example.domain.model.PassiveIncomeComparison
import com.example.domain.model.PassiveIncomeItem
import com.example.ui.components.NumericInputField
import com.example.ui.components.SectionMasthead
import com.example.ui.components.assetSeriesColor
import com.example.ui.theme.NumberHeroStyle
import com.example.ui.theme.NumberLargeStyle
import com.example.ui.theme.NumberMediumStyle
import com.example.ui.theme.NumberSmallStyle

@Composable
fun PassiveIncomeScreen(
    comparison: PassiveIncomeComparison,
    onUpdateTargetMonthlyIncome: (Double) -> Unit,
    onSetPreservePurchasingPower: (Boolean) -> Unit,
    onSimulateRequiredCapital: (PassiveIncomeItem) -> Unit,
    modifier: Modifier = Modifier
) {
    var expandedAssetIds by remember { mutableStateOf(setOf<String>()) }
    val maxRequiredCapital = remember(comparison.items) {
        comparison.items.mapNotNull { it.requiredCapitalActive }.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Target Income Input Card
            item(key = "passive_income_input") {
                TargetIncomeInputCard(
                    targetMonthlyIncome = comparison.targetMonthlyIncome,
                    preservePurchasingPower = comparison.preservePurchasingPower,
                    ipcaRate = comparison.input.ipcaRate,
                    onUpdateTarget = onUpdateTargetMonthlyIncome,
                    onSetPreservePurchasingPower = onSetPreservePurchasingPower
                )
            }

            // 2. Best Option Hero Card
            item(key = "passive_income_hero") {
                val best = comparison.bestOption
                if (best != null && best.requiredCapitalActive != null) {
                    PassiveIncomeHeroCard(
                        comparison = comparison,
                        best = best,
                        onSimulateBest = { onSimulateRequiredCapital(best) }
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = "Com as taxas atuais e o IPCA informado, nenhum título gera ganho real positivo. Ajuste as taxas no Simulador ou alterne para o modo Nominal.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            // 3. Ranking Section Masthead
            item(key = "passive_income_ranking_header") {
                SectionMasthead(
                    overline = "Cálculo Inverso (${comparison.items.size} títulos)",
                    title = "Patrimônio Necessário por Título"
                )
            }

            // 4. Ranked Asset Cards (Lowest required capital first)
            itemsIndexed(
                items = comparison.items,
                key = { _, item -> item.id }
            ) { index, item ->
                val isExpanded = item.id in expandedAssetIds
                PassiveIncomeAssetCard(
                    rank = index + 1,
                    item = item,
                    bestCapital = comparison.bestOption?.requiredCapitalActive,
                    maxCapital = maxRequiredCapital,
                    preservePurchasingPower = comparison.preservePurchasingPower,
                    isBest = index == 0 && item.isSustainable,
                    isExpanded = isExpanded,
                    onToggleExpand = {
                        expandedAssetIds = if (isExpanded) {
                            expandedAssetIds - item.id
                        } else {
                            expandedAssetIds + item.id
                        }
                    },
                    onSimulate = { onSimulateRequiredCapital(item) }
                )
            }

            item(key = "passive_income_bottom_spacer") {
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun TargetIncomeInputCard(
    targetMonthlyIncome: Double,
    preservePurchasingPower: Boolean,
    ipcaRate: Double,
    onUpdateTarget: (Double) -> Unit,
    onSetPreservePurchasingPower: (Boolean) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cs.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, cs.outlineVariant, RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionMasthead(
                overline = "Independência Financeira",
                title = "Quanto quer receber por mês?"
            )

            NumericInputField(
                label = "Renda Mensal Líquida Desejada",
                value = targetMonthlyIncome,
                onValueChange = { v -> onUpdateTarget(v.coerceAtLeast(0.0)) },
                prefix = "R$ ",
                decimals = 2,
                testTagName = "target_monthly_income_input",
                modifier = Modifier.fillMaxWidth()
            )

            // Quick Monthly Income Presets
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val presets = listOf(
                    "R$ 2 mil" to 2000.0,
                    "R$ 3 mil" to 3000.0,
                    "R$ 5 mil" to 5000.0,
                    "R$ 10 mil" to 10000.0,
                    "R$ 15 mil" to 15000.0,
                    "R$ 20 mil" to 20000.0
                )
                presets.forEach { (label, amount) ->
                    val selected = kotlin.math.abs(targetMonthlyIncome - amount) < 1.0
                    FilterChip(
                        selected = selected,
                        onClick = { onUpdateTarget(amount) },
                        label = { Text(label) },
                        modifier = Modifier.testTag("income_preset_${amount.toInt()}")
                    )
                }
            }

            // Real vs Nominal mode toggle
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = preservePurchasingPower,
                    onClick = { onSetPreservePurchasingPower(true) },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    modifier = Modifier.testTag("passive_mode_real")
                ) {
                    Text("Preservar IPCA", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                }
                SegmentedButton(
                    selected = !preservePurchasingPower,
                    onClick = { onSetPreservePurchasingPower(false) },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    modifier = Modifier.testTag("passive_mode_nominal")
                ) {
                    Text("Rendimento Nominal", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = cs.secondaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = cs.onSecondaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (preservePurchasingPower) {
                            "Modo Real: usa o ganho líquido acima do IPCA (${BrFormatters.percent(ipcaRate)} a.a.) e IR de 15%. Você saca a renda e reinveste a inflação para nunca perder poder de compra."
                        } else {
                            "Modo Nominal: calcula quanto investir para sacar todo o rendimento líquido mensal (IR de 15%), sem reinvestir a inflação (${BrFormatters.percent(ipcaRate)} a.a.)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSecondaryContainer
                    )
                }
            }
        }
    }
}

@Composable
private fun PassiveIncomeHeroCard(
    comparison: PassiveIncomeComparison,
    best: PassiveIncomeItem,
    onSimulateBest: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val heroGradient = Brush.linearGradient(
        colors = listOf(cs.primary, cs.primary.copy(alpha = 0.86f))
    )
    val requiredCapital = best.requiredCapitalActive ?: 0.0
    val activeMonthlyRate = if (comparison.preservePurchasingPower) {
        best.monthlyRealNetRatePercent
    } else {
        best.monthlyNetNominalRatePercent
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("passive_income_hero_card")
    ) {
        Column(
            modifier = Modifier
                .background(heroGradient)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = cs.secondaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = stringResource(R.string.cd_best_investment),
                            tint = cs.onSecondaryContainer,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "MENOR CAPITAL NECESSÁRIO",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSecondaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (best.taxExempt) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = cs.onPrimary.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "ISENTO DE IR",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = best.name,
                    style = MaterialTheme.typography.headlineMedium,
                    color = cs.onPrimary
                )
                Text(
                    text = best.rateBadge,
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onPrimary.copy(alpha = 0.84f)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (comparison.preservePurchasingPower) {
                        "Patrimônio necessário hoje (protegido do IPCA)"
                    } else {
                        "Patrimônio necessário hoje (rendimento nominal)"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.onPrimary.copy(alpha = 0.8f)
                )
                Text(
                    text = BrFormatters.currency(requiredCapital),
                    style = NumberHeroStyle,
                    color = cs.onPrimary,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PassiveHeroStat(
                    label = "Renda Mensal Líquida",
                    value = BrFormatters.currency(comparison.targetMonthlyIncome),
                    modifier = Modifier.weight(1f)
                )
                PassiveHeroStat(
                    label = if (comparison.preservePurchasingPower) "Taxa Real Mensal" else "Taxa Líq. Mensal",
                    value = "${BrFormatters.percent(activeMonthlyRate)} a.m.",
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PassiveHeroStat(
                    label = "Renda Anual Líquida",
                    value = BrFormatters.currency(comparison.targetMonthlyIncome * 12.0),
                    modifier = Modifier.weight(1f)
                )
                PassiveHeroStat(
                    label = "Economia vs Poupança",
                    value = comparison.capitalSavedVsPoupanca?.let { BrFormatters.currencyCompact(it) } ?: "N/D",
                    modifier = Modifier.weight(1f)
                )
            }

            best.estimatedMonthsToGoal?.let { months ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = cs.onPrimary.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = cs.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (months == 0) {
                                "Seu saldo inicial do Simulador já atinge esse patrimônio."
                            } else {
                                "Com seu aporte atual do Simulador (${BrFormatters.currencyCompact(comparison.input.monthlyContribution)}/mês): ~${formatDuration(months)}."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onPrimary
                        )
                    }
                }
            }

            Button(
                onClick = onSimulateBest,
                colors = ButtonDefaults.buttonColors(
                    containerColor = cs.surface,
                    contentColor = cs.primary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("simulate_best_passive_capital_button")
            ) {
                Text("Simular este patrimônio no Simulador", maxLines = 1)
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun PassiveHeroStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(onPrimary.copy(alpha = 0.12f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = onPrimary.copy(alpha = 0.82f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = NumberMediumStyle,
            color = onPrimary,
            maxLines = 1,
            softWrap = false
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PassiveIncomeAssetCard(
    rank: Int,
    item: PassiveIncomeItem,
    bestCapital: Double?,
    maxCapital: Double,
    preservePurchasingPower: Boolean,
    isBest: Boolean,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onSimulate: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val accent = assetSeriesColor(item.colorIndex)
    val borderColor = if (isBest) cs.primary else cs.outlineVariant
    val activeCapital = item.requiredCapitalActive
    val activeMonthlyRate = if (preservePurchasingPower) {
        item.monthlyRealNetRatePercent
    } else {
        item.monthlyNetNominalRatePercent
    }
    val barFraction = if (activeCapital != null && maxCapital > 0.0) {
        (activeCapital / maxCapital).toFloat().coerceIn(0.08f, 1f)
    } else {
        1f
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cs.surface,
        tonalElevation = if (isBest) 2.dp else 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(if (isBest) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onToggleExpand)
            .testTag("passive_card_${item.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(if (isBest) cs.primary else accent.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "#$rank",
                        style = NumberSmallStyle,
                        fontWeight = FontWeight.Bold,
                        color = if (isBest) cs.onPrimary else accent
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = item.rateBadge,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        if (item.taxExempt) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = cs.primaryContainer,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            ) {
                                Text(
                                    text = "Isento IR",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onPrimaryContainer,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = activeCapital?.let { BrFormatters.currencyCompact(it) } ?: "Abaixo IPCA",
                        style = NumberLargeStyle,
                        color = when {
                            activeCapital == null -> cs.error
                            isBest -> cs.primary
                            else -> cs.onSurface
                        },
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "${BrFormatters.percent(activeMonthlyRate)} a.m.",
                        style = NumberSmallStyle,
                        color = if (activeMonthlyRate > 0) cs.primary else cs.error,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Icon(
                    imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (isExpanded) {
                        stringResource(R.string.cd_collapse_details)
                    } else {
                        stringResource(R.string.cd_expand_details)
                    },
                    tint = cs.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Relative capital bar (shorter bar = less capital needed = better)
            if (activeCapital != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(cs.surfaceContainer)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(barFraction)
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (isBest) cs.primary else accent.copy(alpha = 0.72f))
                    )
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider(color = cs.outlineVariant)
                    PassiveDetailRow(
                        label = "Patrimônio exato (Preservando IPCA)",
                        value = item.requiredCapitalReal?.let { BrFormatters.currency(it) } ?: "Inviável (taxa real <= 0)",
                        highlight = preservePurchasingPower && item.requiredCapitalReal != null
                    )
                    PassiveDetailRow(
                        label = "Patrimônio exato (Modo Nominal)",
                        value = item.requiredCapitalNominal?.let { BrFormatters.currency(it) } ?: "N/D",
                        highlight = !preservePurchasingPower && item.requiredCapitalNominal != null
                    )
                    PassiveDetailRow(
                        label = "Taxa Líquida Anual Nominal",
                        value = "${BrFormatters.percent(item.annualNetNominalRatePercent)} a.a."
                    )
                    PassiveDetailRow(
                        label = "Taxa Real Líquida Anual",
                        value = "${BrFormatters.signedPercent(item.annualRealNetRatePercent)} a.a."
                    )
                    if (preservePurchasingPower && item.monthlyInflationReinvestment > 0.01) {
                        PassiveDetailRow(
                            label = "Reinvestimento mensal p/ inflação",
                            value = BrFormatters.currency(item.monthlyInflationReinvestment)
                        )
                    }
                    PassiveDetailRow(
                        label = "IR e taxas mensais estimadas",
                        value = if (item.monthlyTaxAndFeesEstimate <= 0.01) {
                            "Isento"
                        } else {
                            BrFormatters.currency(item.monthlyTaxAndFeesEstimate)
                        }
                    )
                    if (activeCapital != null && bestCapital != null && activeCapital > bestCapital + 1.0) {
                        PassiveDetailRow(
                            label = "Capital extra vs 1º colocado",
                            value = "+${BrFormatters.currency(activeCapital - bestCapital)}"
                        )
                    }
                    item.estimatedMonthsToGoal?.let { months ->
                        PassiveDetailRow(
                            label = "Tempo estimado com aportes atuais",
                            value = if (months == 0) "Meta atingida" else formatDuration(months)
                        )
                    }
                    if (activeCapital != null) {
                        Spacer(Modifier.height(2.dp))
                        OutlinedButton(
                            onClick = onSimulate,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("simulate_passive_${item.id}")
                        ) {
                            Text("Simular este patrimônio no Simulador")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PassiveDetailRow(
    label: String,
    value: String,
    highlight: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            style = NumberSmallStyle,
            fontWeight = if (highlight) FontWeight.Bold else FontWeight.Medium,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false
        )
    }
}

private fun formatDuration(totalMonths: Int): String {
    val years = totalMonths / 12
    val months = totalMonths % 12
    return when {
        years == 0 -> "$months ${if (months == 1) "mês" else "meses"}"
        months == 0 -> "$years ${if (years == 1) "ano" else "anos"}"
        else -> "$years ${if (years == 1) "ano" else "anos"} e $months ${if (months == 1) "mês" else "meses"}"
    }
}
