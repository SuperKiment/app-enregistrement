package com.kiment.nightrecorder.export

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipExporterNameTest {

    @Test
    fun `nom de fichier horodate et triable`() {
        val name = ClipExporter.exportFileName(1_768_600_000_000L)
        assertTrue(
            "nom inattendu : $name",
            Regex("""night-clip_\d{4}-\d{2}-\d{2}_\d{2}-\d{2}-\d{2}\.m4a""").matches(name),
        )
    }

    @Test
    fun `sans collision le nom de base est garde`() {
        assertEquals("a.m4a", ClipExporter.uniqueName("a.m4a") { false })
    }

    @Test
    fun `collision ajoute un suffixe avant l'extension`() {
        val taken = setOf("a.m4a", "a (1).m4a")
        assertEquals("a (2).m4a", ClipExporter.uniqueName("a.m4a") { it in taken })
    }

    @Test
    fun `collision sans extension`() {
        assertEquals("a (1)", ClipExporter.uniqueName("a") { it == "a" })
    }
}
