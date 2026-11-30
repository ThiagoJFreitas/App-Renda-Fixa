package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.format.BrFormatters
import com.example.ui.theme.ChartBurgundy
import com.example.ui.theme.ChartCoral
import com.example.ui.theme.ChartCyan
import com.example.ui.theme.ChartEmerald
import com.example.ui.theme.ChartGold
import com.example.ui.theme.ChartIndigo
import com.example.ui.theme.ChartSapphire
import com.example.ui.theme.ChartSlate
import com.example.ui.theme.ChartTeal
import com.example.ui.theme.NumberMediumStyle

fun assetSeriesColor(colorIndex: Int): Color = when (colorIndex % 10) {
    0 -> ChartEmerald
    1 -> ChartGold
    2 -> ChartSapphire
    3 -> ChartTeal
    4 -> ChartIndigo
    5 -> ChartBurgundy
    6 -> ChartCyan
    7 -> ChartCoral
    8 -> Color(0xFF7C3AED)
    else -> ChartSlate
}

@Composable
fun SectionMasthead(
    overline: String,
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = overline.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun NumericInputField(
    label: String,
    value: Double,
    onValueChange: (Double) -> Unit,
    modifier: Modifier = Modifier,
    prefix: String? = null,
    suffix: String? = null,
    decimals: Int = 2,
    testTagName: String? = null
) {
    var text by remember { mutableStateOf(BrFormatters.decimalInput(value, decimals)) }
    var lastCommitted by remember { mutableStateOf(value) }

    LaunchedEffect(value) {
        if (kotlin.math.abs(value - lastCommitted) > 0.0001) {
            text = BrFormatters.decimalInput(value, decimals)
            lastCommitted = value
        }
    }

    OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            val filtered = raw.filter { it.isDigit() || it == '.' || it == ',' || it == '-' }
            text = filtered
            val parsed = BrFormatters.parseNumber(filtered, lastCommitted)
            lastCommitted = parsed
            onValueChange(parsed)
        },
        label = { Text(label, maxLines = 1) },
        prefix = prefix?.let { { Text(it, style = NumberMediumStyle) } },
        suffix = suffix?.let { { Text(it, style = NumberMediumStyle) } },
        singleLine = true,
        textStyle = NumberMediumStyle.copy(color = MaterialTheme.colorScheme.onSurface),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.let { m -> if (testTagName != null) m.testTag(testTagName) else m }
    )
}

@Composable
fun SaveSimulationDialog(
    initialTitle: String,
    initialNotes: String = "",
    dialogTitle: String = "Salvar Simulação na Nuvem",
    confirmLabel: String = "Salvar",
    onDismiss: () -> Unit,
    onConfirm: (title: String, notes: String?) -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    var notes by remember { mutableStateOf(initialNotes) }
    val isValid = title.trim().isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = dialogTitle,
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(80) },
                    label = { Text("Nome da simulação") },
                    placeholder = { Text("Ex.: Reserva 2027 ou Aposentadoria") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_simulation_title_input")
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(300) },
                    label = { Text("Anotações (opcional)") },
                    placeholder = { Text("Ex.: CDB Banco X 115% CDI vs Tesouro IPCA+") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_simulation_notes_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title.trim(), notes.trim().takeIf { it.isNotEmpty() }) },
                enabled = isValid,
                modifier = Modifier.testTag("confirm_save_simulation_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportPdfBottomSheet(
    reportTitle: String,
    isExporting: Boolean,
    onDismiss: () -> Unit,
    onSharePdf: () -> Unit,
    onSaveToDevice: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PictureAsPdf,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Column {
                    Text(
                        text = "Exportar Relatório PDF",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = reportTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = "Inclui premissas, taxas atuais do mercado, gráfico comparativo em alta resolução e tabela tributária completa (bruto, IR/IOF, taxas, líquido e real).",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Button(
                onClick = onSharePdf,
                enabled = !isExporting,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("export_pdf_share_button")
            ) {
                Icon(Icons.Filled.Share, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                Text(if (isExporting) "Gerando PDF…" else "Compartilhar PDF")
            }

            OutlinedButton(
                onClick = onSaveToDevice,
                enabled = !isExporting,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("export_pdf_save_button")
            ) {
                Icon(Icons.Filled.Download, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                Text("Salvar PDF no Aparelho")
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun MetricPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (highlight) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (highlight) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = NumberMediumStyle,
                color = if (highlight) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
