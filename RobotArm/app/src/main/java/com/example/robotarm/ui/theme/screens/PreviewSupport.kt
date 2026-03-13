package com.example.robotarm.ui.theme.screens

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

internal data class PreviewSupportState(
    val isAvailable: Boolean,
    val unavailableMessage: String? = null
)

@Composable
internal fun rememberPreviewSupportState(): PreviewSupportState {
    val context = LocalContext.current
    return remember(context) {
        val isEmulator = isProbablyEmulatorDevice()
        val supportsOpenGlEs3 = supportsPreviewGraphics(context)

        when {
            !supportsOpenGlEs3 -> PreviewSupportState(
                isAvailable = false,
                unavailableMessage = "3D-предпросмотр недоступен на этом устройстве.\nНужна поддержка OpenGL ES 3.0 или выше."
            )

            isEmulator -> PreviewSupportState(
                isAvailable = false,
                unavailableMessage = "3D-предпросмотр отключен на эмуляторе.\nДля полного рендера используйте физическое устройство."
            )

            else -> PreviewSupportState(isAvailable = true)
        }
    }
}

private fun supportsPreviewGraphics(context: Context): Boolean {
    val activityManager = context.getSystemService(ActivityManager::class.java)
    val glEsVersion = activityManager?.deviceConfigurationInfo?.reqGlEsVersion ?: 0
    return glEsVersion >= 0x30000 ||
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_OPENGLES_EXTENSION_PACK)
}

private fun isProbablyEmulatorDevice(): Boolean {
    val fingerprint = Build.FINGERPRINT.lowercase(Locale.US)
    val model = Build.MODEL.lowercase(Locale.US)
    val manufacturer = Build.MANUFACTURER.lowercase(Locale.US)
    val brand = Build.BRAND.lowercase(Locale.US)
    val device = Build.DEVICE.lowercase(Locale.US)
    val product = Build.PRODUCT.lowercase(Locale.US)

    return fingerprint.startsWith("generic") ||
        fingerprint.startsWith("unknown") ||
        model.contains("google_sdk") ||
        model.contains("emulator") ||
        model.contains("android sdk built for") ||
        manufacturer.contains("genymotion") ||
        (brand.startsWith("generic") && device.startsWith("generic")) ||
        product == "google_sdk"
}
