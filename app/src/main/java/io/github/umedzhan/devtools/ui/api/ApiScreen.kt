@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.umedzhan.devtools.ui.api

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.umedzhan.devtools.R
import io.github.umedzhan.devtools.api.*
import io.github.umedzhan.devtools.api.Pair
import io.github.umedzhan.devtools.core.ToolError
import io.github.umedzhan.devtools.core.net.HttpStatus
import io.github.umedzhan.devtools.ui.components.*
import java.util.Locale

@Composable
fun ApiScreen(wide: Boolean) = CompositionLocalProvider(LocalToolId provides "api") {
    val model: ApiModel = viewModel()
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { model.flush() }
    var library by keep("library") { false }
    if (!model.ready) return@CompositionLocalProvider
    if (library) {
        BackHandler { library = false }
        LibraryScreen(model) { library = false }
    } else RequestScreen(model, wide) { library = true }
    if (model.loadFailed) AlertDialog(
        { model.loadFailed = false }, { TextButton({ model.loadFailed = false }) { Text(stringResource(R.string.close)) } },
        icon = { Icon(Icons.Rounded.WarningAmber, null) }, title = { Text(stringResource(R.string.error)) }, text = { Text(stringResource(R.string.api_load_failed)) },
    )
}

@Composable
private fun RequestScreen(model: ApiModel, wide: Boolean, onLibrary: () -> Unit) {
    val context = LocalContext.current
    val res = LocalResources.current
    val clip = rememberClip()
    var menu by remember { mutableStateOf(false) }
    var curl by remember { mutableStateOf(false) }
    var save by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<ToolError?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) model.importPostman(uri) { r ->
            failure = r.error
            r.value?.let { android.widget.Toast.makeText(context, res.getString(R.string.api_imported, it), android.widget.Toast.LENGTH_LONG).show(); onLibrary() }
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(model.data.draft.name.ifEmpty { stringResource(R.string.api_new) }, style = MaterialTheme.typography.titleLargeEmphasized, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                actions = {
                    IconAction(Icons.Rounded.CollectionsBookmark, R.string.api_library, onClick = onLibrary)
                    Box {
                        IconAction(Icons.Rounded.MoreVert, R.string.more) { menu = true }
                        DropdownMenu(menu, { menu = false }) {
                            @Composable fun entry(icon: androidx.compose.ui.graphics.vector.ImageVector, label: Int, action: () -> Unit) =
                                DropdownMenuItem({ Text(stringResource(label)) }, { menu = false; action() }, leadingIcon = { Icon(icon, null) })
                            entry(Icons.Rounded.Add, R.string.api_new) { model.open(ApiRequest()) }
                            entry(Icons.Rounded.BookmarkAdd, R.string.api_save_request) { save = true }
                            entry(Icons.Rounded.ContentCopy, R.string.api_copy_curl) { clip.copy(Curl.export(model.data.draft.resolve(model.data.variables)), model.data.draft.auth.type != AuthType.NONE) }
                            entry(Icons.Rounded.Terminal, R.string.api_import_curl) { curl = true }
                            entry(Icons.Rounded.FileOpen, R.string.api_import_postman) { pick.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }
                        }
                    }
                },
                contentPadding = TopAppBarDefaults.ContentPadding,
            )
        },
        contentWindowInsets = WindowInsets(0),
    ) { pad ->
        val gap = Arrangement.spacedBy(12.dp)
        val edge = PaddingValues(16.dp)
        var find by keep("find") { "" }
        var showHeaders by keep("showHeaders") { false }
        val body = Modifier.fillMaxSize()
        val shown = model.result.value
        val lines = remember(shown, find) { shown?.lines.orEmpty().withIndex().filter { find.isEmpty() || it.value.contains(find, true) } }
        val response: LazyListScope.() -> Unit = { response(model, lines, find, { find = it }, showHeaders) { showHeaders = it } }
        if (wide) Row(Modifier.padding(pad).imePadding()) {
            LazyColumn(body.weight(1f), contentPadding = edge, verticalArrangement = gap) { item { Editor(model) } }
            LazyColumn(body.weight(1f), contentPadding = edge) { response() }
        } else LazyColumn(body.padding(pad).imePadding(), contentPadding = edge) {
            item("editor") { Box(Modifier.padding(bottom = 16.dp)) { Editor(model) } }
            response()
        }
    }
    if (curl) CurlDialog({ curl = false }) { model.open(it) }
    if (save) SaveDialog(model) { save = false }
    failure?.let { e -> AlertDialog({ failure = null }, { TextButton({ failure = null }) { Text(stringResource(R.string.close)) } }, title = { Text(stringResource(R.string.api_import_postman)) }, text = { Text(e.text()) }) }
}

