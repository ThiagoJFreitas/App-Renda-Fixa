package com.example.data.remote

import com.squareup.moshi.JsonClass
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Path

@JsonClass(generateAdapter = true)
data class BcbSgsEntry(
    val data: String = "",
    val valor: String = "0"
)

@JsonClass(generateAdapter = true)
data class BrasilApiTaxa(
    val nome: String = "",
    val valor: Double = 0.0
)

interface BcbSgsApi {
    @GET("dados/serie/bcdata.sgs.{seriesCode}/dados/ultimos/1?formato=json")
    suspend fun getLatestSeries(@Path("seriesCode") seriesCode: Int): List<BcbSgsEntry>
}

interface BrasilApiService {
    @GET("api/taxas/v1")
    suspend fun getTaxas(): List<BrasilApiTaxa>
}

interface TesouroDiretoApi {
    @Headers(
        "Accept: application/json",
        "User-Agent: Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36"
    )
    @GET("json/br/com/b3/tesourodireto/service/api/treasurybondsinfo.json")
    suspend fun getTreasuryBondsRaw(): Response<ResponseBody>
}
