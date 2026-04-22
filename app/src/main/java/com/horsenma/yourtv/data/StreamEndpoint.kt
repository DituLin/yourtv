package com.horsenma.yourtv.data

import com.google.gson.annotations.SerializedName
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class StreamEndpoint(
    @SerializedName("url") @SerialName("url") val url: String,
    @SerializedName("headers") @SerialName("headers") val headers: Map<String, String> = emptyMap(),
    @SerializedName("quality") @SerialName("quality") val quality: String? = null,
    @SerializedName("origin") @SerialName("origin") val origin: String = "",
    @SerializedName("lastCheckedAt") @SerialName("lastCheckedAt") val lastCheckedAt: Long = 0L,
    @SerializedName("lastSuccessAt") @SerialName("lastSuccessAt") val lastSuccessAt: Long = 0L,
    @SerializedName("failureCount") @SerialName("failureCount") val failureCount: Int = 0,
    @SerializedName("averageStartupMs") @SerialName("averageStartupMs") val averageStartupMs: Long? = null,
    @SerializedName("score") @SerialName("score") val score: Int = 0
)
