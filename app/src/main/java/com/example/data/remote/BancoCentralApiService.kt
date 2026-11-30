package com.example.data.remote

import android.util.Log
import com.example.BuildConfig
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Path
import retrofit2.http.Query
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.math.pow

/**
 * Official Banco Central do Brasil (BCB) SGS (Sistema Gerenciador de Séries Temporais)
 * interest rate and inflation series codes.
 */
enum class BcbSeries(
    val code: Int,
    val displayName: String
) {
    SELIC_META(432, "Taxa Selic Meta (Copom)"),
    SELIC_OVER(1178, "Taxa Selic Efetiva (Over a.a.)"),
    CDI_ANNUAL(4389, "Taxa CDI Anualizada (B3)"),
    IPCA_12M(13522, "IPCA Acumulado 12 meses"),
    TR_DAILY(226, "Taxa Referencial (TR Diária)"),
    TR_MONTHLY(7811, "Taxa Referencial (TR Mensal)"),
    POUPANCA_MONTHLY(195, "Poupança (Rendimento Mensal)")
}

/**
 * Raw observation returned by the Banco Central do Brasil SGS JSON API:
 * `[{"data":"27/11/2026","valor":"13.75"}]`
 */
@JsonClass(generateAdapter = true)
data class BcbSgsObservation(
    val data: String = "",
    val valor: String = ""
) {
    fun parsedValue(): Double? {
        val cleaned = valor.trim()
        if (cleaned.isEmpty()) return null
        val normalized = if (cleaned.contains(',') && cleaned.contains('.')) {
            cleaned.replace(".", "").replace(",", ".")
        } else {
            cleaned.replace(",", ".")
        }
        return normalized.toDoubleOrNull()
    }
}

/**
 * Parsed real-time quote for a single BCB SGS series, including its previous observation
 * so callers can compute daily/monthly variations.
 */
data class BcbRateQuote(
    val series: BcbSeries,
    val value: Double,
    val referenceDate: String,
    val previousValue: Double? = null
) {
    val delta: Double?
        get() = previousValue?.let { value - it }
}

/**
 * Aggregated real-time interest rate snapshot fetched directly from Banco Central do Brasil.
 */
data class BcbInterestRatesSnapshot(
    val selicMeta: BcbRateQuote? = null,
    val selicOver: BcbRateQuote? = null,
    val cdiAnnual: BcbRateQuote? = null,
    val ipca12m: BcbRateQuote? = null,
    val trAnnualized: BcbRateQuote? = null,
    val fetchedAtMillis: Long = System.currentTimeMillis()
) {
    val hasAnyRate: Boolean
        get() = selicMeta != null || selicOver != null || cdiAnnual != null || ipca12m != null || trAnnualized != null

    val latestReferenceDate: String?
        get() = cdiAnnual?.referenceDate?.takeIf { it.isNotBlank() }
            ?: selicOver?.referenceDate?.takeIf { it.isNotBlank() }
            ?: selicMeta?.referenceDate?.takeIf { it.isNotBlank() }
            ?: ipca12m?.referenceDate?.takeIf { it.isNotBlank() }
            ?: trAnnualized?.referenceDate?.takeIf { it.isNotBlank() }
}

/**
 * Retrofit service interface for the official Banco Central do Brasil Open Data SGS API.
 * Documentation: https://dadosabertos.bcb.gov.br/
 */
interface BancoCentralApiService {

    /**
     * Fetches the latest [count] observations for a given BCB SGS [seriesCode].
     */
    @Headers(
        "Accept: application/json",
        "Cache-Control: no-cache"
    )
    @GET("dados/serie/bcdata.sgs.{seriesCode}/dados/ultimos/{count}?formato=json")
    suspend fun getLatestObservations(
        @Path("seriesCode") seriesCode: Int,
        @Path("count") count: Int = 1
    ): Response<List<BcbSgsObservation>>

    /**
     * Fetches observations for a given BCB SGS [seriesCode] within a date range
     * formatted as `dd/MM/yyyy`.
     */
    @Headers(
        "Accept: application/json",
        "Cache-Control: no-cache"
    )
    @GET("dados/serie/bcdata.sgs.{seriesCode}/dados?formato=json")
    suspend fun getObservationsByDateRange(
        @Path("seriesCode") seriesCode: Int,
        @Query("dataInicial") startDate: String,
        @Query("dataFinal") endDate: String
    ): Response<List<BcbSgsObservation>>

    companion object {
        const val BASE_URL = "https://api.bcb.gov.br/"
    }
}

/**
 * High-level client built over [BancoCentralApiService] that fetches Selic Meta, Selic Over,
 * CDI, IPCA (12m), and compounded 12-month TR concurrently with resilient per-series error handling
 * and reactive real-time polling support.
 */
