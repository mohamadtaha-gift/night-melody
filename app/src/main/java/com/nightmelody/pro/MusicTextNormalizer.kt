package com.nightmelody.pro

import java.text.Normalizer
import java.util.Locale

/**
 * Canonicalizes metadata and user queries for consistent EN/FA/AR matching.
 * It deliberately changes search text only; displayed track metadata is untouched.
 */
internal object MusicTextNormalizer {
    private val arabicDiacritics = Regex("[\\u064B-\\u065F\\u0670]")
    private val whitespace = Regex("\\s+")

    fun normalize(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFKC)
        .replace('ي', 'ی')
        .replace('ى', 'ی')
        .replace('ك', 'ک')
        .replace("\u0640", "")
        .replace(arabicDiacritics, "")
        .replace(whitespace, " ")
        .trim()
        .lowercase(Locale.ROOT)
}
