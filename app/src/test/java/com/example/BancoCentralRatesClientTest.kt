package com.example

import com.example.data.remote.BancoCentralApiService
import com.example.data.remote.BancoCentralRatesClient
import com.example.data.remote.BcbSeries
import com.example.data.remote.BcbSgsObservation
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class BancoCentralRatesClientTest {

    private class FakeBcbApiService(
        private val responses: Map<Int, Response<List<BcbSgsObservation>>>
    ) : BancoCentralApiService {

        override suspend fun getLatestObservations(
            seriesCode: Int,
            count: Int
        ): Response<List<BcbSgsObservation>> {
            return responses[seriesCode] ?: Response.error(
                404,
                "Not Found".toResponseBody("text/plain".toMediaType())
            )
        }

        override suspend fun getObservationsByDateRange(
            seriesCode: Int,
            startDate: String,
            endDate: String
        ): Response<List<BcbSgsObservation>> {
            return getLatestObservations(seriesCode, 12)
        }
    }

    @Test
    fun moshiParsesOfficialBcbSgsJsonPayload() {
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val listType = Types.newParameterizedType(List::class.java, BcbSgsObservation::class.java)
        val adapter = moshi.adapter<List<BcbSgsObservation>>(listType)

        val json = """[{"data":"26/11/2026","valor":"13.50"},{"data":"27/11/2026","valor":"13.75"}]"""
        val parsed = adapter.fromJson(json)

        assertNotNull(parsed)
        assertEquals(2, parsed!!.size)
        assertEquals("27/11/2026", parsed[1].data)
        assertEquals(13.75, parsed[1].parsedValue()!!, 0.0001)
    }

    @Test
    fun fetchesAllSeriesConcurrentlyAndCompoundsMonthlyTr() = runTest {
        val monthlyTrObs = List(12) { idx ->
            BcbSgsObservation(data = "01/${"%02d".format(idx + 1)}/2026", valor = "0.14")
        }
        val fakeApi = FakeBcbApiService(
            mapOf(
                BcbSeries.SELIC_META.code to Response.success(
                    listOf(
                        BcbSgsObservation("26/11/2026", "13.50"),
                        BcbSgsObservation("27/11/2026", "13.75")
                    )
                ),
                BcbSeries.SELIC_OVER.code to Response.success(
                    listOf(BcbSgsObservation("27/11/2026", "13.65"))
                ),
                BcbSeries.CDI_ANNUAL.code to Response.success(
                    listOf(BcbSgsObservation("27/11/2026", "13.65"))
                ),
                BcbSeries.IPCA_12M.code to Response.success(
                    listOf(BcbSgsObservation("01/10/2026", "4.63"))
                ),
                BcbSeries.TR_MONTHLY.code to Response.success(monthlyTrObs)
            )
        )

        val client = BancoCentralRatesClient(fakeApi, clockMillis = { 1796000000000L })
        val result = client.fetchRealTimeRates()

        assertTrue(result.isSuccess)
        val snapshot = result.getOrThrow()
        assertEquals(13.75, snapshot.selicMeta!!.value, 0.001)
        assertEquals(0.25, snapshot.selicMeta.delta!!, 0.001)
        assertEquals(13.65, snapshot.selicOver!!.value, 0.001)
        assertEquals(13.65, snapshot.cdiAnnual!!.value, 0.001)
        assertEquals(4.63, snapshot.ipca12m!!.value, 0.001)
        // (1 + 0.0014)^12 - 1 = 1.693%
        assertEquals(1.693, snapshot.trAnnualized!!.value, 0.01)
        assertEquals("27/11/2026", snapshot.latestReferenceDate)
        assertEquals(1796000000000L, snapshot.fetchedAtMillis)
    }

    @Test
    fun fallsBackToDailyTrAndHandlesPartialSeriesFailure() = runTest {
        val fakeApi = FakeBcbApiService(
            mapOf(
                BcbSeries.SELIC_META.code to Response.success(
                    listOf(BcbSgsObservation("27/11/2026", "14,25"))
                ),
                // CDI returns HTTP 503
                BcbSeries.CDI_ANNUAL.code to Response.error(
                    503,
                    "Service Unavailable".toResponseBody("text/plain".toMediaType())
                ),
                // Monthly TR returns 500 -> triggers fallback to daily TR (226)
                BcbSeries.TR_MONTHLY.code to Response.error(
                    500,
                    "Error".toResponseBody("text/plain".toMediaType())
                ),
                BcbSeries.TR_DAILY.code to Response.success(
                    listOf(BcbSgsObservation("27/11/2026", "0.10"))
                )
            )
        )

        val client = BancoCentralRatesClient(fakeApi)
        val result = client.fetchRealTimeRates()

        assertTrue(result.isSuccess)
        val snapshot = result.getOrThrow()
        assertEquals(14.25, snapshot.selicMeta!!.value, 0.001)
        assertNull(snapshot.cdiAnnual)
        // (1 + 0.001)^12 - 1 = 1.2066%
        assertEquals(1.2066, snapshot.trAnnualized!!.value, 0.01)
    }

    @Test
    fun failsGracefullyWhenAllBcbSeriesFail() = runTest {
        val fakeApi = FakeBcbApiService(emptyMap())
        val client = BancoCentralRatesClient(fakeApi)

        val result = client.fetchRealTimeRates()
        assertTrue(result.isFailure)
    }

    @Test
    fun observeRealTimeRatesEmitsInitialLiveSnapshot() = runTest {
        val fakeApi = FakeBcbApiService(
            mapOf(
                BcbSeries.SELIC_META.code to Response.success(
                    listOf(BcbSgsObservation("27/11/2026", "13.75"))
                )
            )
        )
        val client = BancoCentralRatesClient(fakeApi)
        val emission = client.observeRealTimeRates(pollIntervalMs = 60_000L).first()

        assertTrue(emission.isSuccess)
        assertEquals(13.75, emission.getOrThrow().selicMeta!!.value, 0.001)
    }
}
