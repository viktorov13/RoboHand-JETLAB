package com.example.robotarm.data

import android.content.Context
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response as RetrofitResponse
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

// --- ПЕРЕХВАТЧИК ТОКЕНА ---
class AuthInterceptor(private val context: Context) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val token = SessionManager.getToken(context)

        // Создаем копию запроса. Если токен есть в памяти - добавляем заголовок
        val requestBuilder = originalRequest.newBuilder()
        if (!token.isNullOrEmpty()) {
            requestBuilder.addHeader("Authorization", "Bearer $token")
        }

        return chain.proceed(requestBuilder.build())
    }
}

// --- КЛИЕНТ СЕТИ ---
object MainNetworkClient {
    @Volatile
    private var instance: MainApi? = null
    @Volatile
    private var currentBaseUrl: String? = null

    fun getApi(context: Context): MainApi {
        val appContext = context.applicationContext
        val targetBaseUrl = EndpointConfig.getServerBaseUrl(appContext)

        return instance?.takeIf { currentBaseUrl == targetBaseUrl } ?: synchronized(this) {
            instance?.takeIf { currentBaseUrl == targetBaseUrl }
                ?: buildApi(appContext, targetBaseUrl).also {
                    instance = it
                    currentBaseUrl = targetBaseUrl
                }
        }
    }

    fun invalidate() {
        instance = null
        currentBaseUrl = null
    }

    fun <T> enqueueWithHostRecovery(
        context: Context,
        callFactory: () -> Call<T>,
        onResponse: (Call<T>, RetrofitResponse<T>) -> Unit,
        onFailure: (Throwable) -> Unit
    ) {
        enqueueWithHostRecovery(
            context = context.applicationContext,
            hasRetriedAfterRepair = false,
            callFactory = callFactory,
            onResponse = onResponse,
            onFailure = onFailure
        )
    }

    private fun buildApi(context: Context, baseUrl: String): MainApi {
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }

        val okHttpClient = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(context.applicationContext))
            .addInterceptor(loggingInterceptor)
            .build()

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(MainApi::class.java)
    }

    private fun <T> enqueueWithHostRecovery(
        context: Context,
        hasRetriedAfterRepair: Boolean,
        callFactory: () -> Call<T>,
        onResponse: (Call<T>, RetrofitResponse<T>) -> Unit,
        onFailure: (Throwable) -> Unit
    ) {
        callFactory().enqueue(object : Callback<T> {
            override fun onResponse(call: Call<T>, response: RetrofitResponse<T>) {
                onResponse(call, response)
            }

            override fun onFailure(call: Call<T>, t: Throwable) {
                val repairedHost = if (hasRetriedAfterRepair) {
                    null
                } else {
                    EndpointConfig.repairLegacyLocalHost(context, t.localizedMessage)
                }

                if (repairedHost != null) {
                    enqueueWithHostRecovery(
                        context = context,
                        hasRetriedAfterRepair = true,
                        callFactory = callFactory,
                        onResponse = onResponse,
                        onFailure = onFailure
                    )
                    return
                }

                onFailure(t)
            }
        })
    }
}
