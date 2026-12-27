package com.imsx3d.classy.diagnostics

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import org.jsoup.Jsoup
import kotlinx.serialization.json.*

class DiagnosticRedactor(private val secrets: Set<String> = emptySet()) {
    companion object {
        const val MASK = "[redacted]"
        private val sensitive = Regex("login|auth|cas|sso|password|passwd|pwd|token|ticket|cookie|secret|session|credential|学号|密码", RegexOption.IGNORE_CASE)
        private const val IDENTITY_FIELDS = "account|user[-_]?name|student(?:[-_]?id)?|学号|账号|账户|邮箱|(?:x[-_])?api[-_]?key"
        private val identity = Regex(IDENTITY_FIELDS, RegexOption.IGNORE_CASE)
        private val cookieHeader = Regex("""(?im)((?:^[ \t]*(?:set-)?cookie[ \t]*=|\bcookie[ \t]*[:：])[ \t]*)[^\r\n]+""")
        private val numbers = Regex("(?<![0-9])[0-9]{8,}(?![0-9])")
        private val constantKeys = setOf("term", "semester", "xnm", "xqm", "xnxq", "gnmkdm", "module", "week", "zc", "page", "size")
        fun sensitiveName(name: String) = sensitive.containsMatchIn(name)
        fun forCapture(cookies: String?, storage: String?, vararg captures: String?): DiagnosticRedactor {
            val values = mutableSetOf<String>()
            cookies.orEmpty().split(';').forEach { val v=it.substringAfter('=', "").trim(); if (v.isNotBlank()) values += v }
            fun collect(value: JsonElement, all: Boolean = false) {
                when (value) {
                    is JsonObject -> value.forEach { (k,v) -> collect(v, all || sensitiveName(k) || identity.matches(k) || k in setOf("requestBody", "postData")) }
                    is JsonArray -> value.forEach { collect(it, all) }
                    is JsonPrimitive -> if (all && value.isString && value.content.isNotBlank()) {
                        values += value.content
                        runCatching { Json.parseToJsonElement(value.content) }.getOrNull()?.let { if (it !is JsonPrimitive) collect(it,true) }
                        value.content.split('&').forEach { field -> if ('=' in field) {
                            val v=runCatching { URLDecoder.decode(field.substringAfter('='), "UTF-8") }.getOrDefault("")
                            if (v.isNotBlank()) values += v
                        } }
                    }
                    else -> Unit
                }
            }
            (listOf(storage) + captures).filterNotNull().forEach { raw ->
                runCatching { Json.parseToJsonElement(raw) }.getOrNull()?.let { collect(it, raw==storage) }
                if (raw.trimStart().startsWith('<')) runCatching { Jsoup.parse(raw).select("input[value],textarea").forEach { e ->
                    val v=if(e.tagName()=="textarea") e.text() else e.attr("value")
                    if(v.isNotBlank()) values += v
                } }
            }
            return DiagnosticRedactor(values.filter { it.length >= 3 }.toSet())
        }
    }

    // Notes can contain pasted request fragments. A truncated value has no reliable end.
    internal fun note(raw: String): String {
        val input = raw.take(4000)
        val trimmed = input.trimStart()
        if (trimmed.startsWith("{") || trimmed.startsWith("[{")) {
            return json(trimmed)
        }
        val assignment = Regex("""(?i)(?:password|passwd|pwd|token|ticket|secret|authorization|cookie|session|credential|$IDENTITY_FIELDS)["']?\s*[:=：]""")
        val match = assignment.find(input) ?: return text(input)
        return text(input.substring(0, match.range.last + 1)) + MASK
    }

    fun text(raw: String): String {
        var value=raw
        secrets.sortedByDescending { it.length }.forEach { secret ->
            value=if(secret.all(Char::isDigit)) Regex("(?<![0-9])"+Regex.escape(secret)+"(?![0-9])").replace(value,MASK)
                else value.replace(secret,MASK)
        }
        value=Regex("""https?://[^\s<>"']+""").replace(value) { url(it.value) }
        value = cookieHeader.replace(value) { it.groupValues[1] + MASK }
        value = Regex("""(?i)((?:["']?(?:password|passwd|pwd|token|ticket|secret|authorization|cookie|session|credential|$IDENTITY_FIELDS)["']?)\s*[:=：]\s*)("[^"]*"|'[^']*'|(?:Bearer|Basic)\s+[^\s;&<]+|[^\s;&<]+)""")
            .replace(value) {
                val quote = it.groupValues[2].firstOrNull()?.takeIf { char -> char == '\'' || char == '"' }
                it.groupValues[1] + if (quote == null) MASK else "$quote$MASK$quote"
            }
        value = Regex("""(?i)\b(?:Bearer|Basic)\s+[A-Za-z0-9_./+=~-]+""").replace(value, MASK)
        value = Regex("""(?i)(?:file://|content://)[^\s<>"']+|/(?:Users|home|data/user|data/data|storage/emulated|sdcard|private/var|var/mobile)/[^\r\n<>"']+|[A-Za-z]:\\(?:Users|Documents and Settings)\\[^\r\n<>"']+""")
            .replace(value, MASK)
        value=numbers.replace(value) { match ->
            val n=match.value
            val date=if(n.length==8 && n.take(4).toInt() in 2000..2100)
                runCatching { LocalDate.parse(n,DateTimeFormatter.BASIC_ISO_DATE) }.isSuccess else false
            if(date) n else MASK
        }
        return value
    }

    fun url(raw: String): String = runCatching {
        val uri=URI(raw)
        val query=uri.rawQuery?.split('&')?.joinToString("&") { field ->
            val key=URLDecoder.decode(field.substringBefore('='),"UTF-8")
            val value=URLDecoder.decode(field.substringAfter('=',""),"UTF-8")
            val safe=if(key.lowercase() in constantKeys && !sensitiveName(key) && value.matches(Regex("[A-Za-z0-9_.-]{0,32}")) && text(value)==value) value else MASK
            URLEncoder.encode(key,"UTF-8")+"="+URLEncoder.encode(safe,"UTF-8")
        }
        URI(uri.scheme,null,uri.host,uri.port,text(uri.path.orEmpty()),null,null).toASCIIString() + (query?.let { "?$it" } ?: "")
    }.getOrDefault(MASK)

    fun headers(raw: String): String = raw.lines().joinToString("\n") { line ->
        val key=line.substringBefore(':').trim()
        val value=line.substringAfter(':',"").trim()
        "$key: ${headerValue(key,value)}"
    }
    private fun headerValue(key: String,value: String): String = when(key.lowercase()) {
        "content-type", "content-length", "cache-control" -> text(value)
        "location", "referer", "referrer" -> url(value)
        else -> MASK
    }

    fun html(raw: String): String {
        val document=Jsoup.parse(raw)
        document.select("script").forEach { e -> e.text(text(e.data())) }
        document.select("input").forEach { it.removeAttr("value"); it.removeAttr("checked") }
        document.select("textarea").forEach { it.text("") }
        document.select("[contenteditable]").forEach { it.text("") }
        document.allElements.forEach { e ->
            e.attributes().asList().forEach { a ->
                when {
                    a.key.startsWith("on") || a.key.startsWith("data-") || sensitiveName(a.key) -> e.removeAttr(a.key)
                    a.key in setOf("href","src","action") -> e.attr(a.key,url(a.value))
                }
            }
        }
        return text(document.outerHtml())
    }

