package com.example.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.billing.RemoveAdsBillingManager
import com.example.data.firestore.SavedSimulationRepository
import com.example.data.repository.MarketRatesRepository
import com.example.domain.engine.FixedIncomeCalculator
import com.example.domain.model.SimulationComparison
import com.example.export.PdfReportGenerator
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOutWithCleanup
import com.example.ui.components.AdMobBannerBar
import com.example.ui.components.ExportPdfBottomSheet
import com.example.ui.components.InterstitialAdManager
import com.example.ui.components.RemoveAdsBottomSheet
import com.example.ui.components.SaveSimulationDialog
import com.example.ui.screens.ChartsScreen
import com.example.ui.screens.MarketRatesScreen
import com.example.ui.screens.PassiveIncomeScreen
import com.example.ui.screens.SavedSimulationsScreen
import com.example.ui.screens.SimulatorScreen
import com.example.ui.viewmodel.RendaFixaViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

enum class AppTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    SIMULATOR(
        R.string.tab_simulator,
        Icons.Filled.Calculate,
        Icons.Outlined.Calculate,
        "nav_tab_simulator"
    ),
    PASSIVE_INCOME(
        R.string.tab_passive_income,
        Icons.Filled.Savings,
        Icons.Outlined.Savings,
        "nav_tab_passive_income"
    ),
    CHARTS(
        R.string.tab_charts,
        Icons.AutoMirrored.Filled.ShowChart,
        Icons.Outlined.ShowChart,
        "nav_tab_charts"
    ),
    MARKET(
        R.string.tab_market,
        Icons.Filled.AccountBalance,
        Icons.Outlined.AccountBalance,
        "nav_tab_market"
    ),
    SAVED(
        R.string.tab_saved,
        Icons.Filled.Bookmarks,
        Icons.Outlined.Bookmarks,
        "nav_tab_saved"
    )
}

