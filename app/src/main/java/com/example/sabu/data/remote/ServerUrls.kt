package com.example.sabu.data.remote

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

object ServerUrls {

    fun reachable(url: String, baseUrl: String): String {
        val base = baseUrl.toHttpUrlOrNull() ?: return url
        if (url.startsWith("/") && !url.startsWith("//")) return base.resolve(url)?.toString() ?: url
        val parsed = url.toHttpUrlOrNull() ?: return url
        if (!isLoopback(parsed.host) || isLoopback(base.host)) return url
        return parsed.newBuilder().scheme(base.scheme).host(base.host).port(base.port).build().toString()
    }

    fun isLoopback(host: String): Boolean {
        val h = host.lowercase().trim('[', ']')
        return h == "localhost" || h.startsWith("127.") || h == "0.0.0.0" || h == "::1"
    }
}
