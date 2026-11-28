package com.whitelabel.core.designsystem.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import assertk.assertThat
import assertk.assertions.isEqualTo
import org.junit.jupiter.api.Test

class BrandFontFamilyTest {

    private fun family(font: BrandFont, files: Map<String, Int>) = brandFontFamilyOf(font) { files[it] ?: 0 }

    @Test fun `no files gives the system font`() {
        assertThat(brandFontFamilyOf(BrandFont.Body) { 0 }).isEqualTo(FontFamily.Default)
    }

    @Test fun `a single base file is today's family`() {
        assertThat(family(BrandFont.Body, mapOf("brand_body" to 7))).isEqualTo(FontFamily(Font(7)))
    }

    @Test fun `weight files register at their weight, ascending`() {
        val files = mapOf("brand_body_700" to 3, "brand_body_400" to 1, "brand_body_600" to 2)
        assertThat(family(BrandFont.Body, files)).isEqualTo(
            FontFamily(Font(1, FontWeight.W400), Font(2, FontWeight.W600), Font(3, FontWeight.W700)),
        )
    }

    @Test fun `the base file is the 400 face next to other weights`() {
        val files = mapOf("brand_body" to 7, "brand_body_600" to 2)
        assertThat(family(BrandFont.Body, files)).isEqualTo(
            FontFamily(Font(7, FontWeight.W400), Font(2, FontWeight.W600)),
        )
    }

    @Test fun `an explicit 400 file wins over the base file`() {
        val files = mapOf("brand_body" to 7, "brand_body_400" to 1, "brand_body_700" to 3)
        assertThat(family(BrandFont.Body, files)).isEqualTo(
            FontFamily(Font(1, FontWeight.W400), Font(3, FontWeight.W700)),
        )
    }

    @Test fun `weight files with no base file`() {
        assertThat(family(BrandFont.Display, mapOf("brand_display_700" to 5)))
            .isEqualTo(FontFamily(Font(5, FontWeight.W700)))
    }

    @Test fun `display and body never mix`() {
        assertThat(family(BrandFont.Body, mapOf("brand_display_700" to 5))).isEqualTo(FontFamily.Default)
    }

    @Test fun `other suffixes are ignored`() {
        val files = mapOf("brand_display" to 4, "brand_display_italic" to 9)
        assertThat(family(BrandFont.Display, files)).isEqualTo(FontFamily(Font(4)))
    }

    @Test fun `resource names are the literal base plus 100 to 900`() {
        assertThat(brandFontResourceNames(BrandFont.Body)).isEqualTo(
            listOf("brand_body") + (100..900 step 100).map { "brand_body_$it" },
        )
        assertThat(brandFontResourceNames(BrandFont.Display)).isEqualTo(
            listOf("brand_display") + (100..900 step 100).map { "brand_display_$it" },
        )
    }
}
