package io.github.umedzhan.devtools.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.umedzhan.devtools.R
import io.github.umedzhan.devtools.core.encode.*
import io.github.umedzhan.devtools.ui.components.*
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** Ikki tomonga o'giradigan toollar uchun umumiy ekran. */
@Composable
fun TwoWay(forwardLabel: Int, backLabel: Int, forward: (String) -> String, back: (String) -> String, vararg keys: Any?, extra: @Composable () -> Unit = {}) = ToolPage {
    var ahead by keep("ahead") { true }
    var text by keep("text") { "" }
    val r = compute(ahead, text, *keys) { if (text.isEmpty()) null else if (ahead) forward(text) else back(text) }
    Modes(listOf(true, false), ahead, { ahead = it }) { stringResource(if (it) forwardLabel else backLabel) }
    extra()
    InputField(text, { text = it }, stringResource(R.string.input), error = r.error)
    r.value?.let { out -> Output(out, onSwap = { text = out; ahead = !ahead }) }
}

@Composable
fun Base64Tool() {
    var url by keep("url") { false }
    TwoWay(R.string.encode, R.string.decode, { Codec.base64(it.toByteArray(), url) }, { Codec.utf8(Codec.unbase64(it)) }, url) {
        Choice(url, stringResource(R.string.base64_url)) { url = !url }
    }
}

@Composable fun UrlEncodeTool() = TwoWay(R.string.encode, R.string.decode, Codec::urlEncode, { Codec.urlDecode(it) })
@Composable fun HtmlTool() = TwoWay(R.string.encode, R.string.decode, Codec::htmlEncode, Codec::htmlDecode)
@Composable fun HexTool() = TwoWay(R.string.encode, R.string.decode, { Codec.hex(it.toByteArray(), " ") }, { Codec.utf8(Codec.unhex(it)) })
@Composable fun YamlToolScreen() = TwoWay(R.string.to_yaml, R.string.to_json, YamlTool::toYaml, YamlTool::toJson)
@Composable fun CsvToolScreen() = TwoWay(R.string.to_csv, R.string.to_json, CsvTool::toCsv, CsvTool::toJson)

@Composable
fun BaseTool() = ToolPage {
    val names = mapOf(2 to R.string.base_2, 8 to R.string.base_8, 10 to R.string.base_10, 16 to R.string.base_16)
    var radix by keep("radix") { 10 }
    var text by keep("text") { "" }
    val r = compute(radix, text) { if (text.isBlank()) null else NumberBase.parse(text, radix) }
    Modes(names.keys.toList(), radix, { radix = it }) { stringResource(names.getValue(it)) }
    InputField(text, { text = it }, stringResource(R.string.number), error = r.error, minLines = 1)
    r.value?.let { n -> Facts(names.map { (b, name) -> stringResource(name) to n.toString(b).uppercase() }) }
}

@Composable
fun TimeTool() = ToolPage {
    var text by keep("text") { (System.currentTimeMillis() / 1000).toString() }
    val zone = ZoneId.systemDefault()
    val r = compute(text, zone) { if (text.isBlank()) null else UnixTime.parse(text, zone) }
    InputField(text, { text = it }, stringResource(R.string.time_input), error = r.error, singleLine = true, hint = stringResource(R.string.time_hint))
    FilledTonalButton({ text = (System.currentTimeMillis() / 1000).toString() }) { Text(stringResource(R.string.now)) }
    r.value?.let { t ->
        val local = t.atZone(zone)
        Facts(listOf(
            stringResource(R.string.time_local) + " · " + zone.id to runCatching { local.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.LONG, FormatStyle.MEDIUM)) }.getOrDefault(local.toString()),
            "ISO 8601" to local.toOffsetDateTime().toString(),
            stringResource(R.string.time_utc) to t.toString(),
            stringResource(R.string.time_seconds) to t.epochSecond.toString(),
            stringResource(R.string.time_millis) to runCatching { t.toEpochMilli().toString() }.getOrDefault("—"),
        ))
    }
}

@Composable
fun ColorToolScreen() = ToolPage {
    var text by keep("text") { "#4A4FD0" }
    val r = compute(text) { if (text.isBlank()) null else ColorTool.parse(text) }
    InputField(text, { text = it }, stringResource(R.string.color_input), error = r.error, singleLine = true, support = stringResource(R.string.color_hint))
    r.value?.let { c ->
        val sample = stringResource(R.string.color_sample, c.hex())
        Box(Modifier.fillMaxWidth().height(120.dp).background(Color(c.argb), MaterialTheme.shapes.extraLarge).semantics { contentDescription = sample })
        Facts(listOf("HEX" to c.hex(), "RGB" to c.rgb(), "HSL" to c.hsl()))
        if (c.a == 1.0) Facts(listOf(contrast(R.string.contrast_white, c, 255), contrast(R.string.contrast_black, c, 0)), mono = false)
    }
}

@Composable
private fun contrast(name: Int, c: Rgb, v: Int): Pair<String, String> {
    val x = c.contrast(Rgb(v, v, v))
    // Yaxlitlash 4.496 ni 4.5 qilib ko'rsatmasligi uchun pastga
    val shown = String.format(Locale.ROOT, "%.2f", kotlin.math.floor(x * 100) / 100)
    return stringResource(name) to stringResource(if (x >= 4.5) R.string.contrast_pass else if (x >= 3) R.string.contrast_large else R.string.contrast_fail, shown)
}
