package com.example.ui.screens

import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.firestore.SavedSimulation
import com.example.domain.format.BrFormatters
import com.example.domain.model.TermUnit
import com.example.ui.components.SaveSimulationDialog
import com.example.ui.components.SectionMasthead
import com.example.ui.theme.NumberLargeStyle
import com.example.ui.theme.NumberSmallStyle
import com.example.ui.viewmodel.UiState
import com.google.firebase.Timestamp

@Composable
fun SavedSimulationsScreen(
    savedState: UiState<List<SavedSimulation>>,
    onOpenSimulation: (SavedSimulation) -> Unit,
    onExportSimulationPdf: (SavedSimulation) -> Unit,
    onRenameSimulation: (id: String, newTitle: String, newNotes: String?) -> Unit,
    onDeleteSimulation: (id: String) -> Unit,
    onCreateNewFromCurrent: () -> Unit,
    modifier: Modifier = Modifier
) {
    var editingSimulation by remember { mutableStateOf<SavedSimulation?>(null) }
    var deletingSimulation by remember { mutableStateOf<SavedSimulation?>(null) }

    editingSimulation?.let { sim ->
        SaveSimulationDialog(
            initialTitle = sim.title,
            initialNotes = sim.notes.orEmpty(),
            dialogTitle = "Renomear Simulação",
            confirmLabel = "Atualizar",
            onDismiss = { editingSimulation = null },
            onConfirm = { newTitle, newNotes ->
                onRenameSimulation(sim.id, newTitle, newNotes)
                editingSimulation = null
            }
        )
    }

    deletingSimulation?.let { sim ->
        AlertDialog(
            onDismissRequest = { deletingSimulation = null },
            title = { Text("Excluir simulação?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    text = "A simulação \"${sim.title}\" será removida permanentemente da sua conta na nuvem.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSimulation(sim.id)
                        deletingSimulation = null
                    },
                    modifier = Modifier.testTag("confirm_delete_simulation_button")
                ) {
                    Text("Excluir")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingSimulation = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        when (savedState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            is UiState.Error -> {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .padding(20.dp)
                        .widthIn(max = 520.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = "Erro ao sincronizar histórico",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = savedState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            is UiState.Success -> {
                val items = savedState.data
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item(key = "saved_header") {
                        SectionMasthead(
                            overline = "Sincronizado na Nuvem",
                            title = "Simulações Salvas (${items.size})",
                            trailing = {
                                OutlinedButton(
                                    onClick = onCreateNewFromCurrent,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("save_current_from_history_button")
                                ) {
                                    Text("Salvar Atual")
                                }
                            }
                        )
                    }

                    if (items.isEmpty()) {
                        item(key = "saved_empty") {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.BookmarkBorder,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(42.dp)
                                    )
                                    Text(
                                        text = "Nenhuma simulação salva ainda",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Salve cenários do Simulador para acompanhar e comparar propostas de bancos, corretoras e Tesouro Direto em qualquer dispositivo.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(
                                        onClick = onCreateNewFromCurrent,
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Salvar Simulação Atual")
                                    }
                                }
                            }
                        }
                    } else {
                        items(items = items, key = { it.id }) { sim ->
                            SavedSimulationCard(
                                simulation = sim,
                                onOpen = { onOpenSimulation(sim) },
                                onExportPdf = { onExportSimulationPdf(sim) },
                                onEdit = { editingSimulation = sim },
                                onDelete = { deletingSimulation = sim }
                            )
                        }
                    }

                    item(key = "saved_bottom_spacer") {
                        Spacer(Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedSimulationCard(
    simulation: SavedSimulation,
    onOpen: () -> Unit,
    onExportPdf: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val displayTs = simulation.updatedAt ?: simulation.createdAt ?: Timestamp.now()
    val unitLabel = TermUnit.fromNameSafe(simulation.termUnit).label

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cs.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, cs.outlineVariant, RoundedCornerShape(18.dp))
            .testTag("saved_sim_card_${simulation.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = simulation.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = cs.onSurface
                    )
                    Text(
                        text = "Atualizado em ${BrFormatters.dateTime(displayTs.toDate())}",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant
                    )
                }
                Row {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("edit_sim_${simulation.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = stringResource(R.string.cd_edit_simulation),
                            tint = cs.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_sim_${simulation.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.cd_delete_simulation),
                            tint = cs.error
                        )
                    }
                }
            }

            if (!simulation.notes.isNullOrBlank()) {
                Text(
                    text = simulation.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = cs.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = cs.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "Vencedor: ${simulation.bestAssetName}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = cs.onPrimaryContainer
                            )
                            Text(
                                text = "Aportado: ${BrFormatters.currency(simulation.totalInvested)}",
                                style = NumberSmallStyle,
                                color = cs.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                    }
                    Text(
                        text = BrFormatters.currency(simulation.bestNetAmount),
                        style = NumberLargeStyle,
                        color = cs.onPrimaryContainer,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Text(
                text = "Inicial ${BrFormatters.currency(simulation.initialAmount)} • Mensal ${BrFormatters.currency(simulation.monthlyContribution)} • Prazo ${simulation.termValue} $unitLabel • CDI ${BrFormatters.percent(simulation.cdiRate)}",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )

            HorizontalDivider(color = cs.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onOpen,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("open_sim_${simulation.id}")
                ) {
                    Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Abrir")
                }
                OutlinedButton(
                    onClick = onExportPdf,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pdf_sim_${simulation.id}")
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("PDF")
                }
            }
        }
    }
}
