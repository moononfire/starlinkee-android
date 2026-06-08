package com.starlinkee.android.data

import com.starlinkee.android.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

sealed class PlateResult {
    data class Found(val plateNumber: String, val alreadyTagged: Boolean) : PlateResult()
    object NotFound : PlateResult()
    object Unauthorized : PlateResult()
    data class Error(val message: String) : PlateResult()
}

sealed class AssignResult {
    data class Success(val nfcUrl: String) : AssignResult()
    object Conflict : AssignResult()
    object PlateNotFound : AssignResult()
    object Unauthorized : AssignResult()
    data class Error(val message: String) : AssignResult()
}

class PlateRepository(private val apiKey: String) {

    private val api: ApiService by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }
        val client = OkHttpClient.Builder()
            .addInterceptor(logging)
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .addHeader("X-Mobile-Key", apiKey)
                    .build()
                chain.proceed(request)
            }
            .build()

        Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }

    suspend fun verifyPlate(plateNumber: String): PlateResult {
        return try {
            val response = api.getPlate(plateNumber)
            when (response.code()) {
                200 -> {
                    val body = response.body()!!
                    PlateResult.Found(
                        plateNumber = body.plate_number,
                        alreadyTagged = body.nfc_uid != null
                    )
                }
                401 -> PlateResult.Unauthorized
                404 -> PlateResult.NotFound
                else -> PlateResult.Error("HTTP ${response.code()}")
            }
        } catch (e: Exception) {
            PlateResult.Error(e.message ?: "Network error")
        }
    }

    suspend fun assignNfc(
        plateNumber: String,
        nfcUid: String,
        idempotencyKey: String
    ): AssignResult {
        return try {
            val response = api.assignNfc(
                AssignNfcRequest(
                    plate_number = plateNumber,
                    nfc_uid = nfcUid,
                    idempotency_key = idempotencyKey
                )
            )
            when (response.code()) {
                200 -> AssignResult.Success(response.body()!!.nfc_url)
                401 -> AssignResult.Unauthorized
                409 -> AssignResult.Conflict
                422 -> AssignResult.PlateNotFound
                else -> AssignResult.Error("HTTP ${response.code()}")
            }
        } catch (e: Exception) {
            AssignResult.Error(e.message ?: "Network error")
        }
    }
}