@Composable
fun AppNavigation(
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    auth: FirebaseAuth = Firebase.auth
) {
    val currentUser by auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedAppContent(
                currentUserId = user.uid,
                userEmail = user.email.orEmpty(),
                isDarkTheme = isDarkTheme,
                onToggleTheme = onToggleTheme
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedAppContent(
    currentUserId: String,
    userEmail: String,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: RendaFixaViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                RendaFixaViewModel(
                    savedSimulationRepository = SavedSimulationRepository(db),
                    marketRatesRepository = MarketRatesRepository(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val input by viewModel.input.collectAsStateWithLifecycle()
    val comparison by viewModel.comparison.collectAsStateWithLifecycle()
    val marketState by viewModel.marketState.collectAsStateWithLifecycle()
    val selectedChartIds by viewModel.selectedChartIds.collectAsStateWithLifecycle()
    val showRealValues by viewModel.showRealValues.collectAsStateWithLifecycle()
    val passiveIncomeComparison by viewModel.passiveIncomeComparison.collectAsStateWithLifecycle()
    val activeTitle by viewModel.activeSimulationTitle.collectAsStateWithLifecycle()
    val savedState by viewModel.savedSimulations.collectAsStateWithLifecycle()

    val billingManager = remember(context) { RemoveAdsBillingManager(context) }
    val billingState by billingManager.state.collectAsStateWithLifecycle()
    val interstitialUnitId = stringResource(R.string.admob_interstitial_unit_id)
    val interstitialAdManager = remember(context, interstitialUnitId) {
        InterstitialAdManager(context, interstitialUnitId)
    }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(billingState.isAdFree) {
        if (billingState.isAdFree) {
            interstitialAdManager.clear()
        } else {
            interstitialAdManager.preload(isAdFree = false)
        }
    }

    DisposableEffect(lifecycleOwner, billingManager, interstitialAdManager) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                billingManager.refreshPurchases(showFeedback = false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            billingManager.destroy()
            interstitialAdManager.clear()
        }
    }

    var currentTab by remember { mutableStateOf(AppTab.SIMULATOR) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showRemoveAdsSheet by remember { mutableStateOf(false) }
    var pendingPdfExport by remember { mutableStateOf<Pair<String, SimulationComparison>?>(null) }
    var isExportingPdf by remember { mutableStateOf(false) }
    var showAccountMenu by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Return to Simulator tab on back press from secondary tabs
    BackHandler(enabled = currentTab != AppTab.SIMULATOR) {
        currentTab = AppTab.SIMULATOR
    }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(billingManager) {
        billingManager.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // SAF CreateDocument launcher for zero-permission PDF saving
    val createPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val exportPayload = pendingPdfExport
        if (uri != null && exportPayload != null) {
            scope.launch {
                isExportingPdf = true
                val (title, comp) = exportPayload
                val res = PdfReportGenerator.writeToUri(
                    context = context,
                    uri = uri,
                    reportTitle = title,
                    comparison = comp,
                    marketSource = marketState.snapshot.sourceLabel
                )
                isExportingPdf = false
                pendingPdfExport = null
                res.fold(
                    onSuccess = { viewModel.notifyMessage("PDF salvo no dispositivo com sucesso.") },
                    onFailure = { err ->
                        viewModel.notifyMessage(err.message ?: "Erro ao salvar PDF.")
                    }
                )
            }
        }
    }

    if (showSaveDialog) {
        SaveSimulationDialog(
            initialTitle = activeTitle,
            onDismiss = { showSaveDialog = false },
            onConfirm = { title, notes ->
                showSaveDialog = false
                viewModel.saveCurrentSimulation(title, notes)
            }
        )
    }

    if (showRemoveAdsSheet) {
        RemoveAdsBottomSheet(
            billingState = billingState,
            onDismiss = { showRemoveAdsSheet = false },
            onPurchaseClick = {
                val activity = context.findActivity()
                if (activity != null) {
                    billingManager.launchRemoveAdsPurchase(activity)
                } else {
                    viewModel.notifyMessage("Não foi possível abrir o checkout neste momento.")
                }
            },
            onRestoreClick = {
                billingManager.refreshPurchases(showFeedback = true)
            }
        )
    }

    pendingPdfExport?.let { (pdfTitle, pdfComparison) ->
        ExportPdfBottomSheet(
            reportTitle = pdfTitle,
            isExporting = isExportingPdf,
            onDismiss = { if (!isExportingPdf) pendingPdfExport = null },
            onSharePdf = {
                scope.launch {
                    isExportingPdf = true
                    val result = PdfReportGenerator.generateToCacheFile(
                        context = context,
                        reportTitle = pdfTitle,
                        comparison = pdfComparison,
                        marketSource = marketState.snapshot.sourceLabel
                    )
                    isExportingPdf = false
                    pendingPdfExport = null
                    result.fold(
                        onSuccess = { file ->
                            val shareIntent = PdfReportGenerator.buildShareIntent(context, file, pdfTitle)
                            context.startActivity(
                                Intent.createChooser(shareIntent, "Compartilhar Relatório PDF")
                            )
                        },
                        onFailure = { err ->
                            viewModel.notifyMessage(err.message ?: "Falha ao gerar PDF.")
                        }
                    )
                }
            },
            onSaveToDevice = {
                val safeFile = pdfTitle.lowercase()
                    .replace(Regex("[^a-z0-9]+"), "_")
                    .trim('_')
                    .ifBlank { "renda_fixa" }
                    .take(32)
                createPdfLauncher.launch("calculadora_${safeFile}.pdf")
            }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                Column {
                    TopAppBar(
                        title = {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onBackground
                        ),
                        actions = {
                            if (!billingState.isAdFree) {
                                IconButton(
                                    onClick = { showRemoveAdsSheet = true },
                                    modifier = Modifier.testTag("topbar_remove_ads_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.WorkspacePremium,
                                        contentDescription = stringResource(R.string.action_remove_ads),
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                            IconButton(
                                onClick = { pendingPdfExport = activeTitle to comparison },
                                modifier = Modifier.testTag("topbar_export_pdf_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PictureAsPdf,
                                    contentDescription = stringResource(R.string.action_export_pdf),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(
                                onClick = onToggleTheme,
                                modifier = Modifier.testTag("topbar_theme_toggle_button")
                            ) {
                                Icon(
                                    imageVector = if (isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                    contentDescription = stringResource(R.string.action_toggle_theme)
                                )
                            }
                            Box {
                                IconButton(
                                    onClick = { showAccountMenu = true },
                                    modifier = Modifier.testTag("topbar_account_menu_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Logout,
                                        contentDescription = stringResource(R.string.action_sign_out)
                                    )
                                }
                                DropdownMenu(
                                    expanded = showAccountMenu,
                                    onDismissRequest = { showAccountMenu = false }
                                ) {
                                    if (userEmail.isNotBlank()) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = userEmail,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            },
                                            onClick = { showAccountMenu = false },
                                            enabled = false
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (billingState.isAdFree) {
                                                    "Sem anúncios ativo"
                                                } else {
                                                    "Remover anúncios (${billingState.formattedPrice})"
                                                }
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.WorkspacePremium,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.secondary
                                            )
                                        },
                                        onClick = {
                                            showAccountMenu = false
                                            showRemoveAdsSheet = true
                                        },
                                        modifier = Modifier.testTag("remove_ads_menu_item")
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.action_sign_out)) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            showAccountMenu = false
                                            signOutWithCleanup(credentialManager, scope)
                                        },
                                        modifier = Modifier.testTag("sign_out_menu_item")
                                    )
                                }
                            }
                        }
                    )

                    AnimatedVisibility(
                        visible = !billingState.isAdFree,
                        enter = expandVertically(),
                        exit = shrinkVertically()
                    ) {
                        Column {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            AdMobBannerBar(
                                adUnitId = stringResource(R.string.admob_banner_top_unit_id),
                                positionTag = "top_ad_banner_bar"
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            },
            bottomBar = {
                Column(
                    modifier = if (useNavRail) Modifier.navigationBarsPadding() else Modifier
                ) {
                    AnimatedVisibility(
                        visible = !billingState.isAdFree,
                        enter = expandVertically(),
                        exit = shrinkVertically()
                    ) {
                        Column {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            AdMobBannerBar(
                                adUnitId = stringResource(R.string.admob_banner_bottom_unit_id),
                                positionTag = "bottom_ad_banner_bar"
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                    if (!useNavRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            AppTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (currentTab) {
                        AppTab.SIMULATOR -> SimulatorScreen(
                            input = input,
                            comparison = comparison,
                            marketState = marketState,
                            onUpdateInput = viewModel::updateInput,
                            onApplyQuickTerm = viewModel::applyQuickTerm,
                            onRefreshRates = { viewModel.refreshMarketRates(silent = false) },
                            onOpenSaveDialog = { showSaveDialog = true },
                            onOpenExportPdf = { pendingPdfExport = activeTitle to comparison },
                            onOpenCharts = { currentTab = AppTab.CHARTS },
                            onRunSimulation = { onComplete ->
                                interstitialAdManager.showIfReady(
                                    activity = context.findActivity(),
                                    isAdFree = billingState.isAdFree,
                                    onCompleted = onComplete
                                )
                            }
                        )

                        AppTab.PASSIVE_INCOME -> PassiveIncomeScreen(
                            comparison = passiveIncomeComparison,
                            onUpdateTargetMonthlyIncome = viewModel::updateTargetMonthlyIncome,
                            onSetPreservePurchasingPower = viewModel::setPreservePurchasingPower,
                            onSimulateRequiredCapital = { item ->
                                interstitialAdManager.showIfReady(
                                    activity = context.findActivity(),
                                    isAdFree = billingState.isAdFree
                                ) {
                                    viewModel.simulateRequiredCapital(item)
                                    currentTab = AppTab.SIMULATOR
                                }
                            }
                        )

                        AppTab.CHARTS -> ChartsScreen(
                            comparison = comparison,
                            selectedAssetIds = selectedChartIds,
                            showRealValues = showRealValues,
                            onToggleSeries = viewModel::toggleChartSeries,
                            onSetShowRealValues = viewModel::setShowRealValues
                        )

                        AppTab.MARKET -> MarketRatesScreen(
                            marketState = marketState,
                            onRefreshRates = { viewModel.refreshMarketRates(silent = false) },
                            onApplyBondToSimulator = { bond ->
                                interstitialAdManager.showIfReady(
                                    activity = context.findActivity(),
                                    isAdFree = billingState.isAdFree
                                ) {
                                    viewModel.applyTreasuryBond(bond)
                                    currentTab = AppTab.SIMULATOR
                                }
                            }
                        )

                        AppTab.SAVED -> SavedSimulationsScreen(
                            savedState = savedState,
                            onOpenSimulation = { saved ->
                                viewModel.loadSavedSimulation(saved)
                                currentTab = AppTab.SIMULATOR
                            },
                            onExportSimulationPdf = { saved ->
                                val comp = FixedIncomeCalculator.calculate(saved.toSimulationInput())
                                pendingPdfExport = saved.title to comp
                            },
                            onRenameSimulation = { id, title, notes ->
                                viewModel.renameSimulation(id, title, notes)
                            },
                            onDeleteSimulation = { id ->
                                viewModel.deleteSimulation(id)
                            },
                            onCreateNewFromCurrent = { showSaveDialog = true }
                        )
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
