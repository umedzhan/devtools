package io.github.umedzhan.devtools.core.encode

import io.github.umedzhan.devtools.core.Err
import io.github.umedzhan.devtools.core.fail
import io.github.umedzhan.devtools.core.text.JsonTool
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.yaml.snakeyaml.DumperOptions
import org.yaml.snakeyaml.LoaderOptions
import org.yaml.snakeyaml.Yaml
import org.yaml.snakeyaml.constructor.SafeConstructor
import org.yaml.snakeyaml.error.YAMLException
import org.yaml.snakeyaml.nodes.Tag
import org.yaml.snakeyaml.representer.Representer
import org.yaml.snakeyaml.resolver.Resolver
import java.math.BigDecimal
import java.math.BigInteger
import java.util.regex.Pattern

object YamlTool {
    /** Sanalar matnligicha qoladi: aks holda 2024-01-01 boshqa ko'rinishga o'tib ketadi. */
    private class PlainDates : Resolver() {
        override fun addImplicitResolver(tag: Tag, regexp: Pattern, first: String?, limit: Int) {
            if (tag != Tag.TIMESTAMP) super.addImplicitResolver(tag, regexp, first, limit)
        }
    }

    fun toYaml(json: String): String {
        val dump = DumperOptions().apply { defaultFlowStyle = DumperOptions.FlowStyle.BLOCK; isAllowUnicode = true; splitLines = false }
        return Yaml(Representer(dump), dump).dump(plain(JsonTool.parse(json))).trimEnd()
    }

    fun toJson(yaml: String): String {
        val value = try {
            val load = LoaderOptions()
            Yaml(SafeConstructor(load), Representer(DumperOptions()), DumperOptions(), load, PlainDates()).load<Any?>(yaml)
        } catch (e: YAMLException) {
            fail(Err.BAD_YAML, e.message?.lineSequence()?.take(3)?.joinToString(" ") { it.trim() }, e)
        }
        return JsonTool.pretty(element(value))
    }

    private fun plain(e: JsonElement): Any? = when (e) {
        is JsonNull -> null
        is JsonObject -> e.mapValuesTo(LinkedHashMap()) { plain(it.value) }
        is JsonArray -> e.map { plain(it) }
        is JsonPrimitive -> when {
            e.isString -> e.content
            e.content == "true" || e.content == "false" -> e.content.toBoolean()
            else -> e.content.toBigIntegerOrNull() ?: BigDecimal(e.content)
        }
    }

    private fun element(v: Any?): JsonElement = when (v) {
        null -> JsonNull
        is Map<*, *> -> JsonObject(v.entries.associate { it.key.toString() to element(it.value) })
        is Iterable<*> -> JsonArray(v.map(::element))
        is Boolean -> JsonPrimitive(v)
        is Double -> if (v.isFinite()) JsonPrimitive(v) else JsonPrimitive(v.toString())
        is Number -> JsonPrimitive(v)
        is ByteArray -> JsonPrimitive(Codec.base64(v))
        else -> JsonPrimitive(v.toString())
    }
}

object CsvTool {
    fun toCsv(json: String): String {
        val rows = (JsonTool.parse(json) as? JsonArray)?.map { it as? JsonObject ?: fail(Err.CSV_NEEDS_ARRAY) } ?: fail(Err.CSV_NEEDS_ARRAY)
        val columns = rows.flatMapTo(LinkedHashSet()) { it.keys }
        if (columns.isEmpty()) return ""
        val lines = mutableListOf(columns.joinToString(",", transform = ::quote))
        rows.mapTo(lines) { r -> columns.joinToString(",") { quote(cell(r[it])) } }
        return lines.joinToString("\n")
    }

    /** Qiymatlar matn bo'lib qoladi: "007" kabi kodlar songa aylanib buzilmaydi. */
    fun toJson(csv: String): String {
        val rows = parse(csv.removePrefix("\uFEFF")).filterNot { it.size == 1 && it[0].isEmpty() }
        if (rows.isEmpty()) fail(Err.BAD_CSV)
        val head = rows.first()
        return JsonTool.pretty(JsonArray(rows.drop(1).mapIndexed { i, r ->
            if (r.size > head.size) fail(Err.BAD_CSV, (i + 2).toString())
            JsonObject(head.mapIndexed { c, name -> name to JsonPrimitive(r.getOrElse(c) { "" }) }.toMap())
        }))
    }

    private fun cell(e: JsonElement?): String = when (e) { null, is JsonNull -> ""; is JsonPrimitive -> e.content; else -> e.toString() }
    private fun quote(s: String) = if (s.any { it in ",\"\n\r" }) "\"" + s.replace("\"", "\"\"") + "\"" else s

    fun parse(s: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        fun endRow() { row += cell.toString(); cell.clear(); rows += row; row = mutableListOf() }
        while (i < s.length) {
            val c = s[i]
            when {
                quoted && c == '"' && s.getOrNull(i + 1) == '"' -> { cell.append('"'); i++ }
                quoted && c == '"' -> quoted = false
                quoted -> cell.append(c)
                c == '"' && cell.isEmpty() -> quoted = true
                c == ',' -> { row += cell.toString(); cell.clear() }
                c == '\r' && s.getOrNull(i + 1) == '\n' -> Unit
                c == '\n' || c == '\r' -> endRow()
                else -> cell.append(c)
            }
            i++
        }
        if (quoted) fail(Err.BAD_CSV)
        if (cell.isNotEmpty() || row.isNotEmpty()) endRow()
        return rows
    }
}

object NumberBase {
    fun parse(s: String, radix: Int): BigInteger {
        var t = s.trim().replace("_", "").replace(" ", "").lowercase()
        val neg = t.startsWith("-")
        t = t.removePrefix("-")
        t = when (radix) { 16 -> t.removePrefix("0x"); 2 -> t.removePrefix("0b"); 8 -> t.removePrefix("0o"); else -> t }
        if (t.isEmpty() || t.any { it == '-' || it == '+' }) fail(Err.BAD_NUMBER)
        if (t.length > 4096) fail(Err.TOO_LARGE)
        return t.toBigIntegerOrNull(radix)?.let { if (neg) it.negate() else it } ?: fail(Err.BAD_NUMBER)
    }
}
