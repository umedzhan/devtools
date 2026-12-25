@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.umedzhan.devtools.ui.components

import android.content.ClipData
import android.content.ClipDescription
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PersistableBundle
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.umedzhan.devtools.AppModel
import io.github.umedzhan.devtools.R
import io.github.umedzhan.devtools.core.ToolError
import io.github.umedzhan.devtools.ui.theme.Mono
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

val LocalAppModel = staticCompositionLocalOf<AppModel> { error("no model") }
val LocalToolId = compositionLocalOf { "" }

/** Joriy tool uchun xotiradagi holat. */
@Composable
fun <T> keep(key: String, init: () -> T): MutableState<T> {
    val id = LocalToolId.current
    val model = LocalAppModel.current
    return remember(id, key) { model.remembered("$id/$key", init) }
}

/** Kodda har belgi alohida ko'rinishi kerak: "!=" yoki "//" bitta belgiga aylanmasin. */
private const val NO_LIGATURES = "liga 0, calt 0"
val monoStyle: TextStyle @Composable get() = MaterialTheme.typography.bodyMedium.copy(fontFamily = Mono, fontFeatureSettings = NO_LIGATURES)

fun toast(context: Context, text: Int) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

/** Buferga katta matn sig'maydi (Binder chegarasi ~1 MB), shuning uchun oldindan tekshiriladi. */
private const val CLIP_LIMIT = 250_000

class Clip(private val context: Context, private val clipboard: androidx.compose.ui.platform.Clipboard, private val scope: CoroutineScope) {
    fun copy(text: String, secret: Boolean = false) {
        if (text.length > CLIP_LIMIT) return toast(context, R.string.too_big_to_copy)
        val data = ClipData.newPlainText("", text)
        if (secret) data.description.extras = PersistableBundle().apply { putBoolean(if (Build.VERSION.SDK_INT >= 33) ClipDescription.EXTRA_IS_SENSITIVE else "android.content.extra.IS_SENSITIVE", true) }
        scope.launch { clipboard.setClipEntry(ClipEntry(data)) }
        // Android 13+ buni o'zi ko'rsatadi
        if (Build.VERSION.SDK_INT < 33) toast(context, R.string.copied)
    }

    fun paste(onText: (String) -> Unit) {
        scope.launch { clipboard.getClipEntry()?.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()?.takeIf { it.isNotEmpty() }?.let(onText) }
    }

    fun share(text: String) {
        if (text.length > CLIP_LIMIT) return toast(context, R.string.too_big_to_copy)
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))
    }
}

@Composable
fun rememberClip(): Clip {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    return remember(context, clipboard) { Clip(context, clipboard, scope) }
}

@Composable
fun IconAction(icon: ImageVector, label: Int, enabled: Boolean = true, onClick: () -> Unit) =
    IconButton(onClick, enabled = enabled) { Icon(icon, stringResource(label)) }

@Composable
fun ToolPage(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().imePadding(), Alignment.TopCenter) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).widthIn(max = 840.dp).fillMaxWidth().padding(16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp), content = content,
        )
    }
}

/** Bir nechta rejimdan bittasi. Yorliqlar sig'masa keyingi qatorga o'tadi. */
@Composable
fun <T> Modes(options: List<T>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier, label: @Composable (T) -> String) {
    FlowRow(modifier, Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween), Arrangement.spacedBy(4.dp)) {
        options.forEachIndexed { i, o ->
            ToggleButton(
                checked = o == selected, onCheckedChange = { onSelect(o) },
                modifier = Modifier.semantics { role = Role.RadioButton },
                shapes = when {
                    options.size == 1 -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    i == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    i == options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
            ) { Text(label(o)) }
        }
    }
}

/** Tanlangan chip belgi bilan ham ajraladi, faqat rang bilan emas. */
@Composable
fun Choice(selected: Boolean, label: String, onClick: () -> Unit) =
    FilterChip(selected, onClick, { Text(label) }, leadingIcon = if (selected) ({ Icon(Icons.Rounded.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }) else null)

@Composable
fun InputField(
    value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier,
    error: ToolError? = null, minLines: Int = 4, maxLines: Int = 12, singleLine: Boolean = false, hint: String? = null, support: String? = null,
    keyboard: KeyboardType = KeyboardType.Text,
) {
    val clip = rememberClip()
    val message = error?.text() ?: support
    TextField(
        value, onChange, modifier.fillMaxWidth(),
        textStyle = monoStyle, label = { Text(label) }, placeholder = hint?.let { { Text(it, style = monoStyle) } },
        isError = error != null, supportingText = message?.let { { Text(it, if (error != null) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier) } },
        trailingIcon = {
            if (value.isEmpty()) IconAction(Icons.Rounded.ContentPaste, R.string.paste) { clip.paste(onChange) }
            else IconAction(Icons.Rounded.Clear, R.string.clear) { onChange("") }
        },
        singleLine = singleLine, minLines = if (singleLine) 1 else minLines, maxLines = if (singleLine) 1 else maxLines,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = keyboard),
        shape = fieldShape, colors = fieldColors(),
    )
}

@Composable
fun SecretField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, error: ToolError? = null) {
    var shown by remember { mutableStateOf(false) }
    TextField(
        value, onChange, modifier.fillMaxWidth(), textStyle = monoStyle, label = { Text(label) }, singleLine = true,
        isError = error != null, supportingText = error?.let { { Text(it.text(), Modifier.semantics { liveRegion = LiveRegionMode.Polite }) } },
        visualTransformation = if (shown) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = { IconAction(if (shown) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, if (shown) R.string.hide_password else R.string.show_password) { shown = !shown } },
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password),
        shape = fieldShape, colors = fieldColors(),
    )
}

