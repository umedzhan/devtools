package io.github.umedzhan.devtools.ui.tools

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.umedzhan.devtools.R
import io.github.umedzhan.devtools.core.net.*
import io.github.umedzhan.devtools.ui.components.*
import com.google.zxing.common.BitMatrix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun QrToolScreen() = ToolPage {
    var text by keep("text") { "" }
    val r = compute(text) { if (text.isEmpty()) null else QrTool.matrix(text) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val m = r.value
        if (uri != null && m != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { context.contentResolver.openOutputStream(uri)!!.use { bitmap(m).compress(Bitmap.CompressFormat.PNG, 100, it) } }.getOrDefault(false) }
            toast(context, if (ok) R.string.saved else R.string.save_failed)
        }
    }
    InputField(text, { text = it }, stringResource(R.string.qr_input), error = r.error, minLines = 2)
    r.value?.let { m ->
        val label = stringResource(R.string.qr_description)
        // Skanerlar uchun mavzudan qat'i nazar oq fonda qora
        Box(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 360.dp).fillMaxWidth().aspectRatio(1f).background(Color.White, MaterialTheme.shapes.extraLarge).semantics { contentDescription = label }) {
            Canvas(Modifier.fillMaxSize()) {
                val s = size.width / m.width
                for (y in 0 until m.height) for (x in 0 until m.width) if (m[x, y]) drawRect(Color.Black, Offset(x * s, y * s), Size(s + 0.5f, s + 0.5f))
            }
        }
        PrimaryButton(stringResource(R.string.qr_save), Icons.Rounded.Save, Modifier.fillMaxWidth()) { save.launch("qr.png") }
    }
}

private fun bitmap(m: BitMatrix): Bitmap {
    val k = (1024 / m.width).coerceAtLeast(4)
    val w = m.width * k
    return Bitmap.createBitmap(IntArray(w * w) { if (m[it % w / k, it / w / k]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }, w, w, Bitmap.Config.ARGB_8888)
}

@Composable
fun CronTool() = ToolPage {
    var text by keep("text") { "*/15 9-17 * * 1-5" }
    val r = compute(text) { if (text.isBlank()) null else Cron.parse(text) }
    val next = compute(text) { if (text.isBlank()) null else Cron.parse(text).next(ZonedDateTime.now(), 5) }
    InputField(text, { text = it }, stringResource(R.string.cron_input), error = r.error ?: next.error, singleLine = true)
    r.value?.let { cron ->
        val names = listOf(R.string.cron_minute, R.string.cron_hour, R.string.cron_day, R.string.cron_month, R.string.cron_weekday)
        val every = stringResource(R.string.cron_every)
        val locale = androidx.compose.ui.platform.LocalLocale.current.platformLocale
        Facts(cron.fields.mapIndexed { i, f ->
            val v = when {
                f.every -> every
                f.unit == Cron.Unit.MONTH -> f.values.joinToString(", ") { java.time.Month.of(it).getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, locale) }
                f.unit == Cron.Unit.WEEKDAY -> f.values.joinToString(", ") { java.time.DayOfWeek.of(if (it == 0) 7 else it).getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, locale) }
                else -> f.values.joinToString(", ")
            }
            "${stringResource(names[i])}  ${f.source}" to v
        }, mono = false)
    }
    next.value?.let { list ->
        SectionTitle(stringResource(R.string.cron_next))
        val fmt = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.FULL, FormatStyle.SHORT)
        Facts(list.mapIndexed { i, t -> "${i + 1}" to t.format(fmt) }, mono = false)
    }
}

@Composable
fun StatusTool() = ToolPage {
    var query by keep("query") { "" }
    InputField(query, { query = it }, stringResource(R.string.status_search), singleLine = true)
    val q = query.trim()
    val found = HttpStatus.all.filter { (code, name) -> code.toString().startsWith(q) || name.contains(q, true) }
    if (found.isEmpty()) EmptyState(Icons.Rounded.SearchOff, stringResource(R.string.nothing_found), stringResource(R.string.nothing_found_hint))
    val titles = listOf(R.string.status_1, R.string.status_2, R.string.status_3, R.string.status_4, R.string.status_5)
    found.groupBy { it.first / 100 }.forEach { (kind, rows) ->
        SectionTitle("${kind}xx · " + stringResource(titles[kind - 1]))
        Facts(rows.map { "${it.first}" to it.second }, mono = false)
    }
}

@Composable
fun UrlParseTool() = ToolPage {
    var text by keep("text") { "" }
    val r = compute(text) { if (text.isBlank()) null else UrlTool.parse(text) }
    InputField(text, { text = it }, "URL", error = r.error, minLines = 2, keyboard = KeyboardType.Uri)
    r.value?.let { u ->
        Facts(listOf(R.string.url_scheme to u.scheme, R.string.url_user to u.user, R.string.url_host to u.host, R.string.url_port to u.port?.toString(), R.string.url_path to u.path, R.string.url_fragment to u.fragment)
            .mapNotNull { (n, v) -> v?.let { stringResource(n) to it } })
        if (u.query.isNotEmpty()) { SectionTitle(stringResource(R.string.api_params)); Facts(u.query) }
    }
}

@Composable
fun SubnetTool() = ToolPage {
    var text by keep("text") { "192.168.1.0/24" }
    val r = compute(text) { if (text.isBlank()) null else Subnet.parse(text) }
    InputField(text, { text = it }, stringResource(R.string.subnet_input), error = r.error, singleLine = true)
    r.value?.let { s ->
        Facts(listOf(
            stringResource(R.string.subnet_network) to "${s.network}/${s.prefix}", stringResource(R.string.subnet_mask) to s.mask, stringResource(R.string.subnet_wildcard) to s.wildcard,
            stringResource(R.string.subnet_broadcast) to s.broadcast, stringResource(R.string.subnet_range) to "${s.first} – ${s.last}", stringResource(R.string.subnet_hosts) to s.hosts.toString(),
        ))
    }
}
