package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.engine.FixedIncomeCalculator
import com.example.domain.format.BrFormatters
import com.example.domain.model.TreasuryBondItem
import com.example.ui.components.SectionMasthead
import com.example.ui.theme.NumberLargeStyle
import com.example.ui.theme.NumberMediumStyle
import com.example.ui.theme.NumberSmallStyle
import com.example.ui.viewmodel.MarketUiState

@Composable
fun MarketRatesScreen(
    marketState: MarketUiState,
    onRefreshRates: () -> Unit,
    onApplyBondToSimulator: (TreasuryBondItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val snapshot = marketState.snapshot
    var selectedCategory by remember { mutableStateOf("Todos") }
    val categories = listOf("Todos", "Tesouro Selic", "Tesouro Prefixado", "Tesouro IPCA+")

    val filteredBonds = remember(snapshot.treasuryBonds, selectedCategory) {
        if (selectedCategory == "Todos") snapshot.treasuryBonds
        else snapshot.treasuryBonds.filter { it.category == selectedCategory }
    }

    val poupancaAnnual = FixedIncomeCalculator.calculatePoupancaAnnualRate(
        snapshot.selicRate,
        snapshot.trRate
    ) * 100.0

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
            item(key = "macro_header") {
                SectionMasthead(
                    overline = "Indicadores Oficiais",
                    title = "Taxas de Mercado Brasil",
                    trailing = {
                        OutlinedButton(
                            onClick = onRefreshRates,
                            enabled = !marketState.isRefreshing,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("market_tab_refresh_button")
                        ) {
                            if (marketState.isRefreshing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = stringResource(R.string.action_refresh_rates),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Text("Atualizar")
                        }
                    }
                )
            }

            if (marketState.errorMessage != null) {
                item(key = "market_error") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloudOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = marketState.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            item(key = "macro_grid") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val selicSubtitle = snapshot.selicOverRate?.let { over ->
                            "Over ${BrFormatters.percent(over)} • BCB 432/1178"
                        } ?: "Copom • BCB Série 432"
                        MacroRateCard(
                            title = "Taxa Selic Meta",
                            subtitle = selicSubtitle,
                            value = BrFormatters.percent(snapshot.selicRate) + " a.a.",
                            highlight = true,
                            modifier = Modifier.weight(1f)
                        )
                        MacroRateCard(
                            title = "Taxa CDI (DI)",
                            subtitle = "B3 • BCB Série 4389",
                            value = BrFormatters.percent(snapshot.cdiRate) + " a.a.",
                            highlight = false,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MacroRateCard(
                            title = "IPCA (12 meses)",
                            subtitle = "IBGE • BCB Série 13522",
                            value = BrFormatters.percent(snapshot.ipcaRate) + " a.a.",
                            highlight = false,
                            modifier = Modifier.weight(1f)
                        )
                        MacroRateCard(
                            title = "Poupança Anual",
                            subtitle = "TR ${BrFormatters.percent(snapshot.trRate)} • BCB 7811",
                            value = BrFormatters.percent(poupancaAnnual) + " a.a.",
                            highlight = false,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    val syncTimeSuffix = remember(snapshot.lastUpdatedMillis) {
                        snapshot.lastUpdatedMillis?.let { ts ->
                            val timeStr = java.text.SimpleDateFormat("HH:mm", java.util.Locale("pt", "BR"))
                                .format(java.util.Date(ts))
                            " • Atualizado às $timeStr"
                        }.orEmpty()
                    }
                    Text(
                        text = "Fonte ativa: ${snapshot.sourceLabel} • Ref.: ${snapshot.referenceDate}$syncTimeSuffix",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item(key = "bonds_header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SectionMasthead(
                        overline = "Tesouro Nacional / B3",
                        title = "Títulos Públicos Disponíveis"
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categories.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat) },
                                modifier = Modifier.testTag("bond_filter_${cat.lowercase().replace(" ", "_")}")
                            )
                        }
                    }
                }
            }

            if (filteredBonds.isEmpty()) {
                item(key = "bonds_empty") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (marketState.isRefreshing) {
                                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                                Text(
                                    text = "Buscando títulos públicos do Tesouro Nacional…",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            } else if (snapshot.treasuryBonds.isNotEmpty() && selectedCategory != "Todos") {
                                Icon(
                                    imageVector = Icons.Filled.AccountBalance,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = "Nenhum título disponível em $selectedCategory",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                OutlinedButton(onClick = { selectedCategory = "Todos" }) {
                                    Text("Ver todos os títulos")
                                }
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.AccountBalance,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(34.dp)
                                )
                                Text(
                                    text = "Títulos do Tesouro Direto indisponíveis no momento",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Não foi possível baixar a grade de títulos públicos agora. Toque abaixo para tentar novamente ou edite as taxas livremente no Simulador.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(
                                    onClick = onRefreshRates,
                                    enabled = !marketState.isRefreshing
                                ) {
                                    Text("Tentar novamente")
                                }
                            }
                        }
                    }
                }
            } else {
                items(items = filteredBonds, key = { "${it.code}_${it.name}" }) { bond ->
                    TreasuryBondCard(
                        bond = bond,
                        onApply = { onApplyBondToSimulator(bond) }
                    )
                }
            }

            item(key = "market_bottom_spacer") {
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun MacroRateCard(
    title: String,
    subtitle: String,
    value: String,
    highlight: Boolean,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (highlight) cs.primaryContainer else cs.surface,
        modifier = modifier.border(
            1.dp,
            if (highlight) cs.primary.copy(alpha = 0.35f) else cs.outlineVariant,
            RoundedCornerShape(16.dp)
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = if (highlight) cs.onPrimaryContainer else cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = NumberLargeStyle,
                color = if (highlight) cs.onPrimaryContainer else cs.primary,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (highlight) cs.onPrimaryContainer.copy(alpha = 0.8f) else cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TreasuryBondCard(
    bond: TreasuryBondItem,
    onApply: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cs.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, cs.outlineVariant, RoundedCornerShape(16.dp))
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bond.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.onSurface
                    )
                    Text(
                        text = "Vencimento: ${bond.maturityDate}",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = cs.primaryContainer
                ) {
                    Text(
                        text = bond.rateDisplay,
                        style = NumberMediumStyle,
                        fontWeight = FontWeight.Bold,
                        color = cs.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Investimento mínimo: ${BrFormatters.currency(bond.minInvestment)}",
                        style = NumberSmallStyle,
                        color = cs.onSurfaceVariant
                    )
                    if (bond.unitPrice > 0.0) {
                        Text(
                            text = "Preço unitário: ${BrFormatters.currency(bond.unitPrice)}",
                            style = NumberSmallStyle,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
                Button(
                    onClick = onApply,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("apply_bond_${bond.code}")
                ) {
                    Text("Simular")
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = stringResource(R.string.cd_apply_bond),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