private enum class Part(val label: Int) { PARAMS(R.string.api_params), HEADERS(R.string.api_headers), BODY(R.string.api_body), AUTH(R.string.api_auth) }

@Composable
private fun Editor(model: ApiModel) = Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    val r = model.data.draft
    var part by keep("part") { Part.PARAMS }
    var methods by remember { mutableStateOf(false) }
    val busy = model.result == Outcome.Busy
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box {
            val label = stringResource(R.string.api_method)
            FilledTonalButton({ methods = true }, Modifier.heightIn(min = 56.dp).semantics { contentDescription = "$label: ${r.method}" }, shape = fieldShape, contentPadding = PaddingValues(start = 16.dp, end = 8.dp)) {
                Text(r.method, style = MaterialTheme.typography.titleMediumEmphasized); Icon(Icons.Rounded.ArrowDropDown, null)
            }
            DropdownMenu(methods, { methods = false }) {
                ApiRequest.METHODS.forEach { m ->
                    DropdownMenuItem({ Text(m) }, { methods = false; model.draft { it.copy(method = m) } }, trailingIcon = if (m == r.method) ({ Icon(Icons.Rounded.Check, null) }) else null)
                }
            }
        }
        InputField(r.url, { v -> model.draft { it.copy(url = v.replace("\n", "")) } }, stringResource(R.string.api_url), Modifier.weight(1f), minLines = 1, maxLines = 4, keyboard = KeyboardType.Uri)
    }
    val environments = model.data.environments
    if (environments.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        environments.forEach { e -> val on = e.id == model.data.activeEnvironment; Choice(on, e.name) { model.update { it.copy(activeEnvironment = if (on) null else e.id) } } }
    }
    if (busy) FilledTonalButton({ model.cancel() }, Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text(stringResource(R.string.cancel), style = MaterialTheme.typography.titleMedium) }
    else PrimaryButton(stringResource(R.string.api_send), Icons.AutoMirrored.Rounded.Send, Modifier.fillMaxWidth(), enabled = r.url.isNotBlank()) { model.send() }
    val url = r.url.trim().substitute(model.data.variables)
    if (url.isNotEmpty() && !url.startsWith("https://", true) && !url.startsWith("{{")) Note(stringResource(R.string.api_http_warning), warning = true)

    val counts = mapOf(Part.PARAMS to r.params.count { it.enabled && it.key.isNotBlank() }, Part.HEADERS to r.headers.count { it.enabled && it.key.isNotBlank() })
    Modes(Part.entries, part, { part = it }) { p -> stringResource(p.label) + (counts[p]?.takeIf { it > 0 }?.let { " $it" } ?: "") }
    when (part) {
        Part.PARAMS -> Rows(r.params) { v -> model.draft { it.copy(params = v) } }
        Part.HEADERS -> Rows(r.headers) { v -> model.draft { it.copy(headers = v) } }
        Part.BODY -> BodyEditor(model, r)
        Part.AUTH -> AuthEditor(r.auth) { v -> model.draft { it.copy(auth = v) } }
    }
}

@Composable
fun Rows(rows: List<Pair>, onChange: (List<Pair>) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    rows.forEachIndexed { i, p ->
        fun set(v: Pair) = onChange(rows.toMutableList().also { it[i] = v })
        KeyValue(p.key, p.value, p.enabled, { set(p.copy(key = it)) }, { set(p.copy(value = it)) }, { set(p.copy(enabled = it)) }) { onChange(rows.filterIndexed { j, _ -> j != i }) }
    }
    AddRow { onChange(rows + Pair()) }
}

@Composable
private fun AddRow(onClick: () -> Unit) = TextButton(onClick) { Icon(Icons.Rounded.Add, null); Text(stringResource(R.string.api_add_row), Modifier.padding(start = 8.dp)) }

