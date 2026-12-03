package com.example.billing

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private val Context.billingPrefs: DataStore<Preferences> by preferencesDataStore(name = "billing_entitlements")

data class BillingUiState(
    val isAdFree: Boolean = false,
    val isPendingPurchase: Boolean = false,
    val isLoading: Boolean = false,
    val isBillingReady: Boolean = false,
    val isProductAvailable: Boolean = false,
    val formattedPrice: String = RemoveAdsBillingManager.DEFAULT_DISPLAY_PRICE,
    val statusMessage: String? = null
)

/**
 * Manages the real Google Play Billing one-time in-app purchase (`remove_ads_990`, R$ 9,90)
 * to permanently disable top and bottom banner ads.
 *
 * Security & Play Policy guarantees:
 * - Only grants `isAdFree = true` when Google Play reports `PurchaseState.PURCHASED`
 *   for `PRODUCT_ID_REMOVE_ADS` and the purchase is acknowledged.
 * - Reconciles local DataStore cache against live Google Play `queryPurchasesAsync` on startup
 *   and resume so refunds or revocations are reflected automatically.
 * - Handles `PurchaseState.PENDING` (e.g., Pix/boleto) without prematurely unlocking entitlement.
 */
class RemoveAdsBillingManager(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(BillingUiState())
    val state: StateFlow<BillingUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    @Volatile
    private var removeAdsProductDetails: ProductDetails? = null
    private var reconnectAttempts = 0

    private val purchasesUpdatedListener = PurchasesUpdatedListener { billingResult, purchases ->
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                if (!purchases.isNullOrEmpty()) {
                    processPurchases(purchases, notifyOnUnlock = true)
                } else {
                    _state.update { it.copy(isLoading = false) }
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _state.update { it.copy(isLoading = false, statusMessage = null) }
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                refreshPurchases(showFeedback = true)
            }
            else -> {
                val msg = "Não foi possível concluir a compra no Google Play (código ${billingResult.responseCode})."
                Log.w(TAG, "Billing error ${billingResult.responseCode}: ${billingResult.debugMessage}")
                _state.update { it.copy(isLoading = false, statusMessage = msg) }
                _events.tryEmit(msg)
            }
        }
    }

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(purchasesUpdatedListener)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .enableAutoServiceReconnection()
        .build()

    init {
        scope.launch {
            val cachedAdFree = runCatching {
                appContext.billingPrefs.data.first()[KEY_AD_FREE] ?: false
            }.getOrDefault(false)
            _state.update { it.copy(isAdFree = cachedAdFree) }
        }
        startConnection()
    }

    fun startConnection() {
        if (billingClient.isReady) {
            queryProductDetails()
            refreshPurchases(showFeedback = false)
            return
        }
        runCatching {
            billingClient.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(billingResult: BillingResult) {
                    if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                        reconnectAttempts = 0
                        _state.update { it.copy(isBillingReady = true) }
                        queryProductDetails()
                        refreshPurchases(showFeedback = false)
                    } else {
                        Log.w(TAG, "Play Billing setup failed: ${billingResult.responseCode} ${billingResult.debugMessage}")
                        _state.update { it.copy(isBillingReady = false) }
                    }
                }

                override fun onBillingServiceDisconnected() {
                    _state.update { it.copy(isBillingReady = false) }
                    if (reconnectAttempts < MAX_RECONNECT_ATTEMPTS) {
                        reconnectAttempts++
                        val backoffMs = reconnectAttempts * 2_000L
                        scope.launch {
                            delay(backoffMs)
                            startConnection()
                        }
                    }
                }
            })
        }.onFailure { err ->
            Log.w(TAG, "Unable to connect to Google Play Billing: ${err.message}")
        }
    }

    private fun queryProductDetails() {
        if (!billingClient.isReady) return
        val product = QueryProductDetailsParams.Product.newBuilder()
            .setProductId(PRODUCT_ID_REMOVE_ADS)
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(listOf(product))
            .build()

        billingClient.queryProductDetailsAsync(params) { billingResult, queryProductDetailsResult ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                val found = queryProductDetailsResult.productDetailsList
                    .firstOrNull { it.productId == PRODUCT_ID_REMOVE_ADS }
                removeAdsProductDetails = found
                val playPrice = found?.oneTimePurchaseOfferDetails?.formattedPrice
                    ?.takeIf { it.isNotBlank() }
                _state.update {
                    it.copy(
                        isProductAvailable = found != null,
                        formattedPrice = playPrice ?: DEFAULT_DISPLAY_PRICE
                    )
                }
            } else {
                Log.w(TAG, "queryProductDetails failed: ${billingResult.responseCode}")
            }
        }
    }

    fun refreshPurchases(showFeedback: Boolean = false) {
        if (!billingClient.isReady) {
            if (showFeedback) {
                startConnection()
                val msg = "Google Play Billing indisponível neste dispositivo no momento."
                _state.update { it.copy(statusMessage = msg) }
                _events.tryEmit(msg)
            }
            return
        }

        if (showFeedback) {
            _state.update { it.copy(isLoading = true, statusMessage = null) }
        }

        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()

        billingClient.queryPurchasesAsync(params) { billingResult, purchases ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                processPurchases(purchases, notifyOnUnlock = showFeedback)
                val hasActive = purchases.any {
                    it.products.contains(PRODUCT_ID_REMOVE_ADS) &&
                        it.purchaseState == Purchase.PurchaseState.PURCHASED
                }
                if (showFeedback && !hasActive) {
                    val msg = "Nenhuma compra anterior encontrada nesta conta Google Play."
                    _state.update { it.copy(isLoading = false, statusMessage = msg) }
                    _events.tryEmit(msg)
                }
            } else {
                _state.update { it.copy(isLoading = false) }
                if (showFeedback) {
                    _events.tryEmit("Não foi possível consultar compras no Google Play.")
                }
            }
        }
    }

    fun launchRemoveAdsPurchase(activity: Activity) {
        if (_state.value.isAdFree) {
            _events.tryEmit("Os anúncios já estão removidos nesta conta.")
            return
        }

        if (!billingClient.isReady) {
            startConnection()
            val msg = "Conectando ao Google Play. Tente novamente em alguns segundos."
            _state.update { it.copy(statusMessage = msg) }
            _events.tryEmit(msg)
            return
        }

        val details = removeAdsProductDetails
        if (details == null) {
            queryProductDetails()
            val msg = "Produto \"$PRODUCT_ID_REMOVE_ADS\" (R$ 9,90) ainda não encontrado no Google Play Console. Cadastre este ID em Produtos no app e publique na faixa de teste."
            _state.update { it.copy(statusMessage = msg) }
            _events.tryEmit(msg)
            return
        }

        _state.update { it.copy(isLoading = true, statusMessage = null) }
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(details)
                        .build()
                )
            )
            .build()

        val result = billingClient.launchBillingFlow(activity, flowParams)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            val msg = "Não foi possível abrir o checkout do Google Play (código ${result.responseCode})."
            _state.update { it.copy(isLoading = false, statusMessage = msg) }
            _events.tryEmit(msg)
        }
    }

    private fun processPurchases(purchases: List<Purchase>, notifyOnUnlock: Boolean) {
        val matching = purchases.filter { it.products.contains(PRODUCT_ID_REMOVE_ADS) }
        val purchased = matching.firstOrNull { it.purchaseState == Purchase.PurchaseState.PURCHASED }
        val pending = matching.firstOrNull { it.purchaseState == Purchase.PurchaseState.PENDING }

        if (purchased != null) {
            if (purchased.isAcknowledged) {
                grantAdFree(notify = notifyOnUnlock)
            } else {
                val ackParams = AcknowledgePurchaseParams.newBuilder()
                    .setPurchaseToken(purchased.purchaseToken)
                    .build()
                billingClient.acknowledgePurchase(ackParams) { ackResult ->
                    if (ackResult.responseCode == BillingClient.BillingResponseCode.OK) {
                        grantAdFree(notify = notifyOnUnlock)
                    } else {
                        Log.w(TAG, "Failed to acknowledge purchase: ${ackResult.responseCode}")
                        _state.update {
                            it.copy(
                                isLoading = false,
                                statusMessage = "Compra recebida, mas aguardando confirmação do Google Play."
                            )
                        }
                    }
                }
            }
            return
        }

        if (pending != null) {
            _state.update {
                it.copy(
                    isLoading = false,
                    isPendingPurchase = true,
                    statusMessage = "Pagamento pendente de confirmação no Google Play. Os anúncios serão removidos assim que for aprovado."
                )
            }
            if (notifyOnUnlock) {
                _events.tryEmit("Pagamento pendente no Google Play.")
            }
            return
        }

        // Reconcile local cache when Google Play confirms no active purchase
        scope.launch {
            runCatching {
                appContext.billingPrefs.edit { prefs -> prefs[KEY_AD_FREE] = false }
            }
        }
        _state.update {
            it.copy(
                isAdFree = false,
                isPendingPurchase = false,
                isLoading = false
            )
        }
    }

    private fun grantAdFree(notify: Boolean) {
        scope.launch {
            runCatching {
                appContext.billingPrefs.edit { prefs -> prefs[KEY_AD_FREE] = true }
            }
        }
        _state.update {
            it.copy(
                isAdFree = true,
                isPendingPurchase = false,
                isLoading = false,
                statusMessage = "Anúncios removidos permanentemente."
            )
        }
        if (notify) {
            _events.tryEmit("Compra confirmada! Todos os anúncios foram removidos.")
        }
    }

    fun destroy() {
        runCatching {
            if (billingClient.isReady) {
                billingClient.endConnection()
            }
        }
        scope.cancel()
    }

    companion object {
        private const val TAG = "RemoveAdsBilling"
        const val PRODUCT_ID_REMOVE_ADS = "remove_ads_990"
        const val DEFAULT_DISPLAY_PRICE = "R$ 9,90"
        private const val MAX_RECONNECT_ATTEMPTS = 3
        private val KEY_AD_FREE = booleanPreferencesKey("remove_ads_purchased")
    }
}
