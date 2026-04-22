package com.horsenma.yourtv.models

import com.horsenma.yourtv.data.StreamEndpoint
import com.horsenma.yourtv.data.TV

object SourceRegistry {
    const val DEFAULT_ORIGIN = "legacy"

    fun endpointsFor(tv: TV, origin: String = DEFAULT_ORIGIN): List<StreamEndpoint> {
        if (tv.endpoints.isNotEmpty()) {
            return tv.endpoints
                .filter { it.url.isNotBlank() }
                .distinctBy { endpointKey(it.url, it.headers) }
                .sortedWith(compareByDescending<StreamEndpoint> { it.score }
                    .thenBy { it.failureCount }
                    .thenByDescending { it.lastSuccessAt })
        }

        return tv.uris
            .filter { it.isNotBlank() }
            .distinct()
            .map { url ->
                StreamEndpoint(
                    url = url,
                    headers = tv.headers.orEmpty(),
                    origin = origin
                )
            }
    }

    fun withEndpoints(tv: TV, endpoints: List<StreamEndpoint>): TV {
        val normalized = endpoints
            .filter { it.url.isNotBlank() }
            .distinctBy { endpointKey(it.url, it.headers) }

        return tv.copy(
            endpoints = normalized,
            uris = normalized.map { it.url },
            headers = normalized.firstOrNull()?.headers ?: tv.headers
        )
    }

    private fun endpointKey(url: String, headers: Map<String, String>): String {
        return url + "|" + headers.entries
            .sortedBy { it.key.lowercase() }
            .joinToString("&") { "${it.key.lowercase()}=${it.value}" }
    }
}