@Composable
private fun KeyValue(key: String, value: String, enabled: Boolean, onKey: (String) -> Unit, onValue: (String) -> Unit, onEnabled: (Boolean) -> Unit, valueSlot: (@Composable (Modifier) -> Unit)? = null, onDelete: () -> Unit) {
    val use = stringResource(R.string.api_enabled) + " " + key
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(enabled, onEnabled, Modifier.semantics { contentDescription = use })
        Row(Modifier.weight(1f), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
            Small(key, onKey, R.string.key, Modifier.weight(1f))
            if (valueSlot != null) valueSlot(Modifier.weight(1f)) else Small(value, onValue, R.string.value, Modifier.weight(1f))
        }
        IconAction(Icons.Rounded.DeleteOutline, R.string.delete, onClick = onDelete)
    }
}

@Composable
private fun Small(value: String, onChange: (String) -> Unit, label: Int, modifier: Modifier) =
    TextField(value, onChange, modifier, textStyle = monoStyle, label = { Text(stringResource(label)) }, maxLines = 4, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(autoCorrectEnabled = false), shape = MaterialTheme.shapes.medium, colors = fieldColors())

@Composable
private fun BodyEditor(model: ApiModel, r: ApiRequest) = Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    if (!r.allowsBody) { Note(stringResource(R.string.api_no_body)); return@Column }
    Modes(BodyType.entries, r.bodyType, { v -> model.draft { it.copy(bodyType = v) } }) {
        when (it) { BodyType.NONE -> stringResource(R.string.api_none); BodyType.JSON -> "JSON"; BodyType.TEXT -> stringResource(R.string.api_text); BodyType.FORM -> stringResource(R.string.api_form); BodyType.MULTIPART -> stringResource(R.string.api_multipart) }
    }
    when (r.bodyType) {
        BodyType.NONE -> Unit
        BodyType.JSON, BodyType.TEXT -> {
            // {{o'zgaruvchi}} bo'lgan tana hali JSON emas: xato emas, faqat qiymat qo'yilgach tekshiriladi
            val check = compute(r.body, r.bodyType, model.data.variables) { if (r.bodyType != BodyType.JSON || r.body.isBlank()) null else io.github.umedzhan.devtools.core.text.JsonTool.parse(r.body.substitute(model.data.variables)) }
            InputField(r.body, { v -> model.draft { it.copy(body = v) } }, stringResource(R.string.api_body), minLines = 6, maxLines = 16, error = check.error)
        }
        BodyType.FORM, BodyType.MULTIPART -> {
            val multi = r.bodyType == BodyType.MULTIPART
            var picking by remember { mutableIntStateOf(-1) }
            fun set(i: Int, v: FormPart) = model.draft { d -> d.copy(form = d.form.mapIndexed { j, p -> if (i == j) v else p }) }
            val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                model.data.draft.form.getOrNull(picking)?.let { if (uri != null) set(picking, it.copy(value = uri.toString(), fileName = model.fileName(uri))) }
            }
            r.form.forEachIndexed { i, p ->
                if (p.file && !multi) return@forEachIndexed
                KeyValue(p.key, p.value, p.enabled, { set(i, p.copy(key = it)) }, { set(i, p.copy(value = it)) }, { set(i, p.copy(enabled = it)) },
                    if (p.file) ({ m -> OutlinedButton({ picking = i; pick.launch(arrayOf("*/*")) }, m.heightIn(min = 56.dp)) { Text(p.fileName.ifEmpty { stringResource(R.string.api_choose_file) }, maxLines = 2) } }) else null,
                ) { model.draft { d -> d.copy(form = d.form.filterIndexed { j, _ -> j != i }) } }
            }
            FlowRow {
                AddRow { model.draft { it.copy(form = it.form + FormPart()) } }
                if (multi) TextButton({ model.draft { it.copy(form = it.form + FormPart(file = true)) } }) { Icon(Icons.Rounded.AttachFile, null); Text(stringResource(R.string.api_as_file), Modifier.padding(start = 8.dp)) }
            }
        }
    }
}

