package com.example.data.repository

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.remote.BancoCentralRatesClient
import com.example.data.remote.BrasilApiService
import com.example.data.remote.TesouroDiretoApi
import com.example.domain.model.MarketSnapshot
import com.example.domain.model.TreasuryBondItem
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.BufferedReader
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.max

private val Context.marketCacheStore: DataStore<Preferences> by preferencesDataStore(name = "market_rates_cache")

class MarketRatesRepository(
    context: Context,
    customBcbClient: BancoCentralRatesClient? = null
) {

    private val appContext = context.applicationContext

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val bcbRatesClient: BancoCentralRatesClient =
        customBcbClient ?: BancoCentralRatesClient.create(baseClient = okHttpClient)

    private val brasilApi: BrasilApiService = Retrofit.Builder()
        .baseUrl("https://brasilapi.com.br/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(BrasilApiService::class.java)

    private val tesouroApi: TesouroDiretoApi = Retrofit.Builder()
        .baseUrl("https://www.tesourotransparente.gov.br/")
        .client(okHttpClient)
        .build()
        .create(TesouroDiretoApi::class.java)

    suspend fun getCachedOrDefaultSnapshot(): MarketSnapshot = withContext(Dispatchers.IO) {
        val prefs = appContext.marketCacheStore.data.first()
        val selic = prefs[KEY_SELIC] ?: DEFAULT_SELIC
        val selicOver = prefs[KEY_SELIC_OVER]
        val cdi = prefs[KEY_CDI] ?: DEFAULT_CDI
        val ipca = prefs[KEY_IPCA] ?: DEFAULT_IPCA
        val tr = prefs[KEY_TR] ?: DEFAULT_TR
        val refDate = prefs[KEY_REF_DATE] ?: "Referência de mercado"
        val source = prefs[KEY_SOURCE] ?: "Cache local"
        val lastUpdated = prefs[KEY_LAST_UPDATED_MS]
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
            treasuryBonds = bonds,
            selicOverRate = selicOver,
            lastUpdatedMillis = lastUpdated
        )
    }

    /**
     * Periodically polls real-time market rates (BCB SGS + Tesouro Direto) while collected.
     */
    fun observeLiveMarketRates(
        pollIntervalMs: Long = BancoCentralRatesClient.DEFAULT_POLL_INTERVAL_MS
    ): Flow<Result<MarketSnapshot>> = flow {
        val safeInterval = pollIntervalMs.coerceAtLeast(60_000L)
        while (currentCoroutineContext().isActive) {
            emit(fetchLiveMarketRates())
            delay(safeInterval)
        }
    }.flowOn(Dispatchers.IO)

    suspend fun fetchLiveMarketRates(): Result<MarketSnapshot> = withContext(Dispatchers.IO) {
        try {
            val snapshot = coroutineScope {
                val bcbDef = async { bcbRatesClient.fetchRealTimeRates().getOrNull() }
                val brasilApiDef = async { runCatching { brasilApi.getTaxas() }.getOrNull() }
                val tesouroDef = async { runCatching { fetchTreasuryBondsResilient() }.getOrNull() }

                val bcbSnapshot = bcbDef.await()
                val brasilTaxas = brasilApiDef.await().orEmpty()
                val bondsResult = tesouroDef.await()
                val bonds = bondsResult?.first.orEmpty()
                val bondsSource = bondsResult?.second

                val brasilMap = brasilTaxas.associateBy { it.nome.uppercase(Locale.US) }

                val selicVal = bcbSnapshot?.selicMeta?.value ?: brasilMap["SELIC"]?.valor
                val selicOverVal = bcbSnapshot?.selicOver?.value
                val cdiVal = bcbSnapshot?.cdiAnnual?.value ?: brasilMap["CDI"]?.valor
                val ipcaVal = bcbSnapshot?.ipca12m?.value ?: brasilMap["IPCA"]?.valor
                val trVal = bcbSnapshot?.trAnnualized?.value

                val hasBcb = bcbSnapshot?.hasAnyRate == true
                val hasBrasil = brasilTaxas.isNotEmpty()
                val hasAnyLive = hasBcb || hasBrasil || bonds.isNotEmpty()

                if (!hasAnyLive) {
                    throw IllegalStateException("Não foi possível conectar aos provedores BCB / BrasilAPI / Tesouro Direto.")
                }

                val cached = getCachedOrDefaultSnapshot()
                val sources = buildList {
                    if (hasBcb) add("Banco Central (SGS)")
                    if (!hasBcb && hasBrasil) add("BrasilAPI")
                    if (bonds.isNotEmpty() && !bondsSource.isNullOrBlank()) add(bondsSource)
                }

                val refDate = bcbSnapshot?.latestReferenceDate
                    ?: SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(Date())

                MarketSnapshot(
                    selicRate = selicVal ?: cached.selicRate,
                    cdiRate = cdiVal ?: (selicVal?.minus(0.10)?.coerceAtLeast(0.0)) ?: cached.cdiRate,
                    ipcaRate = ipcaVal ?: cached.ipcaRate,
                    trRate = trVal ?: cached.trRate,
                    referenceDate = refDate,
                    sourceLabel = sources.joinToString(" + "),
                    isLive = true,
                    treasuryBonds = if (bonds.isNotEmpty()) bonds else cached.treasuryBonds,
                    selicOverRate = selicOverVal ?: cached.selicOverRate,
                    lastUpdatedMillis = bcbSnapshot?.fetchedAtMillis ?: System.currentTimeMillis()
                )
            }

            persistSnapshot(snapshot)
            Result.success(snapshot)
        } catch (e: Exception) {
            Log.w(TAG, "Failed fetching live market rates: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Fast, resilient official Tesouro Direto fetcher:
     * 1. Streams official Tesouro Transparente (Gov.br) CKAN CSV and stops immediately after the
     *    latest business day (~6 KB in < 1s instead of downloading all 15 MB of 2004-present history).
     * 2. If the direct CKAN resource ID ever rotates, queries CKAN package_show dynamically to
     *    discover the current CSV resource URL and streams it with the same early-stop parser.
     */
    private suspend fun fetchTreasuryBondsResilient(): Pair<List<TreasuryBondItem>, String>? {
        // Tier 1: Direct official Tesouro Transparente CSV with early-stop streaming
        streamTesouroTransparenteCsv(URL_TESOURO_TRANSPARENTE_CSV)?.let { bonds ->
            if (bonds.isNotEmpty()) return bonds to "Tesouro Transparente (Gov.br)"
        }

        // Tier 2: Dynamic CKAN metadata discovery in case the resource UUID changed
        val discoveredCsvUrl = discoverCkanCsvUrl()
        if (!discoveredCsvUrl.isNullOrBlank() && discoveredCsvUrl != URL_TESOURO_TRANSPARENTE_CSV) {
            streamTesouroTransparenteCsv(discoveredCsvUrl)?.let { bonds ->
                if (bonds.isNotEmpty()) return bonds to "Tesouro Transparente (Gov.br)"
            }
        }

        return null
    }

    private fun streamTesouroTransparenteCsv(url: String): List<TreasuryBondItem>? {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "text/csv, text/plain, */*")
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
            .build()
        val call = okHttpClient.newCall(request)
        return try {
            call.execute().use { resp ->
                if (!resp.isSuccessful) {
                    runCatching { Log.w(TAG, "Tesouro CSV HTTP ${resp.code} for $url") }
                    return null
                }
                val body = resp.body ?: return null
                BufferedReader(InputStreamReader(body.byteStream(), Charsets.ISO_8859_1)).use { reader ->
                    parseTesouroTransparenteCsv(reader)
                }
            }
        } catch (e: Exception) {
            runCatching { Log.w(TAG, "Tesouro CSV fetch failed: ${e.message}") }
            null
        } finally {
            // Abort the remaining ~14.7 MB of historical rows immediately once we break early
            call.cancel()
        }
    }

    private suspend fun discoverCkanCsvUrl(): String? = runCatching {
        val resp = tesouroApi.getJsonUrl(URL_TESOURO_CKAN_PACKAGE)
        if (!resp.isSuccessful) return@runCatching null
        val raw = resp.body()?.string() ?: return@runCatching null
        val resources = JSONObject(raw)
            .optJSONObject("result")
            ?.optJSONArray("resources")
            ?: return@runCatching null
        for (i in 0 until resources.length()) {
            val res = resources.optJSONObject(i) ?: continue
            val format = res.optString("format", "")
            val url = res.optString("url", "")
            if (format.equals("CSV", ignoreCase = true) && url.startsWith("http")) {
                return@runCatching url
            }
        }
        null
    }.onFailure {
        runCatching { Log.w(TAG, "CKAN discovery failed: ${it.message}") }
    }.getOrNull()

    private suspend fun persistSnapshot(snapshot: MarketSnapshot) {
        appContext.marketCacheStore.edit { prefs ->
            prefs[KEY_SELIC] = snapshot.selicRate
            snapshot.selicOverRate?.let { prefs[KEY_SELIC_OVER] = it }
            prefs[KEY_CDI] = snapshot.cdiRate
            prefs[KEY_IPCA] = snapshot.ipcaRate
            prefs[KEY_TR] = snapshot.trRate
            prefs[KEY_REF_DATE] = snapshot.referenceDate
            prefs[KEY_SOURCE] = snapshot.sourceLabel
            snapshot.lastUpdatedMillis?.let { prefs[KEY_LAST_UPDATED_MS] = it }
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
        private const val DEFAULT_SELIC = 13.75
        private const val DEFAULT_CDI = 13.65
        private const val DEFAULT_IPCA = 4.63
        private const val DEFAULT_TR = 1.73

        private const val URL_TESOURO_TRANSPARENTE_CSV =
            "https://www.tesourotransparente.gov.br/ckan/dataset/df56aa42-484a-4a59-8184-7676580c81e3/resource/796d2059-14e9-44e3-80c9-2d9e30b405c1/download/precotaxatesourodireto.csv"
        private const val URL_TESOURO_CKAN_PACKAGE =
            "https://www.tesourotransparente.gov.br/ckan/api/3/action/package_show?id=taxas-dos-titulos-ofertados-pelo-tesouro-direto"

        private val KEY_SELIC = doublePreferencesKey("selic")
        private val KEY_SELIC_OVER = doublePreferencesKey("selic_over")
        private val KEY_CDI = doublePreferencesKey("cdi")
        private val KEY_IPCA = doublePreferencesKey("ipca")
        private val KEY_TR = doublePreferencesKey("tr")
        private val KEY_REF_DATE = stringPreferencesKey("ref_date")
        private val KEY_SOURCE = stringPreferencesKey("source")
        private val KEY_LAST_UPDATED_MS = longPreferencesKey("last_updated_ms")
        private val KEY_BONDS_JSON = stringPreferencesKey("bonds_json")

        internal fun parseTreasuryBondsJson(
            body: String,
            nowMs: Long = System.currentTimeMillis()
        ): List<TreasuryBondItem> {
            val root = JSONObject(body)
            val inner = root.optJSONObject("response") ?: root
            val list = inner.optJSONArray("TrsrBdTradgList") ?: return emptyList()

            val isoParser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val brFormat = SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR"))

            val parsed = mutableListOf<TreasuryBondItem>()
            for (i in 0 until list.length()) {
                val wrapper = list.optJSONObject(i) ?: continue
                val bd = wrapper.optJSONObject("TrsrBd") ?: continue
                val buyRate = bd.optDouble("anulInvstmtRate", 0.0)
                val minInvest = bd.optDouble("minInvstmtAmt", 0.0)
                val unitVal = bd.optDouble("untrInvstmtVal", 0.0)
                if (buyRate <= 0.0 && minInvest <= 0.0) continue

                val name = bd.optString("nm", "").trim()
                if (name.isBlank()) continue
                val code = bd.optString("cd", i.toString())
                val rawDate = bd.optString("mtrtyDt", "").take(10)
                val parsedDate = runCatching { isoParser.parse(rawDate) }.getOrNull()
                if (parsedDate != null && parsedDate.time <= nowMs) continue

                val years = if (parsedDate != null) {
                    max(0.25, (parsedDate.time - nowMs) / (1000.0 * 60 * 60 * 24 * 365.25))
                } else {
                    3.0
                }
                val displayDate = parsedDate?.let { brFormat.format(it) } ?: rawDate
                val category = classifyBondCategory(name)

                parsed.add(
                    TreasuryBondItem(
                        code = code,
                        name = name,
                        category = category,
                        annualBuyRate = buyRate,
                        rateDisplay = formatBondRateDisplay(category, buyRate),
                        maturityDate = displayDate,
                        maturityYears = years,
                        minInvestment = minInvest,
                        unitPrice = unitVal
                    )
                )
            }
            return parsed.sortedBy { it.maturityYears }
        }

        internal fun parseTesouroTransparenteCsv(
            reader: BufferedReader,
            nowMs: Long = System.currentTimeMillis()
        ): List<TreasuryBondItem> {
            val headerLine = reader.readLine() ?: return emptyList()
            val delimiter = if (headerLine.contains(';')) ';' else ','
            val brParser = SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).apply { isLenient = false }
            val isoParser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            val brFormat = SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR"))

            data class CsvBondRow(
                val tipo: String,
                val maturityStr: String,
                val maturityMs: Long,
                val baseDateMs: Long,
                val buyRate: Double,
                val buyPu: Double
            )

            var latestBaseDateMs = 0L
            var consecutiveOlderRows = 0
            val latestByBond = HashMap<String, CsvBondRow>(64)

            while (true) {
                val line = reader.readLine() ?: break
                if (line.isBlank()) continue
                val parts = line.split(delimiter)
                if (parts.size < 6) continue

                val tipo = parts[0].trim().removeSurrounding("\"")
                val vencRaw = parts[1].trim().removeSurrounding("\"")
                val baseRaw = parts[2].trim().removeSurrounding("\"")
                val taxaCompra = parseBrDecimal(parts[3])
                val puCompra = parseBrDecimal(parts[5])

                if (tipo.isBlank() || taxaCompra <= 0.0) continue
                val baseDate = parseDateFlexible(baseRaw, brParser, isoParser) ?: continue
                val baseMs = baseDate.time

                // Official Gov.br CSV is ordered newest-date-first (~58 rows per business day).
                // Stop immediately once we enter a prior date so we read ~6 KB instead of 15 MB.
                if (latestBaseDateMs > 0L && baseMs < latestBaseDateMs) {
                    consecutiveOlderRows++
                    if (latestByBond.isNotEmpty() && consecutiveOlderRows >= 25) {
                        break
                    }
                    if (baseMs < latestBaseDateMs - 7L * 24L * 3600L * 1000L) {
                        continue
                    }
                } else {
                    consecutiveOlderRows = 0
                }

                val vencDate = parseDateFlexible(vencRaw, brParser, isoParser) ?: continue
                val vencMs = vencDate.time
                if (vencMs <= nowMs) continue

                if (baseMs > latestBaseDateMs) {
                    latestBaseDateMs = baseMs
                }

                val key = "$tipo|$vencRaw"
                val existing = latestByBond[key]
                if (existing == null || baseMs >= existing.baseDateMs) {
                    latestByBond[key] = CsvBondRow(
                        tipo = tipo,
                        maturityStr = brFormat.format(vencDate),
                        maturityMs = vencMs,
                        baseDateMs = baseMs,
                        buyRate = taxaCompra,
                        buyPu = puCompra
                    )
                }
            }

            if (latestBaseDateMs == 0L) return emptyList()

            // Keep only bonds quoted on the latest available business day (within 2 days window)
            val cutoffMs = latestBaseDateMs - 2L * 24L * 3600L * 1000L
            return latestByBond.values
                .filter { it.baseDateMs >= cutoffMs }
                .map { row ->
                    val yearSuffix = row.maturityStr.takeLast(4)
                    val displayName = if (row.tipo.contains(yearSuffix)) row.tipo else "${row.tipo} $yearSuffix"
                    val category = classifyBondCategory(row.tipo)
                    val years = max(0.25, (row.maturityMs - nowMs) / (1000.0 * 60 * 60 * 24 * 365.25))
                    val minInv = if (row.buyPu > 0.0) max(30.0, row.buyPu * 0.01) else 35.0
                    TreasuryBondItem(
                        code = "${row.tipo}_${row.maturityStr}".replace(Regex("[^a-zA-Z0-9_]"), "_"),
                        name = displayName,
                        category = category,
                        annualBuyRate = row.buyRate,
                        rateDisplay = formatBondRateDisplay(category, row.buyRate),
                        maturityDate = row.maturityStr,
                        maturityYears = years,
                        minInvestment = minInv,
                        unitPrice = row.buyPu
                    )
                }
                .sortedBy { it.maturityYears }
        }

        private fun classifyBondCategory(name: String): String = when {
            name.contains("Selic", ignoreCase = true) -> "Tesouro Selic"
            name.contains("IGPM", ignoreCase = true) ||
                name.contains("IGP-M", ignoreCase = true) -> "Tesouro IGP-M+"
            name.contains("IPCA", ignoreCase = true) ||
                name.contains("Renda+", ignoreCase = true) ||
                name.contains("Educa+", ignoreCase = true) -> "Tesouro IPCA+"
            else -> "Tesouro Prefixado"
        }

        private fun formatBondRateDisplay(category: String, buyRate: Double): String {
            val rateFormatted = String.format(Locale("pt", "BR"), "%.2f%%", buyRate)
            return when (category) {
                "Tesouro Selic" -> "SELIC + $rateFormatted"
                "Tesouro IPCA+" -> "IPCA + $rateFormatted"
                "Tesouro IGP-M+" -> "IGP-M + $rateFormatted"
                else -> "$rateFormatted a.a."
            }
        }

        private fun parseBrDecimal(raw: String): Double {
            val clean = raw.trim().removeSurrounding("\"")
            if (clean.isBlank()) return 0.0
            val normalized = if (clean.contains(',') && clean.contains('.')) {
                clean.replace(".", "").replace(",", ".")
            } else {
                clean.replace(",", ".")
            }
            return normalized.toDoubleOrNull() ?: 0.0
        }

        private fun parseDateFlexible(
            raw: String,
            brParser: SimpleDateFormat,
            isoParser: SimpleDateFormat
        ): Date? {
            return runCatching { brParser.parse(raw) }.getOrNull()
                ?: runCatching { isoParser.parse(raw.take(10)) }.getOrNull()
        }
    }
}
