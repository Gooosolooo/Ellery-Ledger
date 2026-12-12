@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package cn.local.jiyibi

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.math.BigDecimal

@Composable
internal fun LedgerButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    primary: Boolean = false, destructive: Boolean = false, enabled: Boolean = true) {
    val colors = MaterialTheme.colorScheme
    val buttonColors = when {
        destructive -> ButtonDefaults.buttonColors(containerColor = colors.errorContainer,
            contentColor = colors.error)
        primary -> ButtonDefaults.buttonColors()
        else -> ButtonDefaults.filledTonalButtonColors()
    }
    Button(onClick = onClick, modifier = modifier.heightIn(min = 48.dp), enabled = enabled,
        shape = RoundedCornerShape(20.dp), colors = buttonColors,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        Text(label)
    }
}

@Composable
internal fun LedgerCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
internal fun SectionTitle(title: String, modifier: Modifier = Modifier) {
    Text(title, modifier, style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary)
}

@Composable
internal fun SupportingText(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** 静态信息标签不伪装成可点击控件。 */
@Composable
internal fun LedgerTag(label: String, colors: TagColors, modifier: Modifier = Modifier,
    border: BorderStroke? = null) {
    Surface(modifier, color = colors.background, contentColor = colors.content,
        shape = RoundedCornerShape(10.dp), border = border) {
        Text(label, Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
internal fun CategoryTagOption(name: String, selected: Boolean, onClick: () -> Unit,
    modifier: Modifier = Modifier, label: String = name, enabled: Boolean = true) {
    val colors = LedgerColors.category(name)
    val tagColors = if (enabled) colors else TagColors(
        MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
    Box(
        modifier
            .selectable(selected = selected, enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        LedgerTag(label, tagColors, border = if (selected) BorderStroke(2.dp, tagColors.content) else null)
    }
}

@Composable
internal fun CategoryChip(name: String, selected: Boolean, onClick: () -> Unit,
    modifier: Modifier = Modifier, label: String = name, enabled: Boolean = true) {
    val colors = LedgerColors.category(name)
    FilterChip(selected = selected, onClick = onClick, enabled = enabled,
        label = { Text(if (selected) "✓ $label" else label) },
        modifier = modifier.heightIn(min = 48.dp), shape = RoundedCornerShape(10.dp),
        colors = FilterChipDefaults.filterChipColors(containerColor = colors.background,
            labelColor = colors.content, selectedContainerColor = colors.background,
            selectedLabelColor = colors.content),
        border = BorderStroke(if (selected) 2.dp else 1.dp,
            if (selected) colors.content else colors.background))
}

@Composable
internal fun EntryCard(entry: LedgerEntry, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LedgerTag(entry.date.ifEmpty { "日期待补充" }, LedgerColors.date)
                    LedgerTag(entry.category.ifEmpty { "类别待选择" }, LedgerColors.category(entry.category))
                    if (entry.status == LedgerEntry.DRAFT) LedgerTag("待核对", LedgerColors.draft)
                }
                Text(formatAmount(entry.amount), Modifier.widthIn(max = 170.dp),
                    style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            }
            val product = entry.product.lineSequence().map(String::trim).filter(String::isNotEmpty).joinToString(" + ")
            val title = listOf(entry.shop.trim(), product).filter(String::isNotEmpty).joinToString(": ")
            Text(title.ifEmpty { "店铺／商品待补充" }, style = MaterialTheme.typography.titleSmall)
            if (entry.note.isNotBlank()) SupportingText("评价：${entry.note}")
        }
    }
}

internal fun formatAmount(value: String): String = try {
    if (value.isEmpty()) "金额待补充" else "¥ ${BigDecimal(value).setScale(2).toPlainString()}"
} catch (_: ArithmeticException) {
    "金额待核对"
} catch (_: NumberFormatException) {
    "金额待核对"
}

@Composable
internal fun EmptyPanel(title: String, message: String, modifier: Modifier = Modifier,
    retry: (() -> Unit)? = null) {
    LedgerCard(modifier) {
        SectionTitle(title)
        SupportingText(message)
        retry?.let { LedgerButton("重试", it, primary = true) }
    }
}

@Composable
internal fun LoadingPanel(modifier: Modifier = Modifier) {
    LedgerCard(modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
            SupportingText("正在读取账目…")
        }
    }
}

/** 统一弹窗容器：正文独立滚动，操作区始终可达。 */
@Composable
internal fun OperationSurface(title: String, onDismiss: () -> Unit,
    modifier: Modifier = Modifier, dismissible: Boolean = true,
    actions: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit) {
    val maximumHeight = LocalConfiguration.current.screenHeightDp.dp * 0.85f
    Dialog(onDismissRequest = { if (dismissible) onDismiss() },
        properties = DialogProperties(dismissOnBackPress = dismissible,
            dismissOnClickOutside = dismissible, usePlatformDefaultWidth = false)) {
        Surface(modifier.padding(24.dp).widthIn(max = 560.dp).fillMaxWidth().heightIn(max = maximumHeight),
            shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
                actions()
            }
        }
    }
}

@Composable
internal fun OperationDialog(operation: LedgerUiHost.Operation, onDismiss: () -> Unit) {
    OperationSurface(operation.title, onDismiss, actions = {
        for (row in operation.actions.chunked(2)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { action ->
                    LedgerButton(action.label, {
                        onDismiss()
                        action.action.run()
                    }, Modifier.weight(1f), primary = action.primary, destructive = action.destructive)
                }
            }
        }
    }) { SupportingText(operation.message) }
}