@Composable
private fun AuthEditor(a: Auth, onChange: (Auth) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Modes(AuthType.entries, a.type, { onChange(a.copy(type = it)) }) { when (it) { AuthType.NONE -> stringResource(R.string.api_none); AuthType.BEARER -> "Bearer"; AuthType.BASIC -> "Basic"; AuthType.API_KEY -> "API key" } }
    when (a.type) {
        AuthType.NONE -> Unit
        AuthType.BEARER -> SecretField(a.secret, { onChange(a.copy(secret = it)) }, stringResource(R.string.api_token))
        AuthType.BASIC, AuthType.API_KEY -> {
            val basic = a.type == AuthType.BASIC
            InputField(a.name, { onChange(a.copy(name = it)) }, stringResource(if (basic) R.string.api_username else R.string.api_key_name), singleLine = true)
            SecretField(a.secret, { onChange(a.copy(secret = it)) }, stringResource(if (basic) R.string.password else R.string.value))
            if (!basic) Choice(a.inQuery, stringResource(R.string.api_key_query)) { onChange(a.copy(inQuery = !a.inQuery)) }
        }
    }
}

private fun size(b: Long) = when { b < 1024 -> "$b B"; b < 1024 * 1024 -> String.format(Locale.ROOT, "%.1f KB", b / 1024.0); else -> String.format(Locale.ROOT, "%.1f MB", b / 1048576.0) }

private fun LazyListScope.response(model: ApiModel, lines: List<IndexedValue<String>>, find: String, onFind: (String) -> Unit, showHeaders: Boolean, onHeaders: (Boolean) -> Unit) {
    when (val o = model.result) {
        Outcome.Idle -> item("idle") { EmptyState(Icons.Rounded.SwapVerticalCircle, stringResource(R.string.api_empty_title), stringResource(R.string.api_empty_hint)) }
        Outcome.Busy -> item("busy") { Waiting(stringResource(R.string.api_waiting)) }
        is Outcome.Failed -> item("error") { ErrorCard(o.error) }
        is Outcome.Ok -> {
            val r = o.value.response
            item("head") { ResponseHead(model, o.value, lines.size, find, onFind, showHeaders, onHeaders) }
            if (showHeaders) item("headers") { Facts(r.headers) }
            else itemsIndexed(lines, key = { _, l -> l.index }) { i, l ->
                val mark = SpanStyle(background = MaterialTheme.colorScheme.primary, color = MaterialTheme.colorScheme.onPrimary)
                val c = MaterialTheme.colorScheme.surfaceContainerHigh
                val round = MaterialTheme.shapes.large
                val shape = androidx.compose.foundation.shape.RoundedCornerShape(
                    topStart = if (i == 0) round.topStart else ZERO, topEnd = if (i == 0) round.topEnd else ZERO,
                    bottomStart = if (i == lines.lastIndex) round.bottomStart else ZERO, bottomEnd = if (i == lines.lastIndex) round.bottomEnd else ZERO,
                )
                SelectionContainer(Modifier.fillMaxWidth().background(c, shape).padding(horizontal = 16.dp, vertical = if (i == 0 || i == lines.lastIndex) 8.dp else 0.dp)) {
                    Text(buildAnnotatedString {
                        append(l.value)
                        if (find.isNotEmpty()) { var at = l.value.indexOf(find, 0, true); while (at >= 0) { addStyle(mark, at, at + find.length); at = l.value.indexOf(find, at + find.length, true) } }
                    }, style = monoStyle)
                }
            }
        }
    }
}

private val ZERO = androidx.compose.foundation.shape.CornerSize(0.dp)

@Composable
private fun ResponseHead(model: ApiModel, s: ShownResponse, count: Int, find: String, onFind: (String) -> Unit, showHeaders: Boolean, onHeaders: (Boolean) -> Unit) = Column(Modifier.padding(bottom = 12.dp), Arrangement.spacedBy(12.dp)) {
    val context = LocalContext.current
    val clip = rememberClip()
    val r = s.response
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(r.contentType?.substringBefore(';')?.trim()?.takeIf { '/' in it } ?: "application/octet-stream")) { uri ->
        if (uri != null) model.saveResponse(uri) { toast(context, if (it) R.string.saved else R.string.save_failed) }
    }
    val c = MaterialTheme.colorScheme
    val (bg, fg) = when (r.status / 100) { 2 -> c.primaryContainer to c.onPrimaryContainer; 3 -> c.secondaryContainer to c.onSecondaryContainer; 4, 5 -> c.errorContainer to c.onErrorContainer; else -> c.surfaceContainerHighest to c.onSurface }
    Surface(Modifier.fillMaxWidth().semantics(true) { liveRegion = LiveRegionMode.Polite }, shape = MaterialTheme.shapes.extraLarge, color = bg, contentColor = fg) {
        Column(Modifier.padding(horizontal = 24.dp, vertical = 16.dp)) {
            Text("${r.status}", style = MaterialTheme.typography.displayMediumEmphasized)
            Text(r.message.ifEmpty { HttpStatus.name(r.status) }, style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.api_meta, r.millis, size(r.size)) + " · " + r.protocol, style = MaterialTheme.typography.bodyMedium)
        }
    }
    FlowRow(verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        Modes(listOf(false, true), showHeaders, onHeaders) { stringResource(if (it) R.string.api_headers else R.string.api_body) }
        if (r.text != null) IconAction(Icons.Rounded.ContentCopy, R.string.copy) { clip.copy(s.copy) }
        if (r.size > 0) IconAction(Icons.Rounded.Save, R.string.save) {
            val ext = r.contentType.orEmpty().let { t -> android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(t.substringBefore(';').trim()) ?: "bin" }
            save.launch("response.$ext")
        }
    }
    if (!showHeaders) when {
        r.size == 0L -> Note(stringResource(R.string.api_no_content))
        r.text == null -> Note(stringResource(R.string.api_binary))
        else -> {
            if (r.truncated) Note(stringResource(R.string.api_truncated))
            InputField(find, onFind, stringResource(R.string.api_find), singleLine = true, support = if (find.isEmpty()) null else stringResource(R.string.api_found, count))
        }
    }
}

@Composable
private fun CurlDialog(onClose: () -> Unit, onImport: (ApiRequest) -> Unit) {
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<ToolError?>(null) }
    AlertDialog(
        onClose,
        { Button({ val r = attempt { Curl.import(text) }; error = r.error; r.value?.let { onImport(it); onClose() } }, enabled = text.isNotBlank()) { Text(stringResource(R.string.api_import)) } },
        dismissButton = { TextButton(onClose) { Text(stringResource(R.string.cancel)) } },
        title = { Text(stringResource(R.string.api_import_curl)) },
        text = { InputField(text, { text = it; error = null }, stringResource(R.string.api_curl_command), minLines = 4, maxLines = 10, error = error) },
    )
}

@Composable
private fun SaveDialog(model: ApiModel, onClose: () -> Unit) {
    val draft = model.data.draft
    val collections = model.data.collections
    var name by remember { mutableStateOf(draft.name.ifEmpty { draft.url.substringAfter("://").substringBefore('?').take(60) }) }
    // Avval saqlangan so'rov o'z joyida yangilanadi
    var target by remember { mutableStateOf(collections.firstOrNull { c -> c.requests.any { it.id == draft.id } }?.id ?: collections.firstOrNull()?.id) }
    var fresh by remember { mutableStateOf("") }
    AlertDialog(
        onClose,
        {
            Button({
                val r = draft.copy(name = name.trim())
                model.update { d ->
                    val cleaned = d.collections.map { c -> if (c.id == target) c else c.copy(requests = c.requests.filter { it.id != r.id }) }
                    val list = if (target == null) cleaned + RequestCollection(name = fresh.trim(), requests = listOf(r))
                    else cleaned.map { c -> if (c.id != target) c else c.copy(requests = if (c.requests.any { it.id == r.id }) c.requests.map { if (it.id == r.id) r else it } else c.requests + r) }
                    d.copy(collections = list, draft = r)
                }
                onClose()
            }, enabled = name.isNotBlank() && (target != null || fresh.isNotBlank())) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClose) { Text(stringResource(R.string.cancel)) } },
        title = { Text(stringResource(R.string.api_save_request)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                InputField(name, { name = it }, stringResource(R.string.api_request_name), singleLine = true)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    collections.forEach { c -> Choice(target == c.id, c.name) { target = c.id } }
                    FilterChip(target == null, { target = null }, { Text(stringResource(R.string.add)) }, leadingIcon = { Icon(Icons.Rounded.Add, null) })
                }
                if (target == null) InputField(fresh, { fresh = it }, stringResource(R.string.api_collection_name), singleLine = true)
            }
        },
    )
}
