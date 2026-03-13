package com.example.robotarm.data

import android.content.Context
import retrofit2.Call
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

// --- 1. DTO (Data Transfer Objects) ---

data class StatusResponse(
    val status: String,
    val ip: String,
    val uptime: Long
)

// НОВАЯ СТРУКТУРА: Описываем один сервопривод
data class ServoPosition(
    val servo: Int,      // Номер канала (1-21)
    val position: Int    // Угол (500-2500)
)

// НОВАЯ СТРУКТУРА: Пакетный запрос (сразу список всех изменений)
data class BatchServoRequest(
    val servos: List<ServoPosition>,
    val time: Int = 1000  // Время выполнения для всех сервоприводов
)

data class BaseResponse(
    val result: String,
    val error: String? = null
)

// --- 2. Интерфейс API ---
interface RobotApi {
    @GET("/status")
    fun checkStatus(): Call<StatusResponse>

    // ИЗМЕНЕНИЕ: Теперь принимаем BatchServoRequest
    @POST("/servo")
    fun moveServos(@Body request: BatchServoRequest): Call<BaseResponse>
}

// --- 3. Singleton Клиент (Управляет подключением) ---
object NetworkClient {
    private var retrofit: Retrofit? = null
    private var currentBaseUrl: String? = null

    fun getApi(context: Context): RobotApi {
        val appContext = context.applicationContext
        val baseUrl = EndpointConfig.getControllerBaseUrl(appContext)
        if (retrofit == null || currentBaseUrl != baseUrl) {
            retrofit = Retrofit.Builder()
                .baseUrl(baseUrl)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
            currentBaseUrl = baseUrl
        }
        return retrofit!!.create(RobotApi::class.java)
    }

    fun setHost(context: Context, newHost: String): String {
        val normalized = EndpointConfig.saveHost(context, newHost)
        invalidate()
        return normalized
    }

    fun invalidate() {
        retrofit = null
        currentBaseUrl = null
    }

    fun getCurrentEndpoint(context: Context): String = EndpointConfig.getControllerEndpoint(context)

    fun getCurrentHost(context: Context): String = EndpointConfig.getHost(context)
}
