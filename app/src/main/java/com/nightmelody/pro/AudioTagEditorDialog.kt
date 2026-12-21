package com.nightmelody.pro

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@Composable
internal fun AudioTagEditorDialog(
    initial: AudioTagEditor.Edit,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: (AudioTagEditor.Edit) -> Unit
) {
    var title by remember(initial) { mutableStateOf(initial.title) }
    var artist by remember(initial) { mutableStateOf(initial.artist) }
    var album by remember(initial) { mutableStateOf(initial.album) }
    var albumArtist by remember(initial) { mutableStateOf(initial.albumArtist) }
    var genre by remember(initial) { mutableStateOf(initial.genre) }
    var year by remember(initial) { mutableStateOf(initial.year) }
    var track by remember(initial) { mutableStateOf(initial.track) }
    var disc by remember(initial) { mutableStateOf(initial.disc) }
    var composer by remember(initial) { mutableStateOf(initial.composer) }
    var comment by remember(initial) { mutableStateOf(initial.comment) }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(stringResource(R.string.edit_audio_tags)) },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.tag_title)) }, singleLine = true)
                OutlinedTextField(artist, { artist = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.tag_artist)) }, singleLine = true)
                OutlinedTextField(album, { album = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.tag_album)) }, singleLine = true)
                OutlinedTextField(albumArtist, { albumArtist = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.tag_album_artist)) }, singleLine = true)
                OutlinedTextField(genre, { genre = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.tag_genre)) }, singleLine = true)
                OutlinedTextField(year, { year = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.tag_year)) }, singleLine = true)
                OutlinedTextField(track, { track = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.tag_track_number)) }, singleLine = true)
                OutlinedTextField(disc, { disc = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.tag_disc_number)) }, singleLine = true)
                OutlinedTextField(composer, { composer = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.tag_composer)) }, singleLine = true)
                OutlinedTextField(comment, { comment = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.tag_comment)) }, minLines = 2)
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving && title.isNotBlank(),
                onClick = {
                    onSave(AudioTagEditor.Edit(title, artist, album, albumArtist, genre, year, track, disc, composer, comment))
                }
            ) { Text(if (saving) stringResource(R.string.saving) else stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(enabled = !saving, onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}
