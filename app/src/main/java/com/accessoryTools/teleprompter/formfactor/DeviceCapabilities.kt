package com.accessoryTools.teleprompter.formfactor

import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Runtime form-factor capabilities, detected once with [PackageManager.hasSystemFeature].
 *
 * This deliberately uses **runtime** feature checks instead of required manifest
 * `<uses-feature>` declarations: an ordinary 2D APK must stay installable on XR,
 * desktop and handheld devices alike. XR feature strings are checked defensively
 * because they are not present on older platforms.
 */
data class DeviceCapabilities(
    val isDesktop: Boolean,
    val isXr: Boolean,
    val isLargeScreen: Boolean,
    val pictureInPictureSupported: Boolean,
    val crossAppOverlaySupported: Boolean,
) {
    /** Full-screen interstitials have no reliable input/consent surface on XR/desktop. */
    val allowInterstitialAds: Boolean
        get() = !isXr && !isDesktop

    /** PiP is neither available on XR nor a meaningful desktop presentation mode. */
    val showPictureInPictureEntry: Boolean
        get() = !isXr && pictureInPictureSupported

    /** Cross-app overlay is a phone/tablet 2D-stack feature; XR uses the in-app stage. */
    val showOverlayEntry: Boolean
        get() = crossAppOverlaySupported

    /** XR panels are viewed from a distance, so stage text gets a larger legible cap. */
    val readableStageText: Boolean
        get() = isXr

    /** Stage text cap in dp; handheld devices keep the original 1000dp cap. */
    val maxStageTextWidthDp: Int
        get() = if (isXr || isLargeScreen) 2_400 else 1_000

    companion object {
        private const val FEATURE_PC = "android.hardware.type.pc"
        private const val FEATURE_XR_SPATIAL = "android.software.xr.api.spatial"
        private const val FEATURE_XR_OPENXR = "android.software.xr.api.openxr"

        @Volatile
        private var cached: DeviceCapabilities? = null

        /** Snapshot for the process; feature sets do not change at runtime. */
        fun from(context: Context): DeviceCapabilities =
            cached ?: synchronized(this) {
                cached ?: detect(context.applicationContext).also { cached = it }
            }

        private fun detect(context: Context): DeviceCapabilities {
            val pm = context.packageManager
            fun has(feature: String): Boolean = runCatching { pm.hasSystemFeature(feature) }.getOrDefault(false)

            val isDesktop = has(FEATURE_PC)
            val isXr = has(FEATURE_XR_SPATIAL) || has(FEATURE_XR_OPENXR)
            val sizeMask = context.resources.configuration.screenLayout and Configuration.SCREENLAYOUT_SIZE_MASK
            val isLargeScreen = sizeMask >= Configuration.SCREENLAYOUT_SIZE_LARGE
            // PiP is explicitly unsupported on XR even if a system image reports the flag.
            val pipSupported = !isXr && has(PackageManager.FEATURE_PICTURE_IN_PICTURE)
            return DeviceCapabilities(
                isDesktop = isDesktop,
                isXr = isXr,
                isLargeScreen = isLargeScreen,
                pictureInPictureSupported = pipSupported,
                crossAppOverlaySupported = !isXr,
            )
        }
    }
}

/** Provided by the activity so every screen can read the same snapshot. */
val LocalDeviceCapabilities = staticCompositionLocalOf<DeviceCapabilities> {
    error("DeviceCapabilities not provided")
}