class BancoCentralRatesClient(
    private val apiService: BancoCentralApiService,
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) {

    /**
     * Fetches the latest interest rates concurrently from the Banco Central do Brasil API.
     * Succeeds as long as at least one official series responds with valid data.
     */
    suspend fun fetchRealTimeRates(): Result<BcbInterestRatesSnapshot> = withContext(Dispatchers.IO) {
        try {
            val snapshot = coroutineScope {
                val selicMetaDef = async { fetchLatestQuote(BcbSeries.SELIC_META, count = 2) }
                val selicOverDef = async { fetchLatestQuote(BcbSeries.SELIC_OVER, count = 2) }
                val cdiDef = async { fetchLatestQuote(BcbSeries.CDI_ANNUAL, count = 2) }
                val ipcaDef = async { fetchLatestQuote(BcbSeries.IPCA_12M, count = 2) }
                val trDef = async { fetchAnnualizedTrQuote() }

                BcbInterestRatesSnapshot(
                    selicMeta = selicMetaDef.await(),
                    selicOver = selicOverDef.await(),
                    cdiAnnual = cdiDef.await(),
                    ipca12m = ipcaDef.await(),
                    trAnnualized = trDef.await(),
                    fetchedAtMillis = clockMillis()
                )
            }

            if (!snapshot.hasAnyRate) {
                Result.failure(
                    IOException("Banco Central do Brasil (SGS) não retornou dados válidos de taxas.")
                )
            } else {
                Result.success(snapshot)
            }
        } catch (e: Exception) {
            logWarning("Error fetching BCB real-time rates: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Fetches the latest [count] raw observations for a single [series].
     */
    suspend fun fetchSeriesHistory(
        series: BcbSeries,
        count: Int = 12
    ): Result<List<BcbSgsObservation>> = withContext(Dispatchers.IO) {
        runCatching {
            val response = apiService.getLatestObservations(series.code, count.coerceIn(1, 365))
            if (!response.isSuccessful) {
                throw IOException("BCB SGS HTTP ${response.code()} for series ${series.code}")
            }
            response.body().orEmpty().filter { it.parsedValue() != null }
        }
    }

    /**
     * Emits real-time interest rate snapshots from the Banco Central do Brasil API on a fixed
     * polling cadence while the collector is active.
     */
    fun observeRealTimeRates(
        pollIntervalMs: Long = DEFAULT_POLL_INTERVAL_MS
    ): Flow<Result<BcbInterestRatesSnapshot>> = flow {
        val safeInterval = pollIntervalMs.coerceAtLeast(MIN_POLL_INTERVAL_MS)
        while (currentCoroutineContext().isActive) {
            emit(fetchRealTimeRates())
            delay(safeInterval)
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun fetchLatestQuote(series: BcbSeries, count: Int): BcbRateQuote? {
        return runCatching {
            val response = apiService.getLatestObservations(series.code, count)
            if (!response.isSuccessful) {
                logWarning("BCB series ${series.code} returned HTTP ${response.code()}")
                return null
            }
            val valid = response.body().orEmpty().mapNotNull { obs ->
                obs.parsedValue()?.let { value -> obs.data.trim() to value }
            }
            val latest = valid.lastOrNull() ?: return null
            val previous = if (valid.size >= 2) valid[valid.size - 2].second else null
            BcbRateQuote(
                series = series,
                value = latest.second,
                referenceDate = latest.first,
                previousValue = previous
            )
        }.onFailure { err ->
            logWarning("Failed fetching BCB series ${series.code}: ${err.message}")
        }.getOrNull()
    }

    private fun logWarning(message: String) {
        runCatching { Log.w(TAG, message) }
    }

    /**
     * Computes exact 12-month compounded Taxa Referencial (TR) from monthly series 7811,
     * falling back to annualized compounding of daily reference series 226 if needed.
     */
    private suspend fun fetchAnnualizedTrQuote(): BcbRateQuote? {
        val monthlyTr = runCatching {
            val response = apiService.getLatestObservations(BcbSeries.TR_MONTHLY.code, 12)
            if (!response.isSuccessful) return@runCatching null
            val valid = response.body().orEmpty().mapNotNull { obs ->
                obs.parsedValue()?.let { value -> obs.data.trim() to value }
            }
            if (valid.isEmpty()) return@runCatching null
            val compoundedFactor = valid.fold(1.0) { acc, (_, monthlyPct) ->
                acc * (1.0 + monthlyPct / 100.0)
            }
            val annualPct = ((compoundedFactor - 1.0) * 100.0).coerceIn(0.0, 12.0)
            BcbRateQuote(
                series = BcbSeries.TR_MONTHLY,
                value = annualPct,
                referenceDate = valid.last().first
            )
        }.getOrNull()

        if (monthlyTr != null) return monthlyTr

        return runCatching {
            val response = apiService.getLatestObservations(BcbSeries.TR_DAILY.code, 1)
            if (!response.isSuccessful) return@runCatching null
            val latest = response.body().orEmpty().lastOrNull() ?: return@runCatching null
            val raw = latest.parsedValue() ?: return@runCatching null
            val annualPct = if (raw in 0.0..1.0) {
                (((1.0 + raw / 100.0).pow(12.0) - 1.0) * 100.0).coerceIn(0.0, 12.0)
            } else {
                raw.coerceIn(0.0, 12.0)
            }
            BcbRateQuote(
                series = BcbSeries.TR_DAILY,
                value = annualPct,
                referenceDate = latest.data.trim()
            )
        }.getOrNull()
    }

    companion object {
        private const val TAG = "BcbRatesClient"
        const val DEFAULT_POLL_INTERVAL_MS = 15L * 60L * 1000L // 15 minutes
        private const val MIN_POLL_INTERVAL_MS = 30L * 1000L

        fun create(
            baseClient: OkHttpClient? = null,
            baseUrl: String = BancoCentralApiService.BASE_URL
        ): BancoCentralRatesClient {
            val okHttpBuilder = (baseClient?.newBuilder() ?: OkHttpClient.Builder())
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .followRedirects(true)

            if (BuildConfig.DEBUG) {
                val logging = HttpLoggingInterceptor { msg -> Log.d(TAG, msg) }.apply {
                    level = HttpLoggingInterceptor.Level.BASIC
                }
                okHttpBuilder.addInterceptor(logging)
            }

            val moshi = Moshi.Builder()
                .addLast(KotlinJsonAdapterFactory())
                .build()

            val service = Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(okHttpBuilder.build())
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(BancoCentralApiService::class.java)

            return BancoCentralRatesClient(service)
        }
    }
}
