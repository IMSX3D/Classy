package com.imsx3d.classy.diagnostics

import org.junit.Assert.*
import org.junit.Test
import java.nio.file.Files
import java.time.Instant
import kotlinx.serialization.json.*

class DiagnosticsTest {
    @Test fun rejectsUnregisteredFieldsAndFreeText() {
        assertThrows(IllegalArgumentException::class.java) { DiagnosticRegistry.accept(DiagnosticEvent.START,mapOf(DiagnosticField.COUNT to 1)) }
        for(secret in listOf("FAKE_COURSE_NAME","FAKE_PASSWORD","FAKE_TOKEN","202611110123")) {
            assertThrows(IllegalArgumentException::class.java) { DiagnosticRegistry.accept(DiagnosticEvent.IMPORT,mapOf(DiagnosticField.RESULT to secret)) }
            assertThrows(IllegalArgumentException::class.java) { DiagnosticRegistry.accept(DiagnosticEvent.SETTING,mapOf(DiagnosticField.VALUE to secret)) }
        }
    }

    @Test fun batchesPersistsAcrossReopenAndSyncCrashDrainsQueue() {
        val dir=Files.createTempDirectory("diagnostics-test").toFile()
        try {
            DiagnosticLogStore(dir,startWorker=false).use { store ->
                store.record(DiagnosticEvent.START,mapOf(DiagnosticField.VERSION to 20))
                assertTrue(dir.listFiles().orEmpty().isEmpty())
                store.record(DiagnosticEvent.CRASH,mapOf(DiagnosticField.EXCEPTION to "java.lang.IllegalStateException",DiagnosticField.STACK to "com.imsx3d.classy.MainActivity#onCreate:41",DiagnosticField.PAGE to "main"),synchronous=true)
            }
            DiagnosticLogStore(dir,startWorker=false).use { store ->
                val lines=store.snapshot().values.single().toString(Charsets.UTF_8).lines().filter(String::isNotBlank)
                assertEquals(listOf("start","crash"),lines.map { Json.parseToJsonElement(it).jsonObject["event"]!!.jsonPrimitive.content })
            }
        } finally { dir.deleteRecursively() }
    }

    @Test fun keepsOnlySevenCalendarDaysAndStaysWithinSizeBudget() {
        val dir=Files.createTempDirectory("diagnostics-roll").toFile()
        try {
            var time=Instant.parse("2026-11-01T12:00:00Z").toEpochMilli()
            DiagnosticLogStore(dir,now={time},maxBytes=1500,startWorker=false).use { store ->
                repeat(10) { store.record(DiagnosticEvent.START);store.flush();time+=86400000 }
                time-=86400000
                val days=store.snapshot().keys
                assertEquals(7,days.size)
                assertFalse(days.any { it < "2026-11-04" })
                repeat(100) { store.record(DiagnosticEvent.START) };store.flush()
                assertTrue(store.snapshot().values.sumOf { it.size }<=1500)
            }
        } finally { dir.deleteRecursively() }
    }

    @Test fun synchronousCrashSurvivesPruningAnOversizedDayAndReopening() {
        val dir=Files.createTempDirectory("diagnostics-crash-roll").toFile()
        try {
            DiagnosticLogStore(dir,maxBytes=1500,startWorker=false).use { store ->
                repeat(100) { store.record(DiagnosticEvent.START) }
                store.record(DiagnosticEvent.CRASH,mapOf(DiagnosticField.EXCEPTION to "java.lang.IllegalStateException"),synchronous=true)
            }
            DiagnosticLogStore(dir,maxBytes=1500,startWorker=false).use { store ->
                val bytes=store.snapshot().values.single()
                assertTrue(bytes.size<=1500)
                val events=bytes.toString(Charsets.UTF_8).lines().filter(String::isNotBlank)
                    .map { Json.parseToJsonElement(it).jsonObject.getValue("event").jsonPrimitive.content }
                assertEquals("crash",events.last())
            }
        } finally { dir.deleteRecursively() }
    }

    @Test fun masksLongNumbersButPreservesValidDates() {
        val result=DiagnosticRedactor().text("20261111 20000229 21000229 20260230 12345678 123456789 202611110000")
        assertEquals("20261111 20000229 [redacted] [redacted] [redacted] [redacted] [redacted]",result)
        assertEquals("[redacted]",DiagnosticRedactor(setOf("12345678")).text("123456789012"))
    }

    @Test fun removesUrlCredentialsAndAllowsOnlyRegisteredConstants() {
        val result=DiagnosticRedactor().url("https://user:FAKE_PASSWORD@example.edu/table?term=2026-1&student=12345678&token=FAKE_TOKEN&unknown=opaque#ticket")
        for(value in listOf("user","FAKE_PASSWORD","12345678","FAKE_TOKEN","opaque","ticket")) assertFalse(result,result.contains(value))
        assertTrue(result,result.contains("term=2026-1"));assertTrue(result.contains("student="))
    }