val fieldShape: Shape @Composable get() = MaterialTheme.shapes.large

@Composable
fun fieldColors() = TextFieldDefaults.colors(
    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, disabledIndicatorColor = Color.Transparent, errorIndicatorColor = Color.Transparent,
    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest, unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    errorContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
)

private const val VIEW_LIMIT = 20_000

@Composable
fun Output(text: String, label: String = stringResource(R.string.result), secret: Boolean = false, annotated: AnnotatedString? = null, onSwap: (() -> Unit)? = null) {
    val clip = rememberClip()
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.secondaryContainer) {
        Column(Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleSmallEmphasized)
                onSwap?.let { IconAction(Icons.Rounded.SwapVert, R.string.swap, onClick = it) }
                IconAction(Icons.Rounded.Share, R.string.share) { clip.share(text) }
                IconAction(Icons.Rounded.ContentCopy, R.string.copy) { clip.copy(text, secret) }
            }
            SelectionContainer(Modifier.padding(end = 12.dp)) {
                if (annotated != null) Text(annotated, style = monoStyle) else Text(text.take(VIEW_LIMIT), style = monoStyle)
            }
            if (annotated == null && text.length > VIEW_LIMIT) Text(stringResource(R.string.view_shortened), Modifier.padding(top = 8.dp, end = 12.dp), style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Nom va qiymatlar ro'yxati; qatorni bosish qiymatdan nusxa oladi. */
@Composable
fun Facts(rows: List<Pair<String, String>>, mono: Boolean = true) {
    val clip = rememberClip()
    val copy = stringResource(R.string.copy)
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        rows.forEachIndexed { i, (name, value) ->
            SegmentedListItem(
                onClick = { clip.copy(value) }, shapes = ListItemDefaults.segmentedShapes(i, rows.size),
                overlineContent = { Text(name) }, trailingContent = { Icon(Icons.Rounded.ContentCopy, copy) },
                colors = listColors(),
            ) { Text(value, style = if (mono) MaterialTheme.typography.bodyLarge.copy(fontFamily = Mono, fontFeatureSettings = NO_LIGATURES) else MaterialTheme.typography.bodyLarge) }
        }
    }
}

@Composable
fun listColors() = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.semantics { heading() }, style = MaterialTheme.typography.titleMediumEmphasized, color = MaterialTheme.colorScheme.primary)

@Composable
fun Note(text: String, warning: Boolean = false) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (warning) Icon(Icons.Rounded.WarningAmber, null, tint = MaterialTheme.colorScheme.tertiary)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun ErrorCard(error: ToolError) {
    Surface(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.errorContainer) {
        Row(Modifier.padding(16.dp), Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Rounded.ErrorOutline, stringResource(R.string.error))
            Text(error.text(), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** Ekranning yagona asosiy amali. */
@Composable
fun PrimaryButton(text: String, icon: ImageVector, modifier: Modifier = Modifier, enabled: Boolean = true, busy: Boolean = false, onClick: () -> Unit) {
    val h = ButtonDefaults.MediumContainerHeight
    Button(
        onClick, ButtonDefaults.shapesFor(h), modifier.heightIn(min = h), enabled = enabled && !busy, contentPadding = ButtonDefaults.contentPaddingFor(h),
    ) {
        Box(Modifier.size(ButtonDefaults.iconSizeFor(h)), Alignment.Center) { if (busy) LoadingIndicator(color = MaterialTheme.colorScheme.primary) else Icon(icon, null) }
        Text(text, Modifier.padding(start = ButtonDefaults.iconSpacingFor(h)), style = ButtonDefaults.textStyleFor(h))
    }
}

enum class Badge { CRYPTO, ENCODE, TEXT, NET }

/** Guruh shakli va rangi: tool qaysi guruhdan ekani ro'yxatda ham, sarlavhada ham bir xil ko'rinadi. */
@Composable
fun GroupIcon(badge: Badge, icon: ImageVector) {
    val c = MaterialTheme.colorScheme
    val shape = when (badge) {
        Badge.CRYPTO -> MaterialShapes.Cookie7Sided
        Badge.ENCODE -> MaterialShapes.Clover4Leaf
        Badge.TEXT -> MaterialShapes.Slanted
        Badge.NET -> MaterialShapes.Sunny
    }.toShape()
    val (bg, fg) = when (badge) {
        Badge.CRYPTO -> c.primary to c.onPrimary
        Badge.ENCODE -> c.tertiary to c.onTertiary
        Badge.TEXT -> c.secondary to c.onSecondary
        Badge.NET -> c.primaryContainer to c.onPrimaryContainer
    }
    Box(Modifier.size(44.dp).background(bg, shape), Alignment.Center) { Icon(icon, null, Modifier.size(22.dp), tint = fg) }
}

@Composable
fun Waiting(text: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(32.dp).semantics(true) { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        LoadingIndicator(Modifier.size(72.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, hint: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(32.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
        Box(Modifier.size(88.dp).background(MaterialTheme.colorScheme.secondaryContainer, MaterialShapes.Cookie9Sided.toShape()), Alignment.Center) {
            Icon(icon, null, Modifier.size(36.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        Text(title, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLargeEmphasized, textAlign = TextAlign.Center)
        Text(hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}
