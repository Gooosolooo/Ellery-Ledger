package cn.local.jiyibi

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private val defaultSymbols = listOf("+", "△", "/")
private const val REPEAT_INTERVAL_MS = 100L

@Composable
internal fun SourceEditingKeys(target: String, insert: (String) -> Unit) {
    Row(Modifier.padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SourceEditingKey("空格", Modifier.weight(1f), target != "amount", { insert(" ") }) {
            val color = LocalContentColor.current
            Canvas(Modifier.size(48.dp).padding(bottom = 16.dp, top = 24.dp)) {
                val stroke = 2.dp.toPx()
                val bottom = size.height - stroke / 2
                val path = Path().apply {
                    moveTo(stroke / 2, 0f)
                    lineTo(stroke / 2, bottom)
                    lineTo(size.width - stroke / 2, bottom)
                    lineTo(size.width - stroke / 2, 0f)
                }
                drawPath(path, color, style = Stroke(width = stroke))
            }
        }
        SourceEditingKey("回车", Modifier.weight(1f), target == "product" || target == "note", { insert("\n") }) {
            val color = LocalContentColor.current
            Canvas(Modifier.size(32.dp, 24.dp)) {
                val path = Path().apply {
                    moveTo(30.dp.toPx(), 4.dp.toPx())
                    lineTo(30.dp.toPx(), 15.dp.toPx())
                    lineTo(2.dp.toPx(), 15.dp.toPx())
                    moveTo(8.dp.toPx(), 9.dp.toPx())
                    lineTo(2.dp.toPx(), 15.dp.toPx())
                    lineTo(8.dp.toPx(), 21.dp.toPx())
                }
                drawPath(path, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

@Composable
private fun SourceEditingKey(
    label: String, modifier: Modifier, enabled: Boolean, onClick: () -> Unit, icon: @Composable () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp).semantics { contentDescription = label },
        enabled = enabled,
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.filledTonalButtonColors(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp)
    ) { icon() }
}

@Composable
internal fun SourcePanelKeys(state: EditorState) {
    val context = LocalContext.current
    val preferences = remember(context) {
        context.getSharedPreferences("source_panel_keys", Context.MODE_PRIVATE)
    }
    val symbols = remember(preferences) {
        defaultSymbols.mapIndexed { index, fallback ->
            preferences.getString("symbol_$index", null)?.takeIf { it.isNotBlank() } ?: fallback
        }.toMutableStateList()
    }
    var editing by rememberSaveable(state.id) { mutableIntStateOf(-1) }
    SourceKeyColumn(symbols, state::insertSymbol, { editing = it }, state::backspace)
    if (editing in symbols.indices) {
        val index = editing
        var input by rememberSaveable(index) { mutableStateOf(symbols[index]) }
        AlertDialog(
            onDismissRequest = { editing = -1 },
            title = { Text("自定义符号") },
            text = {
                OutlinedTextField(value = input, onValueChange = { input = it },
                    singleLine = true, label = { Text("符号或短语") })
            },
            confirmButton = {
                TextButton(enabled = input.isNotBlank(), onClick = {
                    symbols[index] = input
                    preferences.edit().putString("symbol_$index", input).apply()
                    editing = -1
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { editing = -1 }) { Text("取消") } }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SourceKeyColumn(symbols: List<String>, insert: (String) -> Unit,
    customize: (Int) -> Unit, delete: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val keySize = 48.dp
    val gap = 6.dp
    val shape = RoundedCornerShape(12.dp)
    BoxWithConstraints(Modifier.width(keySize).fillMaxHeight(), contentAlignment = Alignment.Center) {
        val count = ((maxHeight - keySize) / (keySize + gap)).toInt().coerceIn(1, symbols.size)
        Column(verticalArrangement = Arrangement.spacedBy(gap),
            modifier = Modifier.verticalScroll(rememberScrollState(), reverseScrolling = true)) {
            symbols.take(count).forEachIndexed { index, symbol ->
                Surface(shape = shape, color = colors.surface, contentColor = colors.primary,
                    border = BorderStroke(1.dp, colors.outlineVariant)) {
                    Box(Modifier.size(keySize).combinedClickable(role = Role.Button,
                        onClick = { insert(symbol) }, onLongClickLabel = "自定义符号",
                        onLongClick = { customize(index) }), contentAlignment = Alignment.Center) {
                        Text(symbol, style = if (symbol.length > 1) MaterialTheme.typography.bodyMedium
                            else MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            BackspaceKey(delete)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BackspaceKey(delete: () -> Unit) {
    val interactions = remember { MutableInteractionSource() }
    var pressed by remember { mutableStateOf(false) }
    var repeating by remember { mutableStateOf(false) }
    val currentDelete by rememberUpdatedState(delete)
    LaunchedEffect(interactions) {
        interactions.interactions.collect { event ->
            when (event) {
                is PressInteraction.Press -> pressed = true
                is PressInteraction.Release, is PressInteraction.Cancel -> {
                    pressed = false
                    repeating = false
                }
            }
        }
    }
    LaunchedEffect(repeating) {
        while (repeating) {
            delay(REPEAT_INTERVAL_MS)
            if (repeating) currentDelete()
        }
    }
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer) {
        Box(Modifier.size(48.dp).semantics { contentDescription = "退格" }
            .combinedClickable(interactionSource = interactions, indication = androidx.compose.foundation.LocalIndication.current,
                role = Role.Button, onClick = delete, onLongClickLabel = "连续删除",
                onLongClick = {
                    delete()
                    repeating = pressed
                }), contentAlignment = Alignment.Center) {
            BackspaceIcon()
        }
    }
}

@Composable
private fun BackspaceIcon() {
    val tint = LocalContentColor.current
    Canvas(Modifier.size(24.dp)) {
        val unit = size.width / 24f
        val outline = Path().apply {
            moveTo(unit, 12 * unit)
            lineTo(8 * unit, 4 * unit)
            lineTo(23 * unit, 4 * unit)
            lineTo(23 * unit, 20 * unit)
            lineTo(8 * unit, 20 * unit)
            close()
        }
        drawPath(outline, tint, style = Stroke(1.8f * unit, join = StrokeJoin.Round))
        for (direction in listOf(-1, 1)) {
            drawLine(tint, Offset(12 * unit, (12 - direction * 3) * unit),
                Offset(18 * unit, (12 + direction * 3) * unit), 1.8f * unit, StrokeCap.Round)
        }
    }
}
