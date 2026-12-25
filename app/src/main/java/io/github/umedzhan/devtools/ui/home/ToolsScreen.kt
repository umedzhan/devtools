package io.github.umedzhan.devtools.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.umedzhan.devtools.R
import io.github.umedzhan.devtools.Settings
import io.github.umedzhan.devtools.ui.components.*
import io.github.umedzhan.devtools.ui.tools.Group
import io.github.umedzhan.devtools.ui.tools.Tool
import io.github.umedzhan.devtools.ui.tools.tools

@Composable
fun ToolsScreen(settings: Settings, wide: Boolean) {
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    val open = tools.firstOrNull { it.id == openId }
    val list = rememberLazyListState()
    BackHandler(open != null) { openId = null }
    if (wide) Row(Modifier.fillMaxSize()) {
        Box(Modifier.width(380.dp)) { ToolList(settings, query, { query = it }, list, openId) { openId = it } }
        Box(Modifier.weight(1f).fillMaxHeight()) {
            if (open != null) ToolDetail(open, settings, null)
            else EmptyState(Icons.Rounded.Build, stringResource(R.string.pick_tool), stringResource(R.string.pick_tool_hint), Modifier.align(Alignment.Center))
        }
    } else if (open != null) ToolDetail(open, settings) { openId = null }
    else ToolList(settings, query, { query = it }, list, null) { openId = it }
}

@Composable
private fun ToolDetail(tool: Tool, settings: Settings, onBack: (() -> Unit)?) {
    val model = LocalAppModel.current
    val favorite = tool.id in settings.favorites
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(tool.title), style = MaterialTheme.typography.titleLargeEmphasized) },
                navigationIcon = { onBack?.let { IconAction(Icons.AutoMirrored.Rounded.ArrowBack, R.string.back, onClick = it) } },
                actions = { IconAction(if (favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder, if (favorite) R.string.remove_favorite else R.string.add_favorite) { model.toggleFavorite(tool.id) } },
                contentPadding = TopAppBarDefaults.ContentPadding,
            )
        },
        contentWindowInsets = WindowInsets(0),
    ) { pad ->
        Box(Modifier.padding(pad).consumeWindowInsets(pad)) {
            // key: boshqa toolga o'tganda aylantirish holati va hisoblar aralashmaydi
            key(tool.id) { CompositionLocalProvider(LocalToolId provides tool.id) { tool.content() } }
        }
    }
}

@Composable
private fun ToolList(settings: Settings, query: String, onQuery: (String) -> Unit, state: LazyListState, selected: String?, onOpen: (String) -> Unit) {
    val res = LocalResources.current
    val q = query.trim()
    val found = remember(q, res) { if (q.isEmpty()) tools else tools.filter { t -> listOf(res.getString(t.title), res.getString(t.description), t.keywords).any { it.contains(q, true) } } }
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding().imePadding(), state, PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        item("title") { Text(stringResource(R.string.app_name), Modifier.padding(top = 12.dp, bottom = 16.dp), style = MaterialTheme.typography.displaySmallEmphasized) }
        item("search") {
            TextField(
                query, onQuery, Modifier.fillMaxWidth(), placeholder = { Text(stringResource(R.string.search_tools)) }, singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = if (query.isEmpty()) null else ({ IconAction(Icons.Rounded.Clear, R.string.clear) { onQuery("") } }),
                shape = MaterialTheme.shapes.extraLarge, colors = fieldColors(),
            )
        }
        fun section(key: String, title: Int, items: List<Tool>) {
            if (items.isEmpty()) return
            item("h-$key") { SectionTitle(stringResource(title), Modifier.padding(start = 4.dp, top = 24.dp, bottom = 8.dp)) }
            itemsIndexed(items, key = { _, t -> "$key-${t.id}" }) { i, t ->
                SegmentedListItem(
                    selected = t.id == selected, onClick = { onOpen(t.id) }, shapes = ListItemDefaults.segmentedShapes(i, items.size),
                    leadingContent = { GroupIcon(t.group.badge, t.icon) }, supportingContent = { Text(stringResource(t.description)) }, colors = listColors(),
                ) { Text(stringResource(t.title), style = MaterialTheme.typography.titleMedium) }
            }
        }
        if (q.isEmpty()) section("fav", R.string.favorites, tools.filter { it.id in settings.favorites })
        Group.entries.forEach { g -> section(g.name, g.title, found.filter { it.group == g }) }
        if (found.isEmpty()) item("empty") { EmptyState(Icons.Rounded.SearchOff, stringResource(R.string.nothing_found), stringResource(R.string.nothing_found_hint)) }
    }
}
