package com.nightmelody.pro

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioTagEditorTest {
    @Test
    fun supportsCommonAndroidAudioExtensionsCaseInsensitively() {
        listOf("track.mp3", "cover.FLAC", "voice.ogg", "album.m4a", "song.wav").forEach {
            assertTrue("$it should be supported", AudioTagEditor.isSupportedName(it))
        }
    }

    @Test
    fun rejectsUnknownOrMissingExtensions() {
        listOf("track.txt", "track", "image.jpg", "track.mp3.exe").forEach {
            assertFalse("$it should not be supported", AudioTagEditor.isSupportedName(it))
        }
    }

    @Test
    fun doesNotTreatDotsInParentFoldersAsFileExtensions() {
        assertFalse(AudioTagEditor.isSupportedName("folder.mp3/track"))
    }
}
