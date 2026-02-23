package com.ias.ramadhanalarm.network

data class CitiesResponse(
    val success: Boolean,
    val data: List<CityItem> = emptyList()
)

data class CityItem(
    val value: String,
    val text: String
)

data class ShalatResponse(
    val success: Boolean,
    val type: String? = null,
    val provinsi: String? = null,
    val kota: String? = null,
    val tahun: String? = null,
    val bulan: String? = null,
    val hijriah: String? = null,
    val data: List<Map<String, String>> = emptyList()
)