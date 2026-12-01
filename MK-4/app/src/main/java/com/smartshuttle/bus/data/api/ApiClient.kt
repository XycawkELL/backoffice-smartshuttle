package com.smartshuttle.bus.data.api

import android.content.Context
import com.smartshuttle.bus.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {
    @Volatile private var retrofit: Retrofit? = null
    @Volatile private var cookieJar: PersistentCookieJar? = null

    fun cookieJar(context: Context): PersistentCookieJar {
        return cookieJar ?: synchronized(this) {
            cookieJar ?: PersistentCookieJar(context.applicationContext).also { cookieJar = it }
        }
    }

    fun service(context: Context): ApiService {
        val r = retrofit ?: synchronized(this) {
            retrofit ?: buildRetrofit(context.applicationContext).also { retrofit = it }
        }
        return r.create(ApiService::class.java)
    }

    private fun buildRetrofit(context: Context): Retrofit {
        val jar = cookieJar(context)
        val logging = HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC }
        val client = OkHttpClient.Builder()
            .cookieJar(jar)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36 SmartShuttleNative/2.0")
                    .header("Accept", "application/json, text/plain, */*")
                    .build()
                chain.proceed(req)
            }
            .addInterceptor(InfinityFreeBypassInterceptor(jar))
            .addInterceptor(logging)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
        return Retrofit.Builder()
            .baseUrl(BuildConfig.BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }
}