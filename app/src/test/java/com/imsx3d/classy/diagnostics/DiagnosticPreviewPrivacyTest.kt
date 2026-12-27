package com.imsx3d.classy.diagnostics

import org.junit.Assert.*
import org.junit.Test

class DiagnosticPreviewPrivacyTest {
    @Test fun nestedOrTruncatedNotesAreSafeInPreviewAndSharedBytes() {
        val valid = """{"time":"2026-12-19T00:00:00Z","level":"info","module":"app","event":"start","fields":{}}"""
        val logs = mapOf("2026-12-19.jsonl" to
            (valid.toByteArray() + byteArrayOf(10, -1, 10) + """{"account":"SYNTHETIC_BAD"}""".toByteArray()))
        val structured = """{"step":"parse","account":["SYNTHETIC_A","SYNTHETIC_B"],"api_key":{"data": "SYNTHETIC_C"},"cookie":"sid=\" SYNTHETIC_D"}"""
        val initial = DiagnosticPackage.entries(logs, "{}", structured, null, emptyList(), "environment.json")
        assertTrue(initial.getValue("note.txt").decodeToString().contains("parse"))
        assertEquals(valid, initial.getValue("events/2026-12-19.jsonl").decodeToString().trim())
        for (note in listOf(structured, """{"account": "unfinished SYNTHETIC_E""",
            "Retry: api_key = [first,\n SYNTHETIC_F]", "Cookie: sid=first; next=SYNTHETIC_G")) {
            val preview = DiagnosticPackage.withNote(initial, note)
            if (note == structured) assertArrayEquals(initial.getValue("note.txt"), preview.getValue("note.txt"))
            val shared = DiagnosticPackage.previewArchive(DiagnosticPackage.zip(preview))
            assertEquals(preview.keys, shared.keys)
            preview.forEach { (name, bytes) ->
                assertFalse(bytes.decodeToString().contains("SYNTHETIC"))
                assertArrayEquals(bytes, shared.getValue(name))
            }
        }
    }

    @Test fun notesMaskCredentialsWithSpacesAccountsAndLocalPaths() {
        val inputs = listOf(
            "Authorization: Bearer SYNTHETIC_CREDENTIAL",
            "Bearer SYNTHETIC_CREDENTIAL",
            "password='SYNTHETIC SECRET'",
            "\"cookie\":\"sid=SYNTHETIC_SESSION; other=SYNTHETIC_OTHER\"",
            "Cookie: sid=SYNTHETIC_SESSION; other=SYNTHETIC_OTHER",
            "X-Api-Key: SYNTHETIC_KEY",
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
