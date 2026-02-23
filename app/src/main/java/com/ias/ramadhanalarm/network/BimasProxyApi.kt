package com.ias.ramadhanalarm.network

import retrofit2.http.GET
import retrofit2.http.Query

interface BimasProxyApi {

    @GET("/api/imsakiyah")
    suspend fun getCities(
        @Query("action") action: String = "getCities",
        @Query("prov") prov: String
    ): CitiesResponse

    @GET("/api/imsakiyah")
    suspend fun getShalat(
        @Query("action") action: String = "getShalat",
        @Query("prov") prov: String,
        @Query("kota") kota: String,
        @Query("tahun") tahun: Int,
        @Query("bulan") bulan: Int
    ): ShalatResponse
}