package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firestore.SavedSimulation
import com.example.data.firestore.SavedSimulationRepository
import com.example.data.repository.MarketRatesRepository
import com.example.domain.engine.FixedIncomeCalculator
import com.example.domain.engine.PassiveIncomeCalculator
import com.example.domain.model.MarketSnapshot
import com.example.domain.model.PassiveIncomeComparison
import com.example.domain.model.PassiveIncomeItem
import com.example.domain.model.SimulationComparison
import com.example.domain.model.SimulationInput
import com.example.domain.model.TermUnit
import com.example.domain.model.TreasuryBondItem
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class MarketUiState(
    val snapshot: MarketSnapshot = MarketSnapshot(
        selicRate = 14.25,
        cdiRate = 14.15,
        ipcaRate = 4.50,
        trRate = 0.90,
        referenceDate = "Carregando…",
        sourceLabel = "Banco Central / B3",
        isLive = false
    ),
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null
)

class RendaFixaViewModel(
    private val savedSimulationRepository: SavedSimulationRepository,
    private val marketRatesRepository: MarketRatesRepository,
    val currentUserId: String
) : ViewModel() {

    private val _input = MutableStateFlow(SimulationInput())
    val input: StateFlow<SimulationInput> = _input.asStateFlow()

    val comparison: StateFlow<SimulationComparison> = _input
        .map { FixedIncomeCalculator.calculate(it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = FixedIncomeCalculator.calculate(SimulationInput())
        )

    private val _marketState = MutableStateFlow(MarketUiState())
    val marketState: StateFlow<MarketUiState> = _marketState.asStateFlow()

    private val _selectedChartIds = MutableStateFlow(
        setOf("lci_lca", "cdb_pos", "tesouro_ipca", "cri_cra", "poupanca")
    )
    val selectedChartIds: StateFlow<Set<String>> = _selectedChartIds.asStateFlow()

    private val _showRealValues = MutableStateFlow(false)
    val showRealValues: StateFlow<Boolean> = _showRealValues.asStateFlow()

    private val _targetMonthlyIncome = MutableStateFlow(5000.0)
    val targetMonthlyIncome: StateFlow<Double> = _targetMonthlyIncome.asStateFlow()

    private val _preservePurchasingPower = MutableStateFlow(true)
    val preservePurchasingPower: StateFlow<Boolean> = _preservePurchasingPower.asStateFlow()

    val passiveIncomeComparison: StateFlow<PassiveIncomeComparison> = combine(
        _input,
        _targetMonthlyIncome,
        _preservePurchasingPower
    ) { simInput, targetIncome, preserveReal ->
        PassiveIncomeCalculator.calculate(
            rawInput = simInput,
            targetMonthlyIncome = targetIncome,
            preservePurchasingPower = preserveReal
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = PassiveIncomeCalculator.calculate(
            rawInput = SimulationInput(),
            targetMonthlyIncome = 5000.0,
            preservePurchasingPower = true
        )
    )

    private val _activeSimulationTitle = MutableStateFlow("Simulação Atual")
    val activeSimulationTitle: StateFlow<String> = _activeSimulationTitle.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    val savedSimulations: StateFlow<UiState<List<SavedSimulation>>> =
        savedSimulationRepository.observeSimulations(currentUserId)
            .map<List<SavedSimulation>, UiState<List<SavedSimulation>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing saved simulations", rootError)
                emit(UiState.Error(rootError.message ?: "Não foi possível carregar o histórico salvo."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    init {
        loadInitialMarketRates()
    }

    private fun loadInitialMarketRates() {
        viewModelScope.launch {
            val cached = marketRatesRepository.getCachedOrDefaultSnapshot()
            _marketState.update { it.copy(snapshot = cached, isRefreshing = true) }
            applySnapshotRates(cached)

            marketRatesRepository.observeLiveMarketRates().collect { result ->
                result.fold(
                    onSuccess = { live ->
                        _marketState.update {
                            it.copy(snapshot = live, isRefreshing = false, errorMessage = null)
                        }
                        applySnapshotRates(live)
                    },
                    onFailure = { err ->
                        _marketState.update {
                            it.copy(
                                isRefreshing = false,
                                errorMessage = err.message ?: "Falha ao atualizar taxas de mercado."
                            )
                        }
                    }
                )
            }
        }
    }

    fun refreshMarketRates(silent: Boolean = false) {
        viewModelScope.launch {
            _marketState.update { it.copy(isRefreshing = true, errorMessage = null) }
            val result = marketRatesRepository.fetchLiveMarketRates()
            result.fold(
                onSuccess = { live ->
                    _marketState.update {
                        it.copy(snapshot = live, isRefreshing = false, errorMessage = null)
                    }
                    applySnapshotRates(live)
                    if (!silent) {
                        _snackbarMessages.tryEmit("Taxas atualizadas via ${live.sourceLabel}")
                    }
                },
                onFailure = { err ->
                    _marketState.update {
                        it.copy(
                            isRefreshing = false,
                            errorMessage = err.message ?: "Falha ao atualizar taxas de mercado."
                        )
                    }
                    if (!silent) {
                        _snackbarMessages.tryEmit("Sem conexão com BCB/B3; mantendo último cache.")
                    }
                }
            )
        }
    }

    private fun applySnapshotRates(snapshot: MarketSnapshot) {
        val selicBond = snapshot.treasuryBonds.firstOrNull { it.category == "Tesouro Selic" }
        val preBond = snapshot.treasuryBonds.firstOrNull { it.category == "Tesouro Prefixado" }
        val ipcaBond = snapshot.treasuryBonds.firstOrNull { it.category == "Tesouro IPCA+" }

        _input.update { current ->
            current.copy(
                selicRate = snapshot.selicRate,
                cdiRate = snapshot.cdiRate,
                ipcaRate = snapshot.ipcaRate,
                trRate = snapshot.trRate,
                tesouroSelicSpread = selicBond?.annualBuyRate ?: current.tesouroSelicSpread,
                tesouroPrefixedRate = preBond?.annualBuyRate ?: current.tesouroPrefixedRate,
                tesouroIpcaSpread = ipcaBond?.annualBuyRate ?: current.tesouroIpcaSpread
            )
        }
    }

    fun updateInput(transform: (SimulationInput) -> SimulationInput) {
        _input.update(transform)
    }

    fun applyQuickTerm(value: Int, unit: TermUnit) {
        _input.update { it.copy(termValue = value, termUnit = unit) }
    }

    fun applyTreasuryBond(bond: TreasuryBondItem) {
        val monthsToMaturity = (bond.maturityYears * 12.0).roundToInt().coerceIn(3, 480)
        _input.update { current ->
            when (bond.category) {
                "Tesouro Selic" -> current.copy(
                    termValue = monthsToMaturity,
                    termUnit = TermUnit.MONTHS,
                    tesouroSelicSpread = bond.annualBuyRate
                )
                "Tesouro IPCA+" -> current.copy(
                    termValue = monthsToMaturity,
                    termUnit = TermUnit.MONTHS,
                    tesouroIpcaSpread = bond.annualBuyRate
                )
                else -> current.copy(
                    termValue = monthsToMaturity,
                    termUnit = TermUnit.MONTHS,
                    tesouroPrefixedRate = bond.annualBuyRate
                )
            }
        }
        _activeSimulationTitle.value = bond.name
        _snackbarMessages.tryEmit("${bond.name} aplicado ao simulador (${bond.rateDisplay})")
    }

    fun toggleChartSeries(assetId: String) {
        _selectedChartIds.update { current ->
            if (assetId in current && current.size > 1) {
                current - assetId
            } else {
                current + assetId
            }
        }
    }

    fun setShowRealValues(real: Boolean) {
        _showRealValues.value = real
    }

    fun updateTargetMonthlyIncome(amount: Double) {
        _targetMonthlyIncome.value = amount.coerceIn(0.0, 100_000_000.0)
    }

    fun setPreservePurchasingPower(preserve: Boolean) {
        _preservePurchasingPower.value = preserve
    }

    fun simulateRequiredCapital(item: PassiveIncomeItem) {
        val capital = item.requiredCapitalActive ?: return
        val roundedCapital = capital.roundToInt().toDouble()
        _input.update { current ->
            current.copy(
                initialAmount = roundedCapital,
                monthlyContribution = 0.0,
                termValue = 12,
                termUnit = TermUnit.MONTHS
            )
        }
        _activeSimulationTitle.value = "Viver de Renda (${item.shortName})"
        _snackbarMessages.tryEmit("Patrimônio de ${item.shortName} aplicado ao Simulador (12 meses).")
    }

    fun saveCurrentSimulation(title: String, notes: String?, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val comp = FixedIncomeCalculator.calculate(_input.value)
            val result = savedSimulationRepository.saveSimulation(
                userId = currentUserId,
                title = title,
                notes = notes,
                comparison = comp
            )
            result.fold(
                onSuccess = {
                    _activeSimulationTitle.value = title.trim()
                    _snackbarMessages.tryEmit("Simulação salva na nuvem.")
                    onDone(true)
                },
                onFailure = { err ->
                    _snackbarMessages.tryEmit(err.message ?: "Erro ao salvar simulação.")
                    onDone(false)
                }
            )
        }
    }

    fun renameSimulation(id: String, newTitle: String, newNotes: String?, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val result = savedSimulationRepository.renameSimulation(
                userId = currentUserId,
                simulationId = id,
                newTitle = newTitle,
                newNotes = newNotes
            )
            result.fold(
                onSuccess = {
                    _snackbarMessages.tryEmit("Simulação atualizada.")
                    onDone(true)
                },
                onFailure = { err ->
                    _snackbarMessages.tryEmit(err.message ?: "Erro ao atualizar simulação.")
                    onDone(false)
                }
            )
        }
    }

    fun deleteSimulation(id: String) {
        viewModelScope.launch {
            val result = savedSimulationRepository.deleteSimulation(currentUserId, id)
            result.fold(
                onSuccess = { _snackbarMessages.tryEmit("Simulação excluída.") },
                onFailure = { err ->
                    _snackbarMessages.tryEmit(err.message ?: "Erro ao excluir simulação.")
                }
            )
        }
    }

    fun loadSavedSimulation(saved: SavedSimulation) {
        _input.value = saved.toSimulationInput()
        _activeSimulationTitle.value = saved.title.ifBlank { "Simulação Salva" }
        _snackbarMessages.tryEmit("Simulação \"${saved.title}\" carregada.")
    }

    fun notifyMessage(msg: String) {
        _snackbarMessages.tryEmit(msg)
    }

    companion object {
        private const val TAG = "RendaFixaVM"
        private const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
