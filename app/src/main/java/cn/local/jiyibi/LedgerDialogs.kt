@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package cn.local.jiyibi

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth
import java.time.DateTimeException

@Composable
internal fun CategoryPicker(title: String, categories: List<String>, selected: String?, allowAll: Boolean,
    onDismiss: () -> Unit, onSelected: (String?) -> Unit) {
    OperationSurface(title, onDismiss, actions = {
        LedgerButton("取消", onDismiss, Modifier.fillMaxWidth())
    }) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (allowAll) CategoryChip("", selected == null, { onSelected(null) }, label = "全部类别")
            categories.distinct().forEach { category ->
                CategoryChip(category, CategoryNames.same(category, selected), { onSelected(category) })
            }
        }
        if (categories.isEmpty()) SupportingText("暂无可选类别，请先在设置中新增类别。")
    }
}

@Composable
internal fun DateFilterDialog(initial: String, onDismiss: () -> Unit, onSelected: (String) -> Unit) {
    val now = LocalDate.now()
    var mode by rememberSaveable { mutableStateOf(if (initial.length == 10) "按日" else if (initial.isEmpty()) "全部" else "按月") }
    var year by rememberSaveable { mutableStateOf(initial.take(4).ifEmpty { now.year.toString() }) }
    var month by rememberSaveable { mutableStateOf(initial.drop(5).take(2).ifEmpty { now.monthValue.toString() }) }
    var day by rememberSaveable { mutableStateOf(initial.drop(8).take(2).ifEmpty { now.dayOfMonth.toString() }) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    OperationSurface("筛选日期", onDismiss, actions = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LedgerButton("取消", onDismiss, Modifier.weight(1f))
            LedgerButton("确定", {
                try {
                    val value = when (mode) {
                        "按月" -> YearMonth.of(year.toInt(), month.toInt()).toString()
                        "按日" -> LocalDate.of(year.toInt(), month.toInt(), day.toInt()).toString()
                        else -> ""
                    }
                    onSelected(value)
                } catch (_: IllegalArgumentException) { error = "请输入有效的年份、月份和日期" }
                catch (_: DateTimeException) { error = "请输入存在的日期" }
            }, Modifier.weight(1f), primary = true)
        }
    }) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("全部", "按月", "按日").forEach { label ->
                CategoryChip("", mode == label, { mode = label; error = null }, label = label)
            }
        }
        if (mode != "全部") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(year, { year = it; error = null }, Modifier.weight(1.5f),
                    label = { Text("年") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(month, { month = it; error = null }, Modifier.weight(1f),
                    label = { Text("月") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                if (mode == "按日") OutlinedTextField(day, { day = it; error = null }, Modifier.weight(1f),
                    label = { Text("日") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            }
            SupportingText(if (mode == "按月") "例如：2026 年 12 月" else "例如：2026 年 12 月 9 日")
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
internal fun CategoryManagerDialog(host: LedgerUiHost, actions: LedgerUiHost.Actions) {
    var stage by rememberSaveable { mutableStateOf("catalog") }
    var source by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var destination by rememberSaveable { mutableStateOf<String?>(null) }
    val counts = host.categoryCounts
    LaunchedEffect(host.categoryVersion) { stage = "catalog"; host.categoryError = null }
    fun submit(operation: String, target: String) {
        host.categoryBusy = true
        host.categoryError = null
        actions.onCategoryOperation(operation, source, target)
    }
    fun close() { if (!host.categoryBusy) { host.managerOpen = false; host.categoryError = null } }
    val title = when (stage) { "new" -> "新增类别"; "edit" -> "编辑类别";
        "delete" -> "删除类别：$source"; "migrate" -> "迁移类别：$source"; else -> "类别管理" }
    OperationSurface(title, ::close, dismissible = !host.categoryBusy, actions = {
        if (host.categoryBusy) SupportingText("正在保存，请稍候…")
        when (stage) {
            "catalog" -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LedgerButton("关闭", ::close, Modifier.weight(1f), enabled = !host.categoryBusy)
                LedgerButton("新增类别", { stage = "new"; name = "" }, Modifier.weight(1f), primary = true, enabled = !host.categoryBusy)
            }
            "new", "edit" -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LedgerButton("返回", { stage = "catalog"; host.categoryError = null }, Modifier.weight(1f), enabled = !host.categoryBusy)
                    LedgerButton("保存", { submit(if (stage == "new") "add" else "rename", name) }, Modifier.weight(1f),
                        primary = true, enabled = !host.categoryBusy && name.isNotBlank())
                }
                if (stage == "edit") LedgerButton("删除或迁移", { stage = "delete" }, Modifier.fillMaxWidth(),
                    destructive = true, enabled = !host.categoryBusy)
            }
            "delete" -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LedgerButton("取消", { stage = "edit" }, Modifier.weight(1f), enabled = !host.categoryBusy)
                    LedgerButton("确认并删除", { submit("delete", CategoryNames.UNCLASSIFIED) }, Modifier.weight(1f),
                        destructive = true, enabled = !host.categoryBusy)
                }
                LedgerButton("迁移到其他类别", { stage = "migrate"; destination = null }, Modifier.fillMaxWidth(),
                    primary = true, enabled = !host.categoryBusy)
            }
            "migrate" -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LedgerButton("返回", { stage = "delete" }, Modifier.weight(1f), enabled = !host.categoryBusy)
                LedgerButton("迁移并删除", { destination?.let { submit("delete", it) } }, Modifier.weight(1f),
                    primary = true, enabled = !host.categoryBusy && destination != null)
            }
        }
    }) {
        when (stage) {
            "catalog" -> {
                SupportingText("笔数包含已确认账目和草稿。点击类别可改名或迁移。")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    host.categories.forEach { category ->
                        CategoryChip(category, false, {
                            source = category; name = category; stage = "edit"; host.categoryError = null
                        }, label = "$category · ${counts[category] ?: 0} 笔",
                            enabled = category != CategoryNames.UNCLASSIFIED && !host.categoryBusy)
                    }
                }
                SupportingText("“未分类”为系统保留类别，不能改名或删除。")
            }
            "new", "edit" -> {
                OutlinedTextField(name, { name = it; host.categoryError = null }, Modifier.fillMaxWidth(),
                    label = { Text("类别名称") }, singleLine = true, enabled = !host.categoryBusy,
                    isError = host.categoryError != null)
                if (stage == "edit") SupportingText("保存后会同步更新该类别的全部账目。")
            }
            "delete" -> SupportingText("关联 ${counts[source] ?: 0} 笔账目。直接删除将保留账目并转为“未分类”；也可以迁移到其他已有类别。")
            "migrate" -> {
                SupportingText("选择一个已有类别。关联账目会迁移到该类别，随后删除原类别。")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    host.categories.filterNot { CategoryNames.same(it, source) }.forEach { category ->
                        CategoryChip(category, destination == category, { destination = category }, enabled = !host.categoryBusy)
                    }
                }
            }
        }
        host.categoryError?.let { Text(it, color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium) }
    }
}
