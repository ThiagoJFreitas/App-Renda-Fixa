package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import com.example.ui.theme.AppIcons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.example.R
import com.example.domain.format.BrFormatters
import com.example.domain.model.InvestmentResult
import com.example.domain.model.SimulationComparison
import com.example.domain.model.SimulationInput
import com.example.domain.model.TermUnit
import com.example.ui.components.MetricPill
import com.example.ui.components.NumericInputField
import com.example.ui.components.SectionMasthead
import com.example.ui.components.assetSeriesColor
import com.example.ui.theme.NumberHeroStyle
import com.example.ui.theme.NumberLargeStyle
import com.example.ui.theme.NumberMediumStyle
import com.example.ui.theme.NumberSmallStyle
import com.example.ui.viewmodel.MarketUiState

@Composable
fun SimulatorScreen(
    input: SimulationInput,
    comparison: SimulationComparison,
    marketState: MarketUiState,
    onUpdateInput: ((SimulationInput) -> SimulationInput) -> Unit,
    onApplyQuickTerm: (Int, TermUnit) -> Unit,
    onRefreshRates: () -> Unit,
    onOpenSaveDialog: () -> Unit,
    onOpenExportPdf: () -> Unit,
    onOpenCharts: () -> Unit,
    onRunSimulation: (onComplete: () -> Unit) -> Unit = { it() },
    modifier: Modifier = Modifier
) {
    var ratesExpanded by remember { mutableStateOf(false) }
    var expandedAssetIds by remember { mutableStateOf(setOf<String>()) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Live Market Status Ribbon
            item(key = "market_ribbon") {
                MarketStatusRibbon(
                    marketState = marketState,
                    onRefreshRates = onRefreshRates
                )
            }

            // 2. Simulation Parameters Card
            item(key = "input_card") {
                SimulationInputCard(
                    input = input,
                    ratesExpanded = ratesExpanded,
                    onToggleRates = { ratesExpanded = !ratesExpanded },
                    onUpdateInput = onUpdateInput,
                    onApplyQuickTerm = onApplyQuickTerm,
                    onRunSimulation = {
                        focusManager.clearFocus()
                        onRunSimulation {
                            scope.launch {
                                listState.animateScrollToItem(2)
                            }
                        }
                    }
                )
            }

            // 3. Winner Editorial Hero Card
            item(key = "winner_hero") {
                WinnerHeroCard(
                    comparison = comparison,
                    onOpenSaveDialog = onOpenSaveDialog,
                    onOpenExportPdf = onOpenExportPdf,
                    onOpenCharts = onOpenCharts
                )
            }

            // 4. LCI/LCA Equivalence Insight
            item(key = "equivalence_insight") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Equivalência fiscal (${comparison.totalDays} dias): uma LCI/LCA a ${BrFormatters.percent(input.lciLcaCdiPercent, 1)} do CDI equivale a um CDB tributado de ${BrFormatters.percent(comparison.equivalentCdbForLciPercent, 1)} do CDI.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            // 5. Ranking Header
            item(key = "ranking_header") {
                SectionMasthead(
                    overline = "Comparativo Líquido",
                    title = "Ranking de Rentabilidade (${comparison.results.size} títulos)"
                )
            }

            // 6. Ranked Asset Cards
            itemsIndexed(
                items = comparison.results,
                key = { _, item -> item.id }
            ) { index, result ->
                val isExpanded = result.id in expandedAssetIds
                AssetRankingCard(
                    rank = index + 1,
                    result = result,
                    isWinner = index == 0,
                    isExpanded = isExpanded,
                    onToggleExpand = {
                        expandedAssetIds = if (isExpanded) {
                            expandedAssetIds - result.id
                        } else {
                            expandedAssetIds + result.id
                        }
                    }
                )
            }

            item(key = "bottom_spacer") {
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun MarketStatusRibbon(
    marketState: MarketUiState,
    onRefreshRates: () -> Unit
) {
    val snap = marketState.snapshot
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(
                                if (snap.isLive) MaterialTheme.colorScheme.tertiary
                                else MaterialTheme.colorScheme.secondary
                            )
                    )
                    Column {
                        Text(
                            text = if (snap.isLive) "Taxas ao vivo • ${snap.sourceLabel}" else snap.sourceLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Referência: ${snap.referenceDate}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onRefreshRates,
                    enabled = !marketState.isRefreshing,
                    modifier = Modifier.testTag("refresh_market_rates_button")
                ) {
                    if (marketState.isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.action_refresh_rates),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricPill(
                    label = "SELIC",
                    value = BrFormatters.percent(snap.selicRate),
                    modifier = Modifier.weight(1f)
                )
                MetricPill(
                    label = "CDI",
                    value = BrFormatters.percent(snap.cdiRate),
                    modifier = Modifier.weight(1f)
                )
                MetricPill(
                    label = "IPCA 12m",
                    value = BrFormatters.percent(snap.ipcaRate),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SimulationInputCard(
    input: SimulationInput,
    ratesExpanded: Boolean,
    onToggleRates: () -> Unit,
    onUpdateInput: ((SimulationInput) -> SimulationInput) -> Unit,
    onApplyQuickTerm: (Int, TermUnit) -> Unit,
    onRunSimulation: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionMasthead(
                overline = "Parâmetros da Aplicação",
                title = "Quanto e por quanto tempo?"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NumericInputField(
                    label = "Valor Inicial",
                    value = input.initialAmount,
                    onValueChange = { v -> onUpdateInput { it.copy(initialAmount = v.coerceAtLeast(0.0)) } },
                    prefix = "R$ ",
                    decimals = 2,
                    testTagName = "initial_amount_input",
                    modifier = Modifier.weight(1f)
                )
                NumericInputField(
                    label = "Aporte Mensal",
                    value = input.monthlyContribution,
                    onValueChange = { v -> onUpdateInput { it.copy(monthlyContribution = v.coerceAtLeast(0.0)) } },
                    prefix = "R$ ",
                    decimals = 2,
                    testTagName = "monthly_contribution_input",
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NumericInputField(
                    label = "Prazo",
                    value = input.termValue.toDouble(),
                    onValueChange = { v ->
                        onUpdateInput { it.copy(termValue = v.toInt().coerceIn(1, 36500)) }
                    },
                    decimals = 0,
                    testTagName = "term_value_input",
                    modifier = Modifier.width(96.dp)
                )

                SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1f)) {
                    TermUnit.entries.forEachIndexed { idx, unit ->
                        SegmentedButton(
                            selected = input.termUnit == unit,
                            onClick = { onUpdateInput { it.copy(termUnit = unit) } },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = idx,
                                count = TermUnit.entries.size
                            ),
                            modifier = Modifier.testTag("term_unit_${unit.name.lowercase()}")
                        ) {
                            Text(
                                text = unit.label,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }

            // Quick Horizon Presets
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val presets = listOf(
                    Triple("6 meses", 6, TermUnit.MONTHS),
                    Triple("1 ano", 1, TermUnit.YEARS),
                    Triple("2 anos", 2, TermUnit.YEARS),
                    Triple("5 anos", 5, TermUnit.YEARS),
                    Triple("10 anos", 10, TermUnit.YEARS),
                    Triple("20 anos", 20, TermUnit.YEARS)
                )
                presets.forEach { (label, v, u) ->
                    val isSelected = input.termValue == v && input.termUnit == u
                    FilterChip(
                        selected = isSelected,
                        onClick = { onApplyQuickTerm(v, u) },
                        label = { Text(label) },
                        modifier = Modifier.testTag("preset_term_${v}_${u.name.lowercase()}")
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Expandable Rates Panel
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onToggleRates)
                    .padding(vertical = 6.dp)
                    .testTag("toggle_custom_rates_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Personalizar Taxas dos Títulos e Índices",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Icon(
                    imageVector = if (ratesExpanded) AppIcons.ExpandLess else AppIcons.ExpandMore,
                    contentDescription = if (ratesExpanded) {
                        stringResource(R.string.cd_collapse_details)
                    } else {
                        stringResource(R.string.cd_expand_details)
                    },
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            AnimatedVisibility(
                visible = ratesExpanded,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Indicadores Macroeconômicos (% a.a.)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumericInputField(
                            label = "Selic",
                            value = input.selicRate,
                            onValueChange = { v -> onUpdateInput { it.copy(selicRate = v) } },
                            suffix = "%",
                            modifier = Modifier.weight(1f)
                        )
                        NumericInputField(
                            label = "CDI",
                            value = input.cdiRate,
                            onValueChange = { v -> onUpdateInput { it.copy(cdiRate = v) } },
                            suffix = "%",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumericInputField(
                            label = "IPCA",
                            value = input.ipcaRate,
                            onValueChange = { v -> onUpdateInput { it.copy(ipcaRate = v) } },
                            suffix = "%",
                            modifier = Modifier.weight(1f)
                        )
                        NumericInputField(
                            label = "TR",
                            value = input.trRate,
                            onValueChange = { v -> onUpdateInput { it.copy(trRate = v) } },
                            suffix = "%",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Bancários e Crédito Privado",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumericInputField(
                            label = "CDB % CDI",
                            value = input.cdbCdiPercent,
                            onValueChange = { v -> onUpdateInput { it.copy(cdbCdiPercent = v) } },
                            suffix = "%",
                            modifier = Modifier.weight(1f)
                        )
                        NumericInputField(
                            label = "LCI/LCA % CDI",
                            value = input.lciLcaCdiPercent,
                            onValueChange = { v -> onUpdateInput { it.copy(lciLcaCdiPercent = v) } },
                            suffix = "%",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumericInputField(
                            label = "CDB Pré a.a.",
                            value = input.cdbPrefixedRate,
                            onValueChange = { v -> onUpdateInput { it.copy(cdbPrefixedRate = v) } },
                            suffix = "%",
                            modifier = Modifier.weight(1f)
                        )
                        NumericInputField(
                            label = "CDB IPCA+",
                            value = input.cdbIpcaSpread,
                            onValueChange = { v -> onUpdateInput { it.copy(cdbIpcaSpread = v) } },
                            suffix = "%",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumericInputField(
                            label = "CRI/CRA IPCA+",
                            value = input.criCraIpcaSpread,
                            onValueChange = { v -> onUpdateInput { it.copy(criCraIpcaSpread = v) } },
                            suffix = "%",
                            modifier = Modifier.weight(1f)
                        )
                        NumericInputField(
                            label = "Fundo DI Adm",
                            value = input.fundoDiAdminFee,
                            onValueChange = { v -> onUpdateInput { it.copy(fundoDiAdminFee = v) } },
                            suffix = "%",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Tesouro Direto e Custódia B3",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumericInputField(
                            label = "Tes. Selic +",
                            value = input.tesouroSelicSpread,
                            onValueChange = { v -> onUpdateInput { it.copy(tesouroSelicSpread = v) } },
                            suffix = "%",
                            modifier = Modifier.weight(1f)
                        )
                        NumericInputField(
                            label = "Tes. Pré a.a.",
                            value = input.tesouroPrefixedRate,
                            onValueChange = { v -> onUpdateInput { it.copy(tesouroPrefixedRate = v) } },
                            suffix = "%",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumericInputField(
                            label = "Tes. IPCA+",
                            value = input.tesouroIpcaSpread,
                            onValueChange = { v -> onUpdateInput { it.copy(tesouroIpcaSpread = v) } },
                            suffix = "%",
                            modifier = Modifier.weight(1f)
                        )
                        NumericInputField(
                            label = "Custódia B3",
                            value = input.b3CustodyFee,
                            onValueChange = { v -> onUpdateInput { it.copy(b3CustodyFee = v) } },
                            suffix = "%",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Button(
                onClick = onRunSimulation,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("run_simulation_button")
            ) {
                Icon(
                    imageVector = AppIcons.Calculate,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Simular e Ver Melhor Investimento", maxLines = 1)
            }
        }
    }
}

@Composable
private fun WinnerHeroCard(
    comparison: SimulationComparison,
    onOpenSaveDialog: () -> Unit,
    onOpenExportPdf: () -> Unit,
    onOpenCharts: () -> Unit
) {
    val winner = comparison.winner
    val colorScheme = MaterialTheme.colorScheme
    val heroGradient = Brush.linearGradient(
        colors = listOf(
            colorScheme.primary,
            colorScheme.primary.copy(alpha = 0.86f)
        )
    )

    Surface(
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("winner_hero_card")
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
                    color = colorScheme.secondaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.EmojiEvents,
                            contentDescription = stringResource(R.string.cd_best_investment),
                            tint = colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "MELHOR INVESTIMENTO",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (winner.taxExempt) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = colorScheme.onPrimary.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "ISENTO DE IR",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = winner.name,
                    style = MaterialTheme.typography.headlineMedium,
                    color = colorScheme.onPrimary
                )
                Text(
                    text = winner.rateBadge,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onPrimary.copy(alpha = 0.84f)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Valor líquido estimado no resgate",
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onPrimary.copy(alpha = 0.78f)
                )
                Text(
                    text = BrFormatters.currency(winner.netAmount),
                    style = NumberHeroStyle,
                    color = colorScheme.onPrimary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HeroStatBlock(
                    label = "Total Aportado",
                    value = BrFormatters.currency(comparison.totalInvested),
                    modifier = Modifier.weight(1f)
                )
                HeroStatBlock(
                    label = "Lucro Líquido",
                    value = BrFormatters.currency(winner.netProfit),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HeroStatBlock(
                    label = "Ganho Real (IPCA)",
                    value = BrFormatters.signedPercent(winner.realNetReturnPercent),
                    modifier = Modifier.weight(1f)
                )
                HeroStatBlock(
                    label = "Acima da Poupança",
                    value = "+${BrFormatters.currency(comparison.gainOverPoupanca)}",
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onOpenSaveDialog,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.surface,
                        contentColor = colorScheme.primary
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_simulation_button")
                ) {
                    Icon(AppIcons.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Salvar", maxLines = 1)
                }

                OutlinedButton(
                    onClick = onOpenExportPdf,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = colorScheme.onPrimary
                    ),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        colorScheme.onPrimary.copy(alpha = 0.45f)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("export_pdf_button")
                ) {
                    Icon(AppIcons.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("PDF", maxLines = 1)
                }
            }

            Text(
                text = "Toque para ver evolução mês a mês nos Gráficos Interativos →",
                style = MaterialTheme.typography.labelMedium,
                color = colorScheme.onPrimary.copy(alpha = 0.9f),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenCharts)
                    .padding(vertical = 4.dp)
                    .testTag("jump_to_charts_link")
            )
        }
    }
}

@Composable
private fun HeroStatBlock(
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
            color = onPrimary.copy(alpha = 0.85f),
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
private fun AssetRankingCard(
    rank: Int,
    result: InvestmentResult,
    isWinner: Boolean,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val accent = assetSeriesColor(result.colorIndex)
    val borderColor = if (isWinner) colorScheme.primary else colorScheme.outlineVariant

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colorScheme.surface,
        tonalElevation = if (isWinner) 2.dp else 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(if (isWinner) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onToggleExpand)
            .testTag("ranking_card_${result.id}")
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
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (isWinner) colorScheme.primary else accent.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "#$rank",
                        style = NumberSmallStyle,
                        fontWeight = FontWeight.Bold,
                        color = if (isWinner) colorScheme.onPrimary else accent
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = result.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = result.rateBadge,
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        if (result.taxExempt) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = colorScheme.primaryContainer,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            ) {
                                Text(
                                    text = "Isento IR",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colorScheme.onPrimaryContainer,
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
                        text = BrFormatters.currency(result.netAmount),
                        style = NumberLargeStyle,
                        color = if (isWinner) colorScheme.primary else colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "Real ${BrFormatters.signedPercent(result.realNetReturnPercent)}",
                        style = NumberSmallStyle,
                        color = if (result.realNetReturnPercent >= 0) colorScheme.primary else colorScheme.error,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Icon(
                    imageVector = if (isExpanded) AppIcons.ExpandLess else AppIcons.ExpandMore,
                    contentDescription = if (isExpanded) {
                        stringResource(R.string.cd_collapse_details)
                    } else {
                        stringResource(R.string.cd_expand_details)
                    },
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider(color = colorScheme.outlineVariant)
                    DetailRow("Valor Bruto", BrFormatters.currency(result.grossAmount))
                    DetailRow("Total Investido", BrFormatters.currency(result.totalInvested))
                    DetailRow(
                        "Imposto de Renda (${BrFormatters.percent(result.effectiveIrRatePercent, 1)})",
                        if (result.irTax <= 0.01) "Isento" else "-${BrFormatters.currency(result.irTax)}"
                    )
                    if (result.iofTax > 0.01) {
                        DetailRow("IOF (< 30 dias)", "-${BrFormatters.currency(result.iofTax)}")
                    }
                    if (result.fees > 0.01) {
                        DetailRow("Custódia B3", "-${BrFormatters.currency(result.fees)}")
                    }
                    DetailRow("Lucro Líquido", BrFormatters.currency(result.netProfit), highlight = true)
                    DetailRow(
                        "Rentabilidade Líquida Nominal",
                        "${BrFormatters.signedPercent(result.nominalNetReturnPercent)} (${BrFormatters.percent(result.equivalentMonthlyPercent)} a.m.)"
                    )
                    DetailRow(
                        "Poder de Compra Real (hoje)",
                        BrFormatters.currency(result.realNetAmount)
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String, highlight: Boolean = false) {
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
