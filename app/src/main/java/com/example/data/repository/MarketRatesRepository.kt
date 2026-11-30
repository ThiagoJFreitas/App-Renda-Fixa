package com.example.data.repository

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.remote.BcbSgsApi
import com.example.data.remote.BrasilApiService
import com.example.data.remote.TesouroDiretoApi
import com.example.domain.model.MarketSnapshot
import com.example.domain.model.TreasuryBondItem
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.max

private val Context.marketCacheStore: DataStore<Preferences> by preferencesDataStore(name = "market_rates_cache")

class MarketRatesRepository(context: Context) {

    private val appContext = context.applicationContext

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val bcbApi: BcbSgsApi = Retrofit.Builder()
        .baseUrl("https://api.bcb.gov.br/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(BcbSgsApi::class.java)

    private val brasilApi: BrasilApiService = Retrofit.Builder()
        .baseUrl("https://brasilapi.com.br/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(BrasilApiService::class.java)

    private val tesouroApi: TesouroDiretoApi = Retrofit.Builder()
        .baseUrl("https://www.tesourodireto.com.br/")
        .client(okHttpClient)
        .build()
        .create(TesouroDiretoApi::class.java)

    suspend fun getCachedOrDefaultSnapshot(): MarketSnapshot = withContext(Dispatchers.IO) {
        val prefs = appContext.marketCacheStore.data.first()
        val selic = prefs[KEY_SELIC] ?: DEFAULT_SELIC
        val cdi = prefs[KEY_CDI] ?: DEFAULT_CDI
        val ipca = prefs[KEY_IPCA] ?: DEFAULT_IPCA
        val tr = prefs[KEY_TR] ?: DEFAULT_TR
        val refDate = prefs[KEY_REF_DATE] ?: "Referência de mercado"
        val source = prefs[KEY_SOURCE] ?: "Cache local"
        val cachedBondsJson = prefs[KEY_BONDS_JSON]
        val bonds = cachedBondsJson?.let { deserializeBonds(it) }?.takeIf { it.isNotEmpty() }
            ?: emptyList()

        MarketSnapshot(
            selicRate = selic,
            cdiRate = cdi,
            ipcaRate = ipca,
            trRate = tr,
            referenceDate = refDate,
            sourceLabel = source,
            isLive = false,
            treasuryBonds = bonds
        )
    }

    suspend fun fetchLiveMarketRates(): Result<MarketSnapshot> = withContext(Dispatchers.IO) {
        try {
            val snapshot = coroutineScope {
                val bcbSelicDef = async { runCatching { bcbApi.getLatestSeries(432).lastOrNull() }.getOrNull() }
                val bcbCdiDef = async { runCatching { bcbApi.getLatestSeries(4389).lastOrNull() }.getOrNull() }
                val bcbIpcaDef = async { runCatching { bcbApi.getLatestSeries(13522).lastOrNull() }.getOrNull() }
                val bcbTrDef = async { runCatching { bcbApi.getLatestSeries(226).lastOrNull() }.getOrNull() }
                val brasilApiDef = async { runCatching { brasilApi.getTaxas() }.getOrNull() }
                val tesouroDef = async { runCatching { fetchTreasuryBonds() }.getOrNull().orEmpty() }

                val bcbSelic = bcbSelicDef.await()
                val bcbCdi = bcbCdiDef.await()
                val bcbIpca = bcbIpcaDef.await()
                val bcbTr = bcbTrDef.await()
                val brasilTaxas = brasilApiDef.await().orEmpty()
                val bonds = tesouroDef.await()

                val brasilMap = brasilTaxas.associateBy { it.nome.uppercase(Locale.US) }

                val selicVal = bcbSelic?.valor?.replace(",", ".")?.toDoubleOrNull()
                    ?: brasilMap["SELIC"]?.valor
                val cdiVal = bcbCdi?.valor?.replace(",", ".")?.toDoubleOrNull()
                    ?: brasilMap["CDI"]?.valor
                val ipcaVal = bcbIpca?.valor?.replace(",", ".")?.toDoubleOrNull()
                    ?: brasilMap["IPCA"]?.valor
                val trDailyPercent = bcbTr?.valor?.replace(",", ".")?.toDoubleOrNull()
                // BCB series 226 is monthly/period TR %; annualize conservatively if small monthly value
                val trVal = trDailyPercent?.let { raw ->
                    if (raw in 0.0..0.5) (raw * 12.0).coerceIn(0.0, 6.0) else raw.coerceIn(0.0, 10.0)
                }

                val hasBcb = bcbSelic != null || bcbCdi != null || bcbIpca != null
                val hasBrasil = brasilTaxas.isNotEmpty()
                val hasAnyLive = hasBcb || hasBrasil || bonds.isNotEmpty()

                if (!hasAnyLive) {
                    throw IllegalStateException("Não foi possível conectar aos provedores BCB / BrasilAPI / Tesouro Direto.")
                }

                val cached = getCachedOrDefaultSnapshot()
                val sources = buildList {
                    if (hasBcb) add("Banco Central (SGS)")
                    if (!hasBcb && hasBrasil) add("BrasilAPI")
                    if (bonds.isNotEmpty()) add("Tesouro Direto / B3")
                }

                val refDate = bcbCdi?.data?.takeIf { it.isNotBlank() }
                    ?: bcbSelic?.data?.takeIf { it.isNotBlank() }
                    ?: SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(Date())

                MarketSnapshot(
                    selicRate = selicVal ?: cached.selicRate,
                    cdiRate = cdiVal ?: (selicVal?.minus(0.10)?.coerceAtLeast(0.0)) ?: cached.cdiRate,
                    ipcaRate = ipcaVal ?: cached.ipcaRate,
                    trRate = trVal ?: cached.trRate,
                    referenceDate = refDate,
                    sourceLabel = sources.joinToString(" + "),
                    isLive = true,
                    treasuryBonds = if (bonds.isNotEmpty()) bonds else cached.treasuryBonds
                )
            }

            persistSnapshot(snapshot)
            Result.success(snapshot)
        } catch (e: Exception) {
            Log.w(TAG, "Failed fetching live market rates: ${e.message}")
            Result.failure(e)
        }
    }

    private suspend fun fetchTreasuryBonds(): List<TreasuryBondItem> {
        val response = tesouroApi.getTreasuryBondsRaw()
        if (!response.isSuccessful) return emptyList()
        val body = response.body()?.string() ?: return emptyList()
        val root = JSONObject(body)
        val inner = root.optJSONObject("response") ?: root
        val list = inner.optJSONArray("TrsrBdTradgList") ?: return emptyList()

        val nowMs = System.currentTimeMillis()
        val isoParser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val brFormat = SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR"))

        val parsed = mutableListOf<TreasuryBondItem>()
        for (i in 0 until list.length()) {
            val wrapper = list.optJSONObject(i) ?: continue
            val bd = wrapper.optJSONObject("TrsrBd") ?: continue
            val buyRate = bd.optDouble("anulInvstmtRate", 0.0)
            val minInvest = bd.optDouble("minInvstmtAmt", 0.0)
            val unitVal = bd.optDouble("untrInvstmtVal", 0.0)
            // Skip bonds currently unavailable for purchase
            if (buyRate <= 0.0 && minInvest <= 0.0) continue

            val name = bd.optString("nm", "").trim()
            if (name.isBlank()) continue
            val code = bd.optString("cd", i.toString())
            val rawDate = bd.optString("mtrtyDt", "").take(10)
            val parsedDate = runCatching { isoParser.parse(rawDate) }.getOrNull()
            val years = if (parsedDate != null) {
                max(0.25, (parsedDate.time - nowMs) / (1000.0 * 60 * 60 * 24 * 365.25))
            } else {
                3.0
            }
            val displayDate = parsedDate?.let { brFormat.format(it) } ?: rawDate

            val category = when {
                name.contains("Selic", ignoreCase = true) -> "Tesouro Selic"
                name.contains("IPCA", ignoreCase = true) || name.contains("Renda+", ignoreCase = true) || name.contains("Educa+", ignoreCase = true) -> "Tesouro IPCA+"
                else -> "Tesouro Prefixado"
            }

            val rateFormatted = String.format(Locale("pt", "BR"), "%.2f%%", buyRate)
            val rateDisplay = when (category) {
                "Tesouro Selic" -> "SELIC + $rateFormatted"
                "Tesouro IPCA+" -> "IPCA + $rateFormatted"
                else -> "$rateFormatted a.a."
            }

            parsed.add(
                TreasuryBondItem(
                    code = code,
                    name = name,
                    category = category,
                    annualBuyRate = buyRate,
                    rateDisplay = rateDisplay,
                    maturityDate = displayDate,
                    maturityYears = years,
                    minInvestment = minInvest,
                    unitPrice = unitVal
                )
            )
        }
        return parsed.sortedBy { it.maturityYears }
    }

    private suspend fun persistSnapshot(snapshot: MarketSnapshot) {
        appContext.marketCacheStore.edit { prefs ->
            prefs[KEY_SELIC] = snapshot.selicRate
            prefs[KEY_CDI] = snapshot.cdiRate
            prefs[KEY_IPCA] = snapshot.ipcaRate
            prefs[KEY_TR] = snapshot.trRate
            prefs[KEY_REF_DATE] = snapshot.referenceDate
            prefs[KEY_SOURCE] = snapshot.sourceLabel
            if (snapshot.treasuryBonds.isNotEmpty()) {
                prefs[KEY_BONDS_JSON] = serializeBonds(snapshot.treasuryBonds)
            }
        }
    }

    private fun serializeBonds(bonds: List<TreasuryBondItem>): String {
        val arr = JSONArray()
        bonds.forEach { b ->
            arr.put(
                JSONObject().apply {
                    put("code", b.code)
                    put("name", b.name)
                    put("category", b.category)
                    put("annualBuyRate", b.annualBuyRate)
                    put("rateDisplay", b.rateDisplay)
                    put("maturityDate", b.maturityDate)
                    put("maturityYears", b.maturityYears)
                    put("minInvestment", b.minInvestment)
                    put("unitPrice", b.unitPrice)
                }
            )
        }
        return arr.toString()
    }

    private fun deserializeBonds(raw: String): List<TreasuryBondItem> {
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        TreasuryBondItem(
                            code = obj.optString("code"),
                            name = obj.optString("name"),
                            category = obj.optString("category"),
                            annualBuyRate = obj.optDouble("annualBuyRate"),
                            rateDisplay = obj.optString("rateDisplay"),
                            maturityDate = obj.optString("maturityDate"),
                            maturityYears = obj.optDouble("maturityYears", 2.0),
                            minInvestment = obj.optDouble("minInvestment"),
                            unitPrice = obj.optDouble("unitPrice")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        private const val TAG = "MarketRatesRepo"
        private const val DEFAULT_SELIC = 14.25
        private const val DEFAULT_CDI = 14.15
        private const val DEFAULT_IPCA = 4.50
        private const val DEFAULT_TR = 0.90

        private val KEY_SELIC = doublePreferencesKey("selic")
        private val KEY_CDI = doublePreferencesKey("cdi")
        private val KEY_IPCA = doublePreferencesKey("ipca")
        private val KEY_TR = doublePreferencesKey("tr")
        private val KEY_REF_DATE = stringPreferencesKey("ref_date")
        private val KEY_SOURCE = stringPreferencesKey("source")
        private val KEY_BONDS_JSON = stringPreferencesKey("bonds_json")
    }
}
