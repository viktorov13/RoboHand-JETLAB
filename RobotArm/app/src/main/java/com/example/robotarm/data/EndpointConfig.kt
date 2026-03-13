package com.example.robotarm.data

import android.content.Context
import android.os.Build
import java.util.Locale

object EndpointConfig {
    const val CONTROLLER_PORT = 8081
    const val SERVER_PORT = 8082

    private const val PREFS_NAME = "robot_network"
    private const val KEY_HOST = "backend_host"
    private const val DEFAULT_PUBLIC_HOST = "89.169.38.41"
    private val emulatorOnlyHosts = setOf("10.0.2.2", "127.0.0.1", "localhost", "::1", "[::1]")

    fun isProbablyEmulator(): Boolean {
        val fingerprint = Build.FINGERPRINT.lowercase(Locale.US)
        val model = Build.MODEL.lowercase(Locale.US)
        val manufacturer = Build.MANUFACTURER.lowercase(Locale.US)
        val device = Build.DEVICE.lowercase(Locale.US)
        val product = Build.PRODUCT.lowercase(Locale.US)

        return fingerprint.contains("generic")
            || fingerprint.contains("emulator")
            || model.contains("emulator")
            || model.contains("sdk_gphone")
            || manufacturer.contains("genymotion")
            || device.contains("emulator")
            || product.contains("sdk")
    }

    fun defaultHost(): String = DEFAULT_PUBLIC_HOST

    fun isEmulatorOnlyHost(rawValue: String): Boolean {
        val normalizedHost = normalizeHost(rawValue)
        return normalizedHost.isNotBlank() && normalizedHost.lowercase(Locale.US) in emulatorOnlyHosts
    }

    fun getHost(context: Context): String {
        val appContext = context.applicationContext
        val savedHost = appContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_HOST, null)
            .orEmpty()

        val normalizedHost = normalizeHost(savedHost)
        val resolvedHost = resolveHostForDevice(appContext, normalizedHost).ifBlank { defaultHost() }

        if (resolvedHost != normalizedHost) {
            appContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_HOST, resolvedHost)
                .apply()
        }

        return resolvedHost
    }

    fun saveHost(context: Context, rawValue: String): String {
        val normalizedHost = normalizeHost(rawValue).ifBlank { defaultHost() }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_HOST, normalizedHost)
            .apply()

        MainNetworkClient.invalidate()
        NetworkClient.invalidate()
        return normalizedHost
    }

    fun resetToDefaultHost(context: Context): String {
        val appContext = context.applicationContext
        val normalizedHost = defaultHost()
        appContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_HOST, normalizedHost)
            .apply()

        MainNetworkClient.invalidate()
        NetworkClient.invalidate()
        return normalizedHost
    }

    fun repairLegacyLocalHost(context: Context, errorDetail: String? = null): String? {
        val appContext = context.applicationContext
        val savedHost = appContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_HOST, null)
            .orEmpty()
        val normalizedHost = normalizeHost(savedHost)
        val normalizedError = errorDetail.orEmpty().lowercase(Locale.US)
        val mentionsLegacyLocalHost = emulatorOnlyHosts.any { legacyHost ->
            normalizedError.contains(legacyHost.lowercase(Locale.US))
        }

        if (!isEmulatorOnlyHost(normalizedHost) && !mentionsLegacyLocalHost) {
            return null
        }

        return resetToDefaultHost(appContext)
    }

    fun getControllerEndpoint(context: Context): String = "${getHost(context)}:$CONTROLLER_PORT"

    fun getServerEndpoint(context: Context): String = "${getHost(context)}:$SERVER_PORT"

    fun getControllerBaseUrl(context: Context): String = "http://${getControllerEndpoint(context)}/"

    fun getServerBaseUrl(context: Context): String = "http://${getServerEndpoint(context)}/"

    private fun resolveHostForDevice(context: Context, host: String): String {
        if (host.isBlank()) {
            return defaultHost()
        }

        if (!isProbablyEmulator() && isEmulatorOnlyHost(host)) {
            return defaultHost()
        }

        return host
    }

    fun normalizeHost(rawValue: String): String {
        var value = rawValue.trim()
            .removePrefix("http://")
            .removePrefix("https://")
            .trim()
            .trimEnd('/')

        if (value.isEmpty()) {
            return ""
        }

        if (value.contains("/")) {
            value = value.substringBefore("/")
        }

        if (value.startsWith("[") && value.contains("]")) {
            return value.substringBefore("]") + "]"
        }

        val hasSinglePortSuffix = value.count { it == ':' } == 1 &&
            value.substringAfterLast(':').all(Char::isDigit)
        if (hasSinglePortSuffix) {
            value = value.substringBeforeLast(':')
        }

        return value.trim()
    }
}
