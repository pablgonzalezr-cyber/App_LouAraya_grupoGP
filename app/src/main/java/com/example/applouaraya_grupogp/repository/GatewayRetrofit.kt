package com.example.applouaraya_grupogp.repository

import com.example.applouaraya_grupogp.BuildConfig
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

internal object GatewayRetrofit {
    private val cliente = OkHttpClient.Builder()
        .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false).build()

    fun basePermitida(valor: String, servicio: String): HttpUrl? {
        val url = HttpUrl.parse(valor) ?: return null
        val demoLocal = BuildConfig.DEMO_HTTP_LOCAL && url.scheme() == "http" &&
            url.host() == "127.0.0.1" && url.port() == 8080
        return url.takeIf {
            (it.isHttps || demoLocal) && it.encodedPath() == "/$servicio/" &&
                it.username().isEmpty() && it.password().isEmpty() &&
                it.query() == null && it.fragment() == null
        }
    }

    fun crear(valor: String, servicio: String): Retrofit {
        val base = requireNotNull(basePermitida(valor, servicio)) {
            "Revisa la URL y el transporte del Gateway para $servicio."
        }
        return Retrofit.Builder().baseUrl(base).client(cliente)
            .addConverterFactory(GsonConverterFactory.create()).build()
    }
}
