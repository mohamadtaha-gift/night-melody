package com.nightmelody.pro

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import java.util.Locale

@Composable
fun LanguageSelector(modifier: Modifier = Modifier) {
    val selectedLanguage = AppCompatDelegate.getApplicationLocales()
        .get(0)?.language ?: Locale.getDefault().language

    Column(modifier = modifier) {
        Text(stringResource(R.string.language_title))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "en" to stringResource(R.string.language_english),
                "fa" to stringResource(R.string.language_persian),
                "ar" to stringResource(R.string.language_arabic)
            ).forEach { (tag, label) ->
                FilterChip(
                    selected = selectedLanguage == tag,
                    onClick = {
                        AppCompatDelegate.setApplicationLocales(
                            LocaleListCompat.forLanguageTags(tag)
                        )
                    },
                    label = { Text(label) }
                )
            }
        }
    }
}
