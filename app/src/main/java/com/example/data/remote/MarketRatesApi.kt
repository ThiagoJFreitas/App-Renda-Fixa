package com.example.data.remote

import com.squareup.moshi.JsonClass
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Streaming
import retrofit2.http.Url

@JsonClass(generateAdapter = true)
data class BrasilApiTaxa(
    val nome: String = "",
    val valor: Double = 0.0
)

interface BrasilApiService {
    @GET("api/taxas/v1")
    suspend fun getTaxas(): List<BrasilApiTaxa>
}

interface TesouroDiretoApi {
    @Headers(
        "Accept: application/json, text/javascript, */*; q=0.01",
        "Accept-Language: pt-BR,pt;q=0.9,en-US;q=0.8",
        "User-Agent: Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    )
    @GET
    suspend fun getJsonUrl(@Url url: String): Response<ResponseBody>

    @Streaming
    @Headers(
        "Accept: text/csv, text/plain, */*",
        "User-Agent: Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36"
    )
    @GET
    suspend fun streamCsvUrl(@Url url: String): Response<ResponseBody>
}
