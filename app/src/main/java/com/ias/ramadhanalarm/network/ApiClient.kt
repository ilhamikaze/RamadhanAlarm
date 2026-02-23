package com.ias.ramadhanalarm.network

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object ApiClient {

    // GANTI ini dengan URL deploy kamu (vercel / server kamu)
    private const val BASE_URL = "https://YOUR-DEPLOY-DOMAIN.com/"

    private val okHttp: OkHttpClient by lazy {
        val log = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        OkHttpClient.Builder()
            .addInterceptor(log)
            .build()
    }

    val bimasApi: BimasProxyApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttp)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(BimasProxyApi::class.java)
    }
}