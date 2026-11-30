package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.domain.format.BrFormatters
import com.example.domain.model.SimulationComparison
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.Date

object PdfReportGenerator {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 32f

    suspend fun generateToCacheFile(
        context: Context,
        reportTitle: String,
        comparison: SimulationComparison,
        marketSource: String
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val pdfDir = File(context.cacheDir, "pdfs").apply { mkdirs() }
            val safeName = reportTitle
                .lowercase()
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .ifBlank { "simulacao_renda_fixa" }
                .take(40)
            val file = File(pdfDir, "${safeName}_${System.currentTimeMillis()}.pdf")
            FileOutputStream(file).use { out ->
                renderPdf(out, reportTitle, comparison, marketSource)
            }
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun writeToUri(
        context: Context,
        uri: Uri,
        reportTitle: String,
        comparison: SimulationComparison,
        marketSource: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val outputStream = context.contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("Não foi possível abrir o arquivo selecionado.")
            outputStream.use { out ->
                renderPdf(out, reportTitle, comparison, marketSource)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun buildShareIntent(context: Context, pdfFile: File, title: String): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Relatório Calculadora Renda Fixa — $title")
            putExtra(
                Intent.EXTRA_TEXT,
                "Confira a simulação comparativa de Renda Fixa gerada em PDF."
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun renderPdf(
        outputStream: OutputStream,
        reportTitle: String,
        comparison: SimulationComparison,
        marketSource: String
    ) {
        val document = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            val page = document.startPage(pageInfo)
            drawPage(page.canvas, reportTitle, comparison, marketSource)
            document.finishPage(page)
            document.writeTo(outputStream)
        } finally {
            document.close()
        }
    }

    private fun drawPage(
        canvas: Canvas,
        reportTitle: String,
        comparison: SimulationComparison,
        marketSource: String
    ) {
        val bgPaint = Paint().apply { color = Color.parseColor("#F8F7F4") }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), bgPaint)

        // Editorial Header Band
        val headerPaint = Paint().apply { color = Color.parseColor("#065F46") }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 84f, headerPaint)
        val goldLinePaint = Paint().apply { color = Color.parseColor("#D97706") }
        canvas.drawRect(0f, 84f, PAGE_WIDTH.toFloat(), 88f, goldLinePaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D1FAE5")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText("Calculadora Renda Fixa — Relatório Comparativo", MARGIN, 34f, titlePaint)
        canvas.drawText(
            "${reportTitle.take(64)}  •  Gerado em ${BrFormatters.dateTime(Date())}",
            MARGIN,
            54f,
            subtitlePaint
        )
        canvas.drawText("Fonte das taxas: $marketSource", MARGIN, 70f, subtitlePaint)

        var y = 106f

        // Winner Highlight Card
        val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D6D3CD")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val winnerRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 86f)
        canvas.drawRoundRect(winnerRect, 10f, 10f, cardBg)
        canvas.drawRoundRect(winnerRect, 10f, 10f, cardBorder)

        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FEF3C7")
        }
        canvas.drawRoundRect(RectF(MARGIN + 12f, y + 12f, MARGIN + 150f, y + 29f), 6f, 6f, badgePaint)

        val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B45309")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("MELHOR INVESTIMENTO", MARGIN + 20f, y + 23.5f, badgeText)

        val winnerTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 14f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val winnerValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#065F46")
            textSize = 18f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4B5563")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val boldSmallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }

        val winner = comparison.winner
        canvas.drawText("${winner.name} (${winner.rateBadge})", MARGIN + 12f, y + 48f, winnerTitlePaint)
        canvas.drawText(BrFormatters.currency(winner.netAmount), MARGIN + 12f, y + 72f, winnerValuePaint)

        // Right side metrics in winner card
        val col2X = PAGE_WIDTH * 0.56f
        canvas.drawText("Total Aportado:", col2X, y + 26f, labelPaint)
        canvas.drawText(BrFormatters.currency(comparison.totalInvested), col2X + 95f, y + 26f, boldSmallPaint)

        canvas.drawText("Lucro Líquido:", col2X, y + 43f, labelPaint)
        canvas.drawText(BrFormatters.currency(winner.netProfit), col2X + 95f, y + 43f, boldSmallPaint)

        canvas.drawText("Ganho Real (IPCA):", col2X, y + 60f, labelPaint)
        canvas.drawText(BrFormatters.signedPercent(winner.realNetReturnPercent), col2X + 95f, y + 60f, boldSmallPaint)

        canvas.drawText("Acima da Poupança:", col2X, y + 77f, labelPaint)
        canvas.drawText("+${BrFormatters.currency(comparison.gainOverPoupanca)}", col2X + 95f, y + 77f, boldSmallPaint)

        y += 100f

        // Parameters Strip
        val paramRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 52f)
        val stripBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EFECE6") }
        canvas.drawRoundRect(paramRect, 8f, 8f, stripBg)

        val inp = comparison.input
        val line1 = "Inicial: ${BrFormatters.currency(inp.initialAmount)}   |   " +
            "Mensal: ${BrFormatters.currency(inp.monthlyContribution)}   |   " +
            "Prazo: ${inp.termValue} ${inp.termUnit.label} (${comparison.totalDays} dias)"
        val line2 = "Selic: ${BrFormatters.percent(inp.selicRate)}   |   " +
            "CDI: ${BrFormatters.percent(inp.cdiRate)}   |   " +
            "IPCA: ${BrFormatters.percent(inp.ipcaRate)}   |   " +
            "TR: ${BrFormatters.percent(inp.trRate)}   |   " +
            "LCI ${BrFormatters.percent(inp.lciLcaCdiPercent, 0)} ≈ CDB ${BrFormatters.percent(comparison.equivalentCdbForLciPercent, 1)}"

        canvas.drawText(line1, MARGIN + 12f, y + 21f, boldSmallPaint.apply { textSize = 8.5f })
        canvas.drawText(line2, MARGIN + 12f, y + 40f, labelPaint.apply { textSize = 8.2f })

        y += 68f

        // Vector Horizontal Bar Chart
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 12f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        canvas.drawText("Comparativo de Valor Líquido Final", MARGIN, y, sectionPaint)
        y += 10f

        val chartHeight = 198f
        val chartRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + chartHeight)
        canvas.drawRoundRect(chartRect, 8f, 8f, cardBg)
        canvas.drawRoundRect(chartRect, 8f, 8f, cardBorder)

        val maxNet = comparison.results.maxOfOrNull { it.netAmount }?.coerceAtLeast(1.0) ?: 1.0
        val barStartX = MARGIN + 115f
        val barMaxWidth = PAGE_WIDTH - MARGIN - barStartX - 88f
        val rowHeight = (chartHeight - 18f) / comparison.results.size.coerceAtLeast(1)

        val barNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 8.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val barValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#374151")
            textSize = 8.2f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val barFillWinner = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#065F46") }
        val barFillNormal = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#10B981") }
        val barFillMuted = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#94A3B8") }

        comparison.results.forEachIndexed { idx, res ->
            val rowTop = y + 10f + idx * rowHeight
            val textY = rowTop + rowHeight * 0.65f
            canvas.drawText(res.shortName, MARGIN + 10f, textY, barNamePaint)

            val ratio = (res.netAmount / maxNet).toFloat().coerceIn(0.05f, 1f)
            val fillPaint = when {
                idx == 0 -> barFillWinner
                res.id == "poupanca" -> barFillMuted
                else -> barFillNormal
            }
            val barRect = RectF(
                barStartX,
                rowTop + 2.5f,
                barStartX + barMaxWidth * ratio,
                rowTop + rowHeight - 3.5f
            )
            canvas.drawRoundRect(barRect, 3f, 3f, fillPaint)
            canvas.drawText(
                BrFormatters.currency(res.netAmount),
                barStartX + barMaxWidth + 6f,
                textY,
                barValPaint
            )
        }

        y += chartHeight + 22f

        // Comparison Table
        canvas.drawText("Detalhamento Tributário e Rentabilidade Real", MARGIN, y, sectionPaint)
        y += 10f

        val tableHeaderBg = Paint().apply { color = Color.parseColor("#065F46") }
        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 22f, tableHeaderBg)

        val thPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val cols = floatArrayOf(
            MARGIN + 6f,
            MARGIN + 126f,
            MARGIN + 216f,
            MARGIN + 298f,
            MARGIN + 372f,
            MARGIN + 454f
        )
        canvas.drawText("Investimento", cols[0], y + 14f, thPaint)
        canvas.drawText("Valor Bruto", cols[1], y + 14f, thPaint)
        canvas.drawText("IR + Taxas", cols[2], y + 14f, thPaint)
        canvas.drawText("Líquido", cols[3], y + 14f, thPaint)
        canvas.drawText("Rent. Líq.", cols[4], y + 14f, thPaint)
        canvas.drawText("Real (IPCA)", cols[5], y + 14f, thPaint)

        y += 22f
        val trHeight = 23f
        val tdNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val tdNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F2937")
            textSize = 7.8f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val tdWinnerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#065F46")
            textSize = 7.8f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }

        comparison.results.forEachIndexed { idx, res ->
            val rowBg = Paint().apply {
                color = when {
                    idx == 0 -> Color.parseColor("#ECFDF5")
                    idx % 2 == 1 -> Color.WHITE
                    else -> Color.parseColor("#F9F8F5")
                }
            }
            canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + trHeight, rowBg)
            val baseY = y + 14.5f
            val totalCost = res.irTax + res.iofTax + res.fees

            canvas.drawText("${idx + 1}. ${res.name.take(20)}", cols[0], baseY, tdNamePaint)
            canvas.drawText(BrFormatters.currency(res.grossAmount), cols[1], baseY, tdNumPaint)
            canvas.drawText(
                if (totalCost <= 0.01) "Isento" else "-${BrFormatters.currency(totalCost)}",
                cols[2],
                baseY,
                tdNumPaint
            )
            canvas.drawText(
                BrFormatters.currency(res.netAmount),
                cols[3],
                baseY,
                if (idx == 0) tdWinnerPaint else tdNumPaint
            )
            canvas.drawText(BrFormatters.signedPercent(res.nominalNetReturnPercent), cols[4], baseY, tdNumPaint)
            canvas.drawText(
                BrFormatters.signedPercent(res.realNetReturnPercent),
                cols[5],
                baseY,
                if (idx == 0) tdWinnerPaint else tdNumPaint
            )
            y += trHeight
        }

        // Table bottom border
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, cardBorder)

        // Footer disclaimer
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B7280")
            textSize = 7.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC)
        }
        canvas.drawText(
            "Simulação educativa estimada com tabela regressiva de IR (22,5% a 15%), IOF até 29 dias, custódia B3 e deflação pelo IPCA.",
            MARGIN,
            PAGE_HEIGHT - 22f,
            footerPaint
        )
    }
}