    fun json(raw: String, storage: Boolean = false, inventory: Boolean = false): String {
        var parsed=runCatching { Json.parseToJsonElement(raw) }.getOrNull() ?: return MASK
        if(parsed is JsonPrimitive && parsed.isString) parsed=runCatching { Json.parseToJsonElement(parsed.content) }.getOrNull() ?: return MASK
        fun authenticationRequest(value: JsonObject): Boolean {
            val request=(value["request"] as? JsonObject) ?: value
            val requestUrl=(request["url"] as? JsonPrimitive)?.content.orEmpty()
            val uri=runCatching { URI(requestUrl) }.getOrNull()
            val body=(request["requestBody"] as? JsonPrimitive)?.content
                ?: ((request["postData"] as? JsonObject)?.get("text") as? JsonPrimitive)?.content.orEmpty()
            return sensitiveName(uri?.path.orEmpty()) || uri?.rawQuery.orEmpty().split('&').any {
                sensitiveName(runCatching { URLDecoder.decode(it.substringBefore('='),"UTF-8") }.getOrDefault(it))
            } || runCatching { Json.parseToJsonElement(body) as? JsonObject }.getOrNull()?.keys.orEmpty().any(::sensitiveName) ||
                body.split('&').any { sensitiveName(it.substringBefore('=')) }
        }
        fun clean(value: JsonElement, parent: String = "", auth: Boolean = false): JsonElement = when(value) {
            is JsonObject -> {
                val authenticated=auth || authenticationRequest(value)
                JsonObject(value.mapValues { (key,v) -> when {
                    storage && parent in setOf("sessionStorage","localStorage") -> JsonPrimitive(MASK)
                    key in setOf("sessionStorage","localStorage") -> clean(v,key,authenticated)
                    (parent.endsWith("Headers",true) || parent=="headers") && value["name"] is JsonPrimitive ->
                        if(key=="name") JsonPrimitive(text((v as? JsonPrimitive)?.content.orEmpty()))
                        else JsonPrimitive(headerValue(value.getValue("name").jsonPrimitive.content,(v as? JsonPrimitive)?.content.orEmpty()))
                    parent.endsWith("Headers",true) || parent=="headers" -> JsonPrimitive(headerValue(key,(v as? JsonPrimitive)?.content.orEmpty()))
                    sensitiveName(key) || identity.matches(key) -> JsonPrimitive(MASK)
                    inventory && key in setOf("value","checked","selectedValues") -> JsonPrimitive(MASK)
                    key=="postData" && v is JsonObject -> buildJsonObject {
                        put("mimeType",(v["mimeType"] as? JsonPrimitive)?.content.orEmpty())
                        put("text",if(authenticated) "" else form((v["text"] as? JsonPrimitive)?.content.orEmpty()))
                    }
                    key in setOf("requestBody","postData") -> JsonPrimitive(if(authenticated) "" else form((v as? JsonPrimitive)?.content.orEmpty()))
                    authenticated && key=="text" && parent=="content" -> JsonPrimitive("")
                    key.equals("url",true) || key in setOf("href","src","action","finalUrl") -> JsonPrimitive(url((v as? JsonPrimitive)?.content.orEmpty()))
                    key in setOf("requestHeaders","responseHeaders","headers") && v is JsonPrimitive -> JsonPrimitive(headers(v.content))
                    else -> clean(v,key,authenticated)
                } })
            }
            is JsonArray -> JsonArray(value.map { clean(it,parent,auth) })
            is JsonPrimitive -> if(!value.isString) {
                val safe=text(value.content)
                if(safe==value.content) value else JsonPrimitive(safe)
            } else {
                val s=value.content
                JsonPrimitive(when {
                    parent in setOf("body","responseBody") && auth -> ""
                    s.trimStart().startsWith('<') -> html(s)
                    s.trimStart().startsWith('{') || s.trimStart().startsWith('[') -> json(s,storage,inventory)
                    else -> text(s)
                })
            }
            else -> JsonNull
        }
        return clean(parsed).toString()
    }

    fun form(raw: String): String {
        if(raw.isBlank()) return ""
        val parsed=runCatching { Json.parseToJsonElement(raw) }.getOrNull()
        if(parsed is JsonObject) return JsonObject(parsed.mapValues { JsonPrimitive(MASK) }).toString()
        return raw.split('&').joinToString("&") { if('=' in it) text(it.substringBefore('='))+"="+MASK else MASK }
    }

    fun download(bytes: ByteArray): String? {
        val raw=runCatching { Charsets.UTF_8.newDecoder()
            .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
            .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
            .decode(java.nio.ByteBuffer.wrap(bytes)).toString() }.getOrNull() ?: return null
        if(raw.startsWith("%PDF") || raw.any { it.code<32 && it !in "\t\r\n" }) return null
        return entry("download.body",raw)
    }

    fun entry(path: String, raw: String): String = when {
        path=="cookies-names.txt" -> raw.split(';').map { it.substringBefore('=').trim() }.filter { it.isNotBlank() }.joinToString("\n")
        path.endsWith(".html") -> html(raw)
        path=="dom-inventory.txt" -> json(raw,inventory=true)
        path=="5-storage/storage.json" -> json(raw,storage=true)
        path.endsWith(".json") || path.endsWith(".har") -> json(raw)
        path.endsWith(".body") -> when { raw.trimStart().startsWith('<') -> html(raw); raw.trimStart().startsWith('{') || raw.trimStart().startsWith('[') -> json(raw); else -> text(raw) }
        else -> text(raw)
    }
}
