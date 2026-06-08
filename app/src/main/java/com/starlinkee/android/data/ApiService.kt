package com.starlinkee.android.data

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

data class PlateResponse(
    val plate_number: String,
    val nfc_uid: String?,
    val subscription_id: Int?,
    val plate_language: String
)

data class AssignNfcRequest(
    val plate_number: String,
    val nfc_uid: String,
    val idempotency_key: String
)

data class AssignNfcResponse(
    val nfc_url: String
)

interface ApiService {
    @GET("api/mobile/plates/{plate_number}")
    suspend fun getPlate(@Path("plate_number") plateNumber: String): Response<PlateResponse>

    @POST("api/mobile/plates/assign-nfc")
    suspend fun assignNfc(@Body body: AssignNfcRequest): Response<AssignNfcResponse>
}
