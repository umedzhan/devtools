package io.github.umedzhan.devtools.ui.api

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.umedzhan.devtools.R
import io.github.umedzhan.devtools.api.*
import io.github.umedzhan.devtools.ui.components.*
import java.text.DateFormat
import java.util.Date

private enum class Shelf(val label: Int) { COLLECTIONS(R.string.api_collections), HISTORY(R.string.api_history), ENVIRONMENTS(R.string.api_environments) }
private class Confirm(val text: String, val action: () -> Unit)

@Composable
fun LibraryScreen(model: ApiModel, onClose: () -> Unit) {
    var shelf by keep("shelf") { Shelf.COLLECTIONS }
    var editing by keep<String?>("editing") { null }
    var confirm by remember { mutableStateOf<Confirm?>(null) }
    val environment = model.data.environments.firstOrNull { it.id == editing }
    BackHandler(environment != null) { editing = null }
    fun open(r: ApiRequest) { model.open(r); onClose() }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(environment?.name?.ifEmpty { null } ?: stringResource(R.string.api_library), style = MaterialTheme.typography.titleLargeEmphasized) },
                navigationIcon = { IconAction(Icons.AutoMirrored.Rounded.ArrowBack, R.string.back) { if (environment != null) editing = null else onClose() } },
                contentPadding = TopAppBarDefaults.ContentPadding,
            )
        },
        contentWindowInsets = WindowInsets(0),
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize().imePadding(), Alignment.TopCenter) {
            LazyColumn(Modifier.widthIn(max = 840.dp).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                if (environment != null) {
                    fun set(e: Environment) = model.update { d -> d.copy(environments = d.environments.map { if (it.id == e.id) e else it }) }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            InputField(environment.name, { set(environment.copy(name = it)) }, stringResource(R.string.api_environment_name), singleLine = true)
                            Rows(environment.variables) { set(environment.copy(variables = it)) }
                            Note(stringResource(R.string.api_environment_hint))
                        }
                    }
                    return@LazyColumn
                }
                item("shelves") { Modes(Shelf.entries, shelf, { shelf = it }, Modifier.padding(bottom = 8.dp)) { stringResource(it.label) } }
                when (shelf) {
                    Shelf.COLLECTIONS -> {
                        if (model.data.collections.isEmpty()) item { EmptyState(Icons.Rounded.CollectionsBookmark, stringResource(R.string.api_no_collections), stringResource(R.string.api_no_collections_hint)) }
                        model.data.collections.forEach { c ->
                            item(c.id) {
                                val ask = stringResource(R.string.api_delete_ask, c.name)
                                Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    SectionTitle(c.name, Modifier.weight(1f))
                                    IconAction(Icons.Rounded.DeleteOutline, R.string.delete) { confirm = Confirm(ask) { model.update { d -> d.copy(collections = d.collections.filter { it.id != c.id }) } } }
                                }
                            }
                            itemsIndexed(c.requests, key = { _, r -> c.id + r.id }) { i, r ->
                                val title = r.name.ifEmpty { stringResource(R.string.api_untitled) }
                                val ask = stringResource(R.string.api_delete_ask, title)
                                SegmentedListItem(
                                    onClick = { open(r) }, shapes = ListItemDefaults.segmentedShapes(i, c.requests.size), colors = listColors(),
                                    overlineContent = { Text(r.method) }, supportingContent = { Text(r.url, maxLines = 2) },
                                    trailingContent = { IconAction(Icons.Rounded.DeleteOutline, R.string.delete) { confirm = Confirm(ask) { model.update { d -> d.copy(collections = d.collections.map { x -> if (x.id == c.id) x.copy(requests = x.requests.filter { it.id != r.id }) else x }) } } } },
                                ) { Text(title) }
                            }
                        }
                    }
                    Shelf.HISTORY -> {
                        val h = model.data.history
                        if (h.isEmpty()) item { EmptyState(Icons.Rounded.History, stringResource(R.string.api_no_history), stringResource(R.string.api_empty_hint)) }
                        else item("clear") {
                            val ask = stringResource(R.string.api_clear_history_ask)
                            TextButton({ confirm = Confirm(ask) { model.update { it.copy(history = emptyList()) } } }) { Text(stringResource(R.string.api_clear_history)) }
                        }
                        itemsIndexed(h, key = { _, x -> x.id }) { i, x ->
                            val fmt = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
                            SegmentedListItem(
                                // Yangi id: tarixdan ochilgan nusxa saqlangan so'rovni ustidan yozib yubormaydi
                                onClick = { open(x.request.copy(id = newId())) }, shapes = ListItemDefaults.segmentedShapes(i, h.size), colors = listColors(),
                                overlineContent = { Text("${x.request.method} · ${x.status ?: stringResource(R.string.api_no_response)}") }, supportingContent = { Text(fmt.format(Date(x.time))) },
                            ) { Text(x.request.url, maxLines = 2) }
                        }
                    }
                    Shelf.ENVIRONMENTS -> {
                        val list = model.data.environments
                        if (list.isEmpty()) item { EmptyState(Icons.Rounded.Tune, stringResource(R.string.api_no_environments), stringResource(R.string.api_environment_hint)) }
                        itemsIndexed(list, key = { _, e -> e.id }) { i, e ->
                            val active = e.id == model.data.activeEnvironment
                            val ask = stringResource(R.string.api_delete_ask, e.name)
                            SegmentedListItem(
                                selected = active, onClick = { model.update { it.copy(activeEnvironment = if (active) null else e.id) } }, shapes = ListItemDefaults.segmentedShapes(i, list.size), colors = listColors(),
                                leadingContent = { RadioButton(active, null) }, supportingContent = { Text(e.variables.joinToString(", ") { it.key }, maxLines = 2) },
                                trailingContent = {
                                    Row {
                                        IconAction(Icons.Rounded.Edit, R.string.api_edit) { editing = e.id }
                                        IconAction(Icons.Rounded.DeleteOutline, R.string.delete) { confirm = Confirm(ask) { model.update { d -> d.copy(environments = d.environments.filter { it.id != e.id }, activeEnvironment = d.activeEnvironment.takeIf { it != e.id }) } } }
                                    }
                                },
                            ) { Text(e.name.ifEmpty { stringResource(R.string.api_untitled) }) }
                        }
                        item("new") {
                            val name = stringResource(R.string.api_new_environment)
                            FilledTonalButton({
                                val e = Environment(name = name, variables = listOf(io.github.umedzhan.devtools.api.Pair()))
                                model.update { it.copy(environments = it.environments + e, activeEnvironment = it.activeEnvironment ?: e.id) }
                                editing = e.id
                            }, Modifier.padding(top = 12.dp)) { Icon(Icons.Rounded.Add, null); Text(name, Modifier.padding(start = 8.dp)) }
                        }
                    }
                }
            }
        }
    }
    confirm?.let { c ->
        AlertDialog(
            { confirm = null }, { TextButton({ c.action(); confirm = null }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text(stringResource(R.string.delete)) } },
            dismissButton = { TextButton({ confirm = null }) { Text(stringResource(R.string.cancel)) } }, text = { Text(c.text) },
        )
    }
}
