package com.example.robotarm.data

import com.google.gson.Gson
import retrofit2.Response

private data class ApiErrorEnvelope(
    val error: String? = null,
    val message: String? = null
)

private val gson = Gson()

fun Response<*>.extractApiMessage(fallback: String): String {
    val parsed = runCatching {
        errorBody()?.charStream()?.use { reader ->
            gson.fromJson(reader, ApiErrorEnvelope::class.java)
        }
    }.getOrNull()

    return parsed?.error?.takeIf { it.isNotBlank() }
        ?: parsed?.message?.takeIf { it.isNotBlank() }
        ?: fallback
}

fun Throwable.extractNetworkMessage(fallback: String): String {
    return localizedMessage?.takeIf { it.isNotBlank() } ?: fallback
}
