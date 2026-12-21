package com.imsx3d.classy.diagnostics

import org.junit.Assert.*
import org.junit.Test

class DiagnosticPreviewPrivacyTest {
    @Test fun notesMaskCredentialsWithSpacesAccountsAndLocalPaths() {
        val inputs = listOf(
            "Authorization: Bearer SYNTHETIC_CREDENTIAL",
            "Bearer SYNTHETIC_CREDENTIAL",
            "password='SYNTHETIC SECRET'",
            "\"cookie\":\"sid=SYNTHETIC_SESSION; other=SYNTHETIC_OTHER\"",
            "username=synthetic-user",
            "账号：synthetic-user",
            "/Users/synthetic-user/Private Folder/file.txt",
            "/data/user/0/com.example/private.txt",
            "C:\\Users\\synthetic-user\\Private Folder\\file.txt",
            "file:///home/synthetic-user/file.txt",
            "content://example.provider/private-file"
        )
        for (input in inputs) {
            val clean = DiagnosticRedactor().text(input)
            assertTrue(clean, clean.contains(DiagnosticRedactor.MASK))
            for (secret in listOf("SYNTHETIC", "synthetic-user", "private-file", "private.txt")) {
                assertFalse(clean, clean.contains(secret))
            }
        }
    }

    @Test fun previewUnpacksTheSameNestedBytesAsTheExportAndNoteEditsLeaveSnapshotStable() {
        val nested = mapOf("frame.html" to "<p>Synthetic Course</p>".toByteArray())
        val entries = DiagnosticPackage.entries(emptyMap(), "{}", "Original note",
            DiagnosticPackage.zip(nested), emptyList(), "Sharing instructions")
        val reviewed = DiagnosticPackage.withNote(entries, "Updated note")
        val shared = DiagnosticPackage.previewArchive(DiagnosticPackage.zip(reviewed))
        assertEquals(reviewed.keys, shared.keys)
        reviewed.forEach { (path, bytes) -> assertArrayEquals(bytes, shared.getValue(path)) }
        assertArrayEquals(nested.getValue("frame.html"),
            DiagnosticPackage.previewArchive(shared.getValue("teaching-system.zip")).getValue("frame.html"))
        assertEquals("Original note", entries.getValue("note.txt").toString(Charsets.UTF_8))
        assertEquals("Updated note", shared.getValue("note.txt").toString(Charsets.UTF_8))
    }

    @Test fun olderOrInjectedLogFieldsCannotBypassTheExportRegistry() {
        val directory = java.nio.file.Files.createTempDirectory("diagnostic-legacy-privacy").toFile()
        try {
            DiagnosticLogStore(directory, startWorker = false).use { store ->
                store.record(DiagnosticEvent.START)
                val (name, valid) = store.snapshot().entries.single()
                val line = valid.toString(Charsets.UTF_8).trim()
                val unknownField = line.replace("\"fields\":{}", "\"fields\":{\"account\":\"SYNTHETIC_ACCOUNT\"}")
                val unknownRoot = line.dropLast(1) + ",\"privateNote\":\"SYNTHETIC_NOTE\"}"
                val input = valid + (unknownField + "\n" + unknownRoot + "\n").toByteArray()
                val snapshot = DiagnosticLogSnapshot.read(mapOf(name to input))
                assertEquals(2, snapshot.skippedLines)
                assertArrayEquals(valid, snapshot.files.getValue(name))
            }
        } finally { directory.deleteRecursively() }
    }

    @Test fun duplicateKeysAreReencodedAndCaseVariantsAreRejected() {
        val row = """{"time":"2026-12-19T00:00:00Z","level":"info","module":"app","event":"SYNTHETIC_PRIVATE","event":"start","fields":{}}"""
        val caseVariant = row.replace("\"fields\":{}", "\"fields\":{\"version\":1,\"VERSION\":\"SYNTHETIC_PRIVATE\"}")
        val fieldDuplicate = row.replace("\"fields\":{}", "\"fields\":{\"version\":\"SYNTHETIC_PRIVATE\",\"version\":1}")
        val snapshot = DiagnosticLogSnapshot.read(mapOf("2026-12-19.jsonl" to
            "$row\n$caseVariant\n$fieldDuplicate\n".toByteArray()))
        assertEquals(1, snapshot.skippedLines)
        val clean = snapshot.files.values.single().toString(Charsets.UTF_8)
        assertFalse(clean, clean.contains("SYNTHETIC_PRIVATE"))
        assertEquals(2, clean.lines().count(String::isNotBlank))
        assertTrue(clean.contains("\"version\":1"))
    }

    @Test fun oversizedArchiveIsRejectedForPreview() {
        val archive = DiagnosticPackage.zip(mapOf("too-large.txt" to ByteArray(8 * 1024 * 1024 + 1)))
        assertThrows(IllegalArgumentException::class.java) { DiagnosticPackage.previewArchive(archive) }
    }
}
