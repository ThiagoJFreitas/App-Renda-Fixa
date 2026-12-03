package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.format.BrFormatters
import com.example.domain.model.InvestmentResult
import com.example.domain.model.SimulationComparison
import com.example.ui.components.SectionMasthead
import com.example.ui.components.assetSeriesColor
import com.example.ui.theme.NumberLargeStyle
import com.example.ui.theme.NumberMediumStyle
import com.example.ui.theme.NumberSmallStyle
import kotlin.math.roundToInt

@Composable
fun ChartsScreen(
    comparison: SimulationComparison,
    selectedAssetIds: Set<String>,
    showRealValues: Boolean,
    onToggleSeries: (String) -> Unit,
    onSetShowRealValues: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeSeries = remember(comparison, selectedAssetIds) {
        comparison.results.filter { it.id in selectedAssetIds }.ifEmpty {
            listOf(comparison.winner)
        }
    }
    val pointCount = activeSeries.firstOrNull()?.monthlySeries?.size ?: 1
    var inspectedIndex by remember(pointCount) { mutableIntStateOf((pointCount - 1).coerceAtLeast(0)) }
    var donutAssetId by remember(comparison.winner.id) { mutableStateOf(comparison.winner.id) }
    val donutAsset = comparison.results.firstOrNull { it.id == donutAssetId } ?: comparison.winner

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 1. Evolution Line Chart Section
            item(key = "line_chart_card") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        SectionMasthead(
                            overline = "Evolução Patrimonial",
                            title = "Crescimento ao Longo do Tempo"
                        )

                        // Nominal vs Real toggle
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = !showRealValues,
                                onClick = { onSetShowRealValues(false) },
                                shape = SegmentedButtonDefaults.itemShape(0, 2),
                                modifier = Modifier.testTag("chart_mode_nominal")
                            ) {
                                Text("Valor Nominal")
                            }
                            SegmentedButton(
                                selected = showRealValues,
                                onClick = { onSetShowRealValues(true) },
                                shape = SegmentedButtonDefaults.itemShape(1, 2),
                                modifier = Modifier.testTag("chart_mode_real")
                            ) {
                                Text("Corrigido (IPCA)")
                            }
                        }

                        // Asset Filter Chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            comparison.results.forEach { res ->
                                val selected = res.id in selectedAssetIds
                                val seriesColor = assetSeriesColor(res.colorIndex)
                                FilterChip(
                                    selected = selected,
                                    onClick = { onToggleSeries(res.id) },
                                    label = { Text(res.shortName, style = MaterialTheme.typography.labelMedium) },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(seriesColor)
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = seriesColor.copy(alpha = 0.16f)
                                    ),
                                    modifier = Modifier.testTag("chart_chip_${res.id}")
                                )
                            }
                        }

                        // Interactive Scrubbing Tooltip
                        val safeIdx = inspectedIndex.coerceIn(0, (pointCount - 1).coerceAtLeast(0))
                        val inspectedLabel = activeSeries.firstOrNull()?.monthlySeries?.getOrNull(safeIdx)?.label ?: ""
                        val inspectedInvested = activeSeries.firstOrNull()?.monthlySeries?.getOrNull(safeIdx)?.totalInvested ?: 0.0

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Período: $inspectedLabel (arraste)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Aportado: ${BrFormatters.currencyCompact(inspectedInvested)}",
                                        style = NumberSmallStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                activeSeries.forEach { res ->
                                    val pt = res.monthlySeries.getOrNull(safeIdx)
                                    val value = if (showRealValues) pt?.realNetBalance ?: 0.0 else pt?.netBalance ?: 0.0
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(assetSeriesColor(res.colorIndex))
                                            )
                                            Text(
                                                text = res.name,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        Text(
                                            text = BrFormatters.currency(value),
                                            style = NumberSmallStyle,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        // Multi-Series Line Canvas with touch/drag scrubbing
                        InteractiveEvolutionCanvas(
                            series = activeSeries,
                            showRealValues = showRealValues,
                            inspectedIndex = safeIdx,
                            onInspectIndex = { inspectedIndex = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(230.dp)
                                .testTag("evolution_line_chart_canvas")
                        )
                    }
                }
            }

            // 2. Horizontal Bar Comparison Chart (Net Yield vs Tax)
            item(key = "bar_comparison_card") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SectionMasthead(
                            overline = "Comparativo Direto",
                            title = "Lucro Líquido por Título"
                        )
                        Text(
                            text = "Barra cheia indica lucro líquido; trecho tracejado representa o imposto/custódia retido.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        val maxGrossProfit = comparison.results
                            .maxOfOrNull { it.grossProfit }
                            ?.coerceAtLeast(1.0) ?: 1.0

                        comparison.results.forEachIndexed { idx, res ->
                            val netRatio = (res.netProfit.coerceAtLeast(0.0) / maxGrossProfit)
                                .toFloat().coerceIn(0.02f, 1f)
                            val totalCosts = res.irTax + res.iofTax + res.fees
                            val grossRatio = ((res.netProfit.coerceAtLeast(0.0) + totalCosts) / maxGrossProfit)
                                .toFloat().coerceIn(netRatio, 1f)

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${idx + 1}. ${res.name}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "+${BrFormatters.currency(res.netProfit)}",
                                        style = NumberSmallStyle,
                                        fontWeight = FontWeight.Bold,
                                        color = if (idx == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                val barColor = if (idx == 0) MaterialTheme.colorScheme.primary else assetSeriesColor(res.colorIndex)
                                val taxColor = MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                                val trackColor = MaterialTheme.colorScheme.surfaceContainer

                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(14.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                ) {
                                    drawRect(color = trackColor, size = size)
                                    drawRect(
                                        color = taxColor,
                                        size = Size(size.width * grossRatio, size.height)
                                    )
                                    drawRect(
                                        color = barColor,
                                        size = Size(size.width * netRatio, size.height)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Composition Donut Breakdown
            item(key = "composition_donut_card") {
                CompositionBreakdownCard(
                    comparison = comparison,
                    selectedAsset = donutAsset,
                    onSelectAsset = { donutAssetId = it }
                )
            }

            item(key = "charts_bottom_spacer") {
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun InteractiveEvolutionCanvas(
    series: List<InvestmentResult>,
    showRealValues: Boolean,
    inspectedIndex: Int,
    onInspectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val investedColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    val guideColor = MaterialTheme.colorScheme.secondary
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val pointCount = series.firstOrNull()?.monthlySeries?.size ?: 1

    val allValues = series.flatMap { res ->
        res.monthlySeries.map { if (showRealValues) it.realNetBalance else it.netBalance }
    } + (series.firstOrNull()?.monthlySeries?.map { it.totalInvested } ?: emptyList())

    val minVal = (allValues.minOrNull() ?: 0.0).coerceAtLeast(0.0)
    val maxVal = (allValues.maxOrNull() ?: 1.0).coerceAtLeast(minVal + 1.0)
    val span = (maxVal - minVal).coerceAtLeast(1.0)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Topo: ${BrFormatters.currencyCompact(maxVal)}",
                style = NumberSmallStyle,
                color = labelColor
            )
            Text(
                text = "Base: ${BrFormatters.currencyCompact(minVal)}",
                style = NumberSmallStyle,
                color = labelColor
            )
        }

        Canvas(
            modifier = modifier
                .pointerInput(pointCount) {
                    detectTapGestures { offset ->
                        if (pointCount > 1 && size.width > 0) {
                            val ratio = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            onInspectIndex((ratio * (pointCount - 1)).roundToInt())
                        }
                    }
                }
                .pointerInput(pointCount) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        if (pointCount > 1 && size.width > 0) {
                            val ratio = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            onInspectIndex((ratio * (pointCount - 1)).roundToInt())
                        }
                    }
                }
        ) {
            val padTop = 14f
            val padBottom = 14f
            val padHoriz = 10f
            val plotW = (size.width - padHoriz * 2).coerceAtLeast(1f)
            val plotH = (size.height - padTop - padBottom).coerceAtLeast(1f)

            fun xFor(idx: Int): Float = if (pointCount <= 1) padHoriz else {
                padHoriz + (idx.toFloat() / (pointCount - 1).toFloat()) * plotW
            }

            fun yFor(value: Double): Float {
                val norm = ((value - minVal) / span).toFloat().coerceIn(0f, 1f)
                return padTop + plotH * (1f - norm)
            }

            // Horizontal gridlines
            for (g in 0..4) {
                val gy = padTop + (g / 4f) * plotH
                drawLine(
                    color = gridColor,
                    start = Offset(padHoriz, gy),
                    end = Offset(size.width - padHoriz, gy),
                    strokeWidth = 1f
                )
            }

            // Dashed total invested baseline
            val baseSeries = series.firstOrNull()?.monthlySeries.orEmpty()
            if (baseSeries.size > 1) {
                val investedPath = Path()
                baseSeries.forEachIndexed { idx, pt ->
                    val x = xFor(idx)
                    val y = yFor(pt.totalInvested)
                    if (idx == 0) investedPath.moveTo(x, y) else investedPath.lineTo(x, y)
                }
                drawPath(
                    path = investedPath,
                    color = investedColor,
                    style = Stroke(
                        width = 3f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                )
            }

            // Asset curves
            series.forEach { res ->
                val color = assetSeriesColor(res.colorIndex)
                val path = Path()
                res.monthlySeries.forEachIndexed { idx, pt ->
                    val v = if (showRealValues) pt.realNetBalance else pt.netBalance
                    val x = xFor(idx)
                    val y = yFor(v)
                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    color = color,
                    style = Stroke(
                        width = 6f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }

            // Vertical scrub indicator + dots
            val scrubX = xFor(inspectedIndex.coerceIn(0, (pointCount - 1).coerceAtLeast(0)))
            drawLine(
                color = guideColor,
                start = Offset(scrubX, padTop),
                end = Offset(scrubX, size.height - padBottom),
                strokeWidth = 2.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
            )
            series.forEach { res ->
                val pt = res.monthlySeries.getOrNull(inspectedIndex) ?: return@forEach
                val v = if (showRealValues) pt.realNetBalance else pt.netBalance
                val dotY = yFor(v)
                drawCircle(
                    color = Color.White,
                    radius = 9f,
                    center = Offset(scrubX, dotY)
                )
                drawCircle(
                    color = assetSeriesColor(res.colorIndex),
                    radius = 6f,
                    center = Offset(scrubX, dotY)
                )
            }
        }

        val firstLabel = series.firstOrNull()?.monthlySeries?.firstOrNull()?.label ?: "Início"
        val midIdx = (pointCount / 2).coerceIn(0, (pointCount - 1).coerceAtLeast(0))
        val midLabel = series.firstOrNull()?.monthlySeries?.getOrNull(midIdx)?.label ?: ""
        val endLabel = series.firstOrNull()?.monthlySeries?.lastOrNull()?.label ?: ""
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(firstLabel, style = MaterialTheme.typography.labelSmall, color = labelColor)
            Text(midLabel, style = MaterialTheme.typography.labelSmall, color = labelColor)
            Text(endLabel, style = MaterialTheme.typography.labelSmall, color = labelColor)
        }
    }
}

@Composable
private fun CompositionBreakdownCard(
    comparison: SimulationComparison,
    selectedAsset: InvestmentResult,
    onSelectAsset: (String) -> Unit
) {
    val totalCosts = selectedAsset.irTax + selectedAsset.iofTax + selectedAsset.fees
    val grossTotal = selectedAsset.grossAmount.coerceAtLeast(1.0)
    val investedRatio = (selectedAsset.totalInvested / grossTotal).toFloat().coerceIn(0f, 1f)
    val netProfitRatio = (selectedAsset.netProfit.coerceAtLeast(0.0) / grossTotal).toFloat().coerceIn(0f, 1f)
    val taxRatio = (totalCosts / grossTotal).toFloat().coerceIn(0f, 1f)

    val investedColor = MaterialTheme.colorScheme.outline
    val profitColor = MaterialTheme.colorScheme.primary
    val taxColor = MaterialTheme.colorScheme.error

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionMasthead(
                overline = "Composição do Resgate",
                title = "Capital, Lucro e Impostos"
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                comparison.results.forEach { res ->
                    FilterChip(
                        selected = res.id == selectedAsset.id,
                        onClick = { onSelectAsset(res.id) },
                        label = { Text(res.shortName, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Box(
                    modifier = Modifier.size(146.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeW = 24.dp.toPx()
                        val inset = strokeW / 2f
                        val arcSize = Size(size.width - strokeW, size.height - strokeW)
                        val topLeft = Offset(inset, inset)
                        var startAngle = -90f

                        val slices = listOf(
                            investedRatio to investedColor,
                            netProfitRatio to profitColor,
                            taxRatio to taxColor
                        )
                        slices.forEach { (ratio, color) ->
                            val sweep = ratio * 360f
                            if (sweep > 0.5f) {
                                drawArc(
                                    color = color,
                                    startAngle = startAngle,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                                )
                                startAngle += sweep
                            }
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Líquido",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = BrFormatters.currencyCompact(selectedAsset.netAmount),
                            style = NumberMediumStyle,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DonutLegendRow(
                        color = investedColor,
                        label = "Total Aportado",
                        amount = BrFormatters.currency(selectedAsset.totalInvested),
                        percent = BrFormatters.percent(investedRatio * 100.0, 1)
                    )
                    DonutLegendRow(
                        color = profitColor,
                        label = "Lucro Líquido",
                        amount = BrFormatters.currency(selectedAsset.netProfit),
                        percent = BrFormatters.percent(netProfitRatio * 100.0, 1)
                    )
                    DonutLegendRow(
                        color = taxColor,
                        label = "IR + IOF + Taxas",
                        amount = if (totalCosts <= 0.01) "Isento" else BrFormatters.currency(totalCosts),
                        percent = BrFormatters.percent(taxRatio * 100.0, 1)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Rentabilidade Real (acima do IPCA)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = BrFormatters.signedPercent(selectedAsset.realNetReturnPercent),
                    style = NumberLargeStyle,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun DonutLegendRow(
    color: Color,
    label: String,
    amount: String,
    percent: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "$label ($percent)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = amount,
                style = NumberMediumStyle,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