    @Test fun removesFormsScriptsStorageAndAuthenticationBodies() {
        val html="""<html><script>let secret='FAKE_TOKEN'; let timetable=['Calculus'];</script><input value='FAKE_PASSWORD'><textarea>FAKE_NOTE</textarea><p>Calculus 20261111 123456789</p></html>"""
        val redactor=DiagnosticRedactor.forCapture("sid=FAKE_COOKIE","""{"localStorage":{"opaque":"FAKE_STORAGE"}}""",html)
        val clean=redactor.html(html)
        for(secret in listOf("FAKE_TOKEN","FAKE_PASSWORD","FAKE_NOTE","123456789")) assertFalse(clean,clean.contains(secret))
        assertTrue(clean.contains("timetable"));
        assertTrue(clean.contains("Calculus"));assertTrue(clean.contains("20261111"))
        val storage=redactor.json("""{"localStorage":{"opaque":"FAKE_STORAGE"},"sessionStorage":{"x":"FAKE_TOKEN"}}""",storage=true)
        assertFalse(storage.contains("FAKE_STORAGE"));assertFalse(storage.contains("FAKE_TOKEN"));assertTrue(storage.contains("opaque"))
        for(path in listOf("login","auth","cas","sso","password","passwd","pwd","token","ticket")) {
            val input="""[{"url":"https://example.edu/$path","requestBody":"opaque=FAKE_PASSWORD","responseBody":"FAKE_TOKEN"}]"""
            val json=redactor.json(input)
            assertFalse(json,json.contains("FAKE_PASSWORD"));assertFalse(json,json.contains("FAKE_TOKEN"))
        }
        val input="""[{"url":"https://example.edu/table","requestBody":"safe=1&passwd=FAKE_PASSWORD"}]"""
        assertFalse(redactor.json(input).contains("FAKE_PASSWORD"))
    }

    @Test fun keepsHeaderNamesAndRemovesSecretsCaseInsensitively() {
        val out=DiagnosticRedactor().headers("COOKIE: FAKE_COOKIE\nSet-Cookie: FAKE_COOKIE\nAUTHORIZATION: Bearer FAKE_TOKEN\nX-Api-Key: FAKE_KEY\nContent-Type: application/json")
        assertFalse(out.contains("FAKE_"));assertTrue(out.contains("COOKIE:"));assertTrue(out.contains("application/json"))
    }

    @Test fun harHeadersNumericIdentifiersAndAuthenticationQueriesAreRedacted() {
        val raw="""{"log":{"entries":[{"request":{"url":"https://example.edu/table?token=QUERY_SECRET","headers":[{"name":"Cookie","value":"HEADER_SECRET"}],"postData":{"mimeType":"application/json","text":"BODY_SECRET"}},"response":{"headers":[{"name":"Content-Type","value":"application/json"},{"name":"Set-Cookie","value":"RESPONSE_SECRET"}],"content":{"text":"AUTH_RESPONSE_SECRET"}}},{"request":{"url":"https://example.edu/table?term=2026-1"},"response":{"content":{"text":"{\"student\":123456789012,\"date\":20261111,\"course\":\"Synthetic Course\"}"}}}]}}"""
        val clean=DiagnosticRedactor().json(raw)
        for(secret in listOf("QUERY_SECRET","HEADER_SECRET","BODY_SECRET","RESPONSE_SECRET","AUTH_RESPONSE_SECRET","123456789012")) assertFalse(clean,clean.contains(secret))
        assertTrue(clean.contains("Synthetic Course"));assertTrue(clean.contains("20261111"));assertTrue(clean.contains("application/json"));assertTrue(clean.contains("Set-Cookie"))
        assertEquals("[redacted]",DiagnosticRedactor().form("OPAQUE_FORM_SECRET"))
    }

    @Test fun binaryDownloadsAreExplicitlyOmittedButTextIsRedacted() {
        val redactor=DiagnosticRedactor()
        assertNull(redactor.download(byteArrayOf(0x50,0x4b,0,1)))
        assertNull(redactor.download("%PDF-1.7".toByteArray()))
        assertNull(redactor.download(byteArrayOf(0xff.toByte())))
        val clean=redactor.download("BEGIN:VCALENDAR\nSUMMARY:Calculus\nDESCRIPTION:123456789012\nEND:VCALENDAR".toByteArray())!!
        assertTrue(clean.contains("Calculus"));assertFalse(clean.contains("123456789012"))
    }

    @Test fun exportedManifestAndBytesAgreeAndImportIsOptIn() {
        val entries=DiagnosticPackage.entries(emptyMap(),"{}","hello",null,listOf(byteArrayOf(1,2,3)),"QQ group")
        assertFalse(entries.containsKey("teaching-system.zip"))
        val observed=mutableMapOf<String,ByteArray>()
        java.util.zip.ZipInputStream(DiagnosticPackage.zip(entries).inputStream()).use { stream ->
            while(true) {val entry=stream.nextEntry ?: break;observed[entry.name]=stream.readBytes()}
        }
        assertEquals(entries.keys,observed.keys)
        entries.forEach { (key,bytes) -> assertArrayEquals(bytes,observed[key]) }
    }
}
