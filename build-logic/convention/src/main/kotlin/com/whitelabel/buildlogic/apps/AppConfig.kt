package com.whitelabel.buildlogic.apps

import java.io.File

/** Build-time identity and API settings of one app, from `apps/<name>/app.properties`. */
data class AppConfig(
    /** Sent as `X-Client-Id` when the app's backend runs in shared mode; `null` for a dedicated backend. */
    val tenant: String?,
    val applicationId: String,
    val appName: String,
    val versionCode: Int,
    val versionName: String,
    val deepLinkScheme: String,
    /** "debug" and "release" to a URL ending in "/"; `null` for an app without a backend. */
    val apiBaseUrls: Map<String, String>?,
    val supportEmail: String?,
    val privacyPolicyUrl: String,
    val termsUrl: String,
    val defaultFeatures: List<String>,
    val firebase: ServiceMode = ServiceMode.OFF,
    /** The app's AdMob app ID per platform (`ads.android.appId`, `ads.ios.appId`); Google's consent SDK needs it. */
    val adsAndroidAppId: String? = null,
    val adsIosAppId: String? = null,
    /** `ads.enabled`: off, on (every build type) or debug (debug builds only). */
    val ads: ServiceMode = ServiceMode.OFF,
    /** Banner unit IDs per placement, from `ads.android.banner.<placement>` and `ads.ios.banner.<placement>`. */
    val adsAndroidUnits: Map<String, String> = emptyMap(),
    val adsIosUnits: Map<String, String> = emptyMap(),
    /** Native advanced unit IDs per placement, from `ads.android.native.<placement>` and `ads.ios.native.<placement>`. */
    val adsAndroidNativeUnits: Map<String, String> = emptyMap(),
    val adsIosNativeUnits: Map<String, String> = emptyMap(),
    /**
     * Whether every ad request on the platform asks for a non-personalized ad (AdMob's `npa=1`):
     * `ads.android.nonPersonalized` / `ads.ios.nonPersonalized` if set, else `ads.nonPersonalized`, else false.
     */
    val adsAndroidNonPersonalized: Boolean = false,
    val adsIosNonPersonalized: Boolean = false,
    /** `ads.ios.requestTracking`: whether iOS asks for App Tracking Transparency; needs [iosTrackingMessage]. */
    val iosRequestTracking: Boolean = false,
    val iosTrackingMessage: String? = null,
    val signing: AppSigning?,
    val appDir: File,
) {
    val resDir: File get() = appDir.resolve("src/main/res")
}

fun environmentFor(buildType: String): String = when (buildType) {
    "debug" -> "DEVELOPMENT"
    "release" -> "PRODUCTION"
    else -> throw IllegalArgumentException("Unknown build type '$buildType'; expected debug or release")
}
