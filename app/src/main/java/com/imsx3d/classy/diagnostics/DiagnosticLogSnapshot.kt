package com.imsx3d.classy.diagnostics

import kotlinx.serialization.json.*

data class DiagnosticLogSnapshot(val files: Map<String, ByteArray>, val skippedLines: Int) {
    companion object {
        private fun validatedRow(row: JsonObject): JsonObject {
            require(row.keys == setOf("time", "level", "module", "event", "fields"))
            val time = java.time.Instant.parse(row.getValue("time").jsonPrimitive.content)
            val event = DiagnosticEvent.valueOf(row.getValue("event").jsonPrimitive.content.uppercase())
            require(row.getValue("level").jsonPrimitive.content == event.level)
            require(row.getValue("module").jsonPrimitive.content == event.module)
            val fields = row.getValue("fields").jsonObject.map { (key, value) ->
                val primitive = value.jsonPrimitive
                val field = DiagnosticField.valueOf(key.uppercase())
                require(key == field.name.lowercase())
                val decoded: Any = if (primitive.isString) primitive.content else
                    primitive.booleanOrNull ?: primitive.intOrNull ?: primitive.longOrNull ?:
                    requireNotNull(primitive.floatOrNull)
                field to decoded
            }.toMap()
            val checked = DiagnosticRegistry.accept(event, fields)
            return buildJsonObject {
                put("time", time.toString())
                put("level", event.level)
                put("module", event.module)
                put("event", event.name.lowercase())
                put("fields", buildJsonObject {
                    checked.forEach { (key, value) ->
                        put(key, when (value) {
                            is Number -> JsonPrimitive(value)
                            is Boolean -> JsonPrimitive(value)
                            else -> JsonPrimitive(value.toString())
                        })
                    }
                })
            }
        }

        fun read(files: Map<String, ByteArray>): DiagnosticLogSnapshot {
            var skipped = 0
            val clean = files.mapValues { (_, bytes) ->
                buildString {
                    bytes.toString(Charsets.UTF_8).lineSequence().forEach { line ->
                        if (line.isBlank()) return@forEach
                        val clean = runCatching {
                            require('\u0000' !in line && '\uFFFD' !in line)
                            validatedRow(Json.parseToJsonElement(line).jsonObject)
                        }.getOrNull()
                        if (clean != null) appendLine(clean.toString()) else skipped++
                    }
                }.toByteArray(Charsets.UTF_8)
            }
            return DiagnosticLogSnapshot(clean, skipped)
        }
    }
}
