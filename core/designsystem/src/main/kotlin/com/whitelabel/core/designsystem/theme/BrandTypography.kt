package com.whitelabel.core.designsystem.theme

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle

/**
 * Material 3 [Typography] using the optional `font/brand_display` and `font/brand_body` fonts, with
 * the style pack's [tweaks] (heading and button-label weights, titles in the body font). A client that ships neither
 * font gets the system font. The lookup is by name, once per context.
 *
 * Each font may also come as static weights, `font/brand_<font>_100` to `_900`. Each file is
 * registered at the weight in its name, and Compose picks the nearest face for a requested weight
 * (CSS rules), faking bold only when no face of 600 or more exists. The base file counts as the
 * 400 face unless a `_400` file exists. With only the base file, the family is the single face it
 * always was.
 */
@Composable
fun brandTypography(tweaks: TypeTweaks = StylePack.Material.type): Typography {
    val context = LocalContext.current
    return remember(context, tweaks) {
        typographyOf(context.brandFontFamily(BrandFont.Display), context.brandFontFamily(BrandFont.Body), tweaks)
    }
}

/**
 * Material's type scale in the [display] and [body] fonts with [tweaks] applied. `labelLarge` is the
 * role Material's own buttons use (dialog, picker and snackbar actions), so [TypeTweaks.labelWeight]
 * reaches every one of them.
 */
internal fun typographyOf(display: FontFamily, body: FontFamily, tweaks: TypeTweaks): Typography {
    val title = if (tweaks.titlesUseBodyFont) body else display
    val base = Typography()
    fun TextStyle.withFont(family: FontFamily, weight: FontWeight?) = copy(fontFamily = family, fontWeight = weight ?: fontWeight)
    return Typography(
        displayLarge = base.displayLarge.withFont(display, tweaks.displayWeight),
        displayMedium = base.displayMedium.withFont(display, tweaks.displayWeight),
        displaySmall = base.displaySmall.withFont(display, tweaks.displayWeight),
        headlineLarge = base.headlineLarge.withFont(display, tweaks.headlineWeight),
        headlineMedium = base.headlineMedium.withFont(display, tweaks.headlineWeight),
        headlineSmall = base.headlineSmall.withFont(display, tweaks.headlineWeight),
        titleLarge = base.titleLarge.copy(fontFamily = title),
        titleMedium = base.titleMedium.copy(fontFamily = title),
        titleSmall = base.titleSmall.copy(fontFamily = title),
        bodyLarge = base.bodyLarge.copy(fontFamily = body),
        bodyMedium = base.bodyMedium.copy(fontFamily = body),
        bodySmall = base.bodySmall.copy(fontFamily = body),
        labelLarge = base.labelLarge.withFont(body, tweaks.labelWeight),
        labelMedium = base.labelMedium.copy(fontFamily = body),
        labelSmall = base.labelSmall.copy(fontFamily = body),
    )
}

// Fonts are optional and client-provided, so they cannot be referenced as R.font.
@SuppressLint("DiscouragedApi")
private fun Context.brandFontFamily(font: BrandFont): FontFamily =
    brandFontFamilyOf(font) { resources.getIdentifier(it, "font", packageName) }

/**
 * The [font]'s family from the resources [resolve] finds (it returns 0 for an absent name, like
 * `getIdentifier`). See [brandTypography] for the naming rules.
 */
internal fun brandFontFamilyOf(font: BrandFont, resolve: (String) -> Int): FontFamily {
    val names = brandFontResourceNames(font)
    val weighted = names.drop(1).mapIndexedNotNull { index, name ->
        val id = resolve(name)
        if (id != 0) FontWeight((index + 1) * 100) to id else null
    }
    val baseId = resolve(names.first())
    if (weighted.isEmpty()) return if (baseId != 0) FontFamily(Font(baseId)) else FontFamily.Default
    val faces = if (baseId != 0 && weighted.none { it.first == FontWeight.W400 }) {
        weighted + (FontWeight.W400 to baseId)
    } else {
        weighted
    }
    return FontFamily(faces.sortedBy { it.first }.map { (weight, id) -> Font(id, weight) })
}

/**
 * The base resource name, then the nine weighted names in ascending order. They are written out in
 * full on purpose: the resource shrinker keeps a resource found with `getIdentifier` only when its
 * exact name appears as a string constant in the code.
 */
internal fun brandFontResourceNames(font: BrandFont): List<String> = when (font) {
    BrandFont.Display -> listOf(
        "brand_display", "brand_display_100", "brand_display_200", "brand_display_300",
        "brand_display_400", "brand_display_500", "brand_display_600", "brand_display_700",
        "brand_display_800", "brand_display_900",
    )
    BrandFont.Body -> listOf(
        "brand_body", "brand_body_100", "brand_body_200", "brand_body_300",
        "brand_body_400", "brand_body_500", "brand_body_600", "brand_body_700",
        "brand_body_800", "brand_body_900",
    )
}
