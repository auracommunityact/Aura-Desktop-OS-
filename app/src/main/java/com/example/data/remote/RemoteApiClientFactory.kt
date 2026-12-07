package com.example.data.remote

import com.example.BuildConfig
import com.example.security.SecurityValidators
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class FirebaseTokenInterceptor(
    private val auth: FirebaseAuth
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val user = auth.currentUser
        val token = if (user != null) {
            try {
                Tasks.await(user.getIdToken(false), 10, TimeUnit.SECONDS).token
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }

        val requestBuilder = original.newBuilder()
            .header("Accept", "application/json")
            .header("X-Client-App", "AuraDesktopOS/${BuildConfig.VERSION_NAME}")
        if (!token.isNullOrBlank()) {
            requestBuilder.header("Authorization", "Bearer $token")
        }
        return chain.proceed(requestBuilder.build())
    }
}

class RemoteApiClientFactory(
    private val auth: FirebaseAuth
) {
    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    val okHttpClient: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
            redactHeader("Authorization")
            redactHeader("Cookie")
            redactHeader("X-Connection-Ticket")
        }

        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(FirebaseTokenInterceptor(auth))
            .addInterceptor(logging)
            .build()
    }

    fun createApi(serverUrl: String): Result<RemoteControlApi> {
        val validated = SecurityValidators.validateHttpsApiUrl(serverUrl)
        return validated.map { baseUrl ->
            Retrofit.Builder()
                .baseUrl("$baseUrl/")
                .client(okHttpClient)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(RemoteControlApi::class.java)
        }
    }
}
