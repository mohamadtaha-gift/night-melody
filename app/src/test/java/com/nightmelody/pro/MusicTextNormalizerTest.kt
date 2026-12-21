package com.nightmelody.pro

import org.junit.Assert.assertEquals
import org.junit.Test

class MusicTextNormalizerTest {
    @Test
    fun normalizesArabicAndPersianCharacterVariants() {
        assertEquals(
            MusicTextNormalizer.normalize("كيان"),
            MusicTextNormalizer.normalize("کیان")
        )
        assertEquals(
            MusicTextNormalizer.normalize("يحيى"),
            MusicTextNormalizer.normalize("یحیی")
        )
    }

    @Test
    fun removesArabicDiacriticsAndCollapsesWhitespace() {
        assertEquals(
            "نور الليل",
            MusicTextNormalizer.normalize("  نُور   اللَّيْل  ")
        )
    }

    @Test
    fun normalizesCompatibilityFormsAndCase() {
        assertEquals("night melody", MusicTextNormalizer.normalize("ＮＩＧＨＴ   MELODY"))
    }
}
