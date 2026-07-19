package com.kiment.nightrecorder.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupFormatTest {

    private val manifest = BackupManifest(
        formatVersion = BackupFormat.FORMAT_VERSION,
        dbSchemaVersion = BackupFormat.DB_SCHEMA_VERSION,
        appVersionCode = 4,
        createdEpochMs = 1_752_600_000_000,
    )

    private val data = BackupData(
        sessions = listOf(BackupSession(1, 100, 200), BackupSession(2, 300, null)),
        clips = listOf(
            BackupClip(
                id = 10, sessionId = 1, startEpochMs = 110, durationMs = 12_000,
                peakDb = -18.0, favorite = true, incident = false,
                incidentMessage = null, category = "snoring", hasAudio = true,
            ),
            BackupClip(
                id = 11, sessionId = 1, startEpochMs = 150, durationMs = 0,
                peakDb = -96.0, favorite = false, incident = true,
                incidentMessage = "stockage plein", category = null, hasAudio = false,
            ),
        ),
        noiseSamples = listOf(BackupNoiseSample(1, 120, -60.5, -40.2)),
        settings = BackupSettings(9, 0, 7, 12.0),
    )

    @Test
    fun `round-trip json data complet`() {
        val encoded = BackupFormat.json.encodeToString(BackupData.serializer(), data)
        val decoded = BackupFormat.json.decodeFromString(BackupData.serializer(), encoded)
        assertEquals(data, decoded)
    }

    @Test
    fun `round-trip json manifest`() {
        val encoded = BackupFormat.json.encodeToString(BackupManifest.serializer(), manifest)
        val decoded = BackupFormat.json.decodeFromString(BackupManifest.serializer(), encoded)
        assertEquals(manifest, decoded)
    }

    @Test
    fun `manifest actuel restaurable`() {
        assertTrue(BackupFormat.isRestorable(manifest))
    }

    @Test
    fun `manifest d'un format futur refuse`() {
        assertFalse(
            BackupFormat.isRestorable(
                manifest.copy(formatVersion = BackupFormat.FORMAT_VERSION + 1),
            ),
        )
    }

    @Test
    fun `manifest d'un schema Room futur refuse`() {
        assertFalse(
            BackupFormat.isRestorable(
                manifest.copy(dbSchemaVersion = BackupFormat.DB_SCHEMA_VERSION + 1),
            ),
        )
    }

    @Test
    fun `champ json inconnu tolere pour compat ascendante`() {
        val decoded = BackupFormat.json.decodeFromString(
            BackupManifest.serializer(),
            """{"formatVersion":1,"dbSchemaVersion":2,"appVersionCode":4,
               "createdEpochMs":1,"futureField":"x"}""",
        )
        assertEquals(1, decoded.formatVersion)
    }

    @Test
    fun `noms d'entrees audio symetriques`() {
        assertEquals("clips/42.m4a", BackupFormat.audioEntryName(42))
        assertEquals(42L, BackupFormat.clipIdOfAudioEntry("clips/42.m4a"))
        assertEquals(null, BackupFormat.clipIdOfAudioEntry("clips/évil.m4a"))
        assertEquals(null, BackupFormat.clipIdOfAudioEntry("manifest.json"))
        assertEquals(null, BackupFormat.clipIdOfAudioEntry("clips/1.mp3"))
    }
}
