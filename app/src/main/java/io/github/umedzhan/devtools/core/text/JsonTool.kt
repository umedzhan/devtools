package io.github.umedzhan.devtools.core.text

import io.github.umedzhan.devtools.core.Err
import io.github.umedzhan.devtools.core.fail
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

@OptIn(ExperimentalSerializationApi::class)
object JsonTool {
    private val printer = Json { prettyPrint = true; prettyPrintIndent = "  " }
    private val number = Regex("-?(0|[1-9]\\d*)(\\.\\d+)?([eE][+-]?\\d+)?")

    fun parse(s: String): JsonElement {
        val e = try { Json.parseToJsonElement(s) } catch (e: SerializationException) {
            fail(Err.BAD_JSON, e.message?.lineSequence()?.first()?.take(160), e)
        }
        check(e)
        return e
    }

    fun pretty(e: JsonElement): String = printer.encodeToString(JsonElement.serializer(), e)
    fun pretty(s: String): String = pretty(parse(s))
    fun minify(s: String): String = parse(s).toString()

    /** Kutubxona qo'shtirnoqsiz so'zni ham o'tkazib yuboradi; standart bo'yicha bu xato. */
    private fun check(e: JsonElement) {
        when (e) {
            is JsonObject -> e.values.forEach(::check)
            is JsonArray -> e.forEach(::check)
            is JsonNull -> Unit
            is JsonPrimitive -> if (!e.isString && e.content != "true" && e.content != "false" && !number.matches(e.content)) fail(Err.BAD_JSON, e.content.take(60))
        }
    }
}
