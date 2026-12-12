@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package cn.local.jiyibi

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeParseException

private enum class DatePart(val label: String) { YEAR("年"), MONTH("月"), DAY("日") }
private enum class DateScope(val label: String) { ALL("全部"), MONTH("按月"), DAY("按日") }

@Composable
internal fun LedgerDatePicker(initial: String, filter: Boolean, onDismiss: () -> Unit,
    onSelected: (String) -> Unit) {
    val today = remember { LocalDate.now() }
    val initialMonth = remember(initial) {
        try { if (initial.length == 7) YearMonth.parse(initial) else null }
        catch (_: DateTimeParseException) { null }
    }
    val startingDate = remember(initial) {
        try { LocalDate.parse(initial) }
        catch (_: DateTimeParseException) {
            initialMonth?.let { it.atDay(today.dayOfMonth.coerceAtMost(it.lengthOfMonth())) } ?: today
        }
    }
    var mode by rememberSaveable {
        mutableStateOf(if (filter && initialMonth != null) DateScope.MONTH else DateScope.DAY)
    }
    val minimumYear = minOf(startingDate.year, today.year - 100).coerceAtLeast(1)
    val maximumYear = maxOf(startingDate.year, today.year + 100)
    val year = rememberPagerState((startingDate.year - minimumYear).coerceAtLeast(0)) {
        maximumYear - minimumYear + 1
    }
    val month = rememberPagerState(startingDate.monthValue - 1) { 12 }
    val selectedMonth = YearMonth.of(year.currentPage + minimumYear, month.currentPage + 1)
    val day = rememberPagerState(startingDate.dayOfMonth - 1) { selectedMonth.lengthOfMonth() }
    val lastDay = selectedMonth.lengthOfMonth()
    LaunchedEffect(lastDay) {
        if (day.currentPage >= lastDay) day.scrollToPage(lastDay - 1)
    }
    var editing by rememberSaveable { mutableStateOf<DatePart?>(null) }
    var input by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(editing) {
        if (editing != null) {
            focus.requestFocus()
            keyboard?.show()
        }
    }

    fun edit(part: DatePart, value: Int) {
        val digits = value.toString()
        input = TextFieldValue(digits, TextRange(0, digits.length))
        error = null
        editing = part
    }

    fun validatedInput(part: DatePart): Int? {
        val range = when (part) {
            DatePart.YEAR -> minimumYear..maximumYear
            DatePart.MONTH -> 1..12
            DatePart.DAY -> 1..lastDay
        }
        val value = input.text.toIntOrNull()
        if (value != null && value in range) return value
        error = "请输入 ${range.first}–${range.last} 之间的数字"
        return null
    }

    fun confirm() {
        var chosenYear = selectedMonth.year
        var chosenMonth = selectedMonth.monthValue
        var chosenDay = (day.currentPage + 1).coerceAtMost(lastDay)
        when (editing) {
            DatePart.YEAR -> chosenYear = validatedInput(DatePart.YEAR) ?: return
            DatePart.MONTH -> chosenMonth = validatedInput(DatePart.MONTH) ?: return
            DatePart.DAY -> chosenDay = validatedInput(DatePart.DAY) ?: return
            null -> Unit
        }
        val result = YearMonth.of(chosenYear, chosenMonth)
        keyboard?.hide()
        onSelected(when (mode) {
            DateScope.ALL -> ""
            DateScope.MONTH -> result.toString()
            DateScope.DAY -> result.atDay(chosenDay.coerceAtMost(result.lengthOfMonth())).toString()
        })
    }

    OperationSurface(if (filter) "筛选日期" else "选择账单日期", onDismiss, actions = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LedgerButton("取消", onDismiss, Modifier.weight(1f))
            LedgerButton("确定", ::confirm, Modifier.weight(1f), primary = true)
        }
    }) {
        if (filter) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DateScope.entries.forEach { scope ->
                CategoryChip("", mode == scope, {
                    editing = null
                    error = null
                    mode = scope
                }, label = scope.label)
            }
        }
        if (mode != DateScope.ALL) {
            // 键盘出现时收起滚轮，给输入框和确认按钮留出空间。
            val part = editing
            if (part == null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DateWheel(DatePart.YEAR, year, minimumYear, Modifier.weight(1.25f), ::edit)
                    DateWheel(DatePart.MONTH, month, 1, Modifier.weight(1f), ::edit)
                    if (mode == DateScope.DAY) DateWheel(DatePart.DAY, day, 1, Modifier.weight(1f), ::edit)
                }
                SupportingText("上下滑动选择，点中央数字可手动输入。")
            } else {
                OutlinedTextField(input, { input = it; error = null }, Modifier.fillMaxWidth().focusRequester(focus),
                    label = { Text("输入${part.label}") }, singleLine = true, isError = error != null,
                    supportingText = error?.let { message -> { Text(message) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                LedgerButton("应用到滚轮", {
                    validatedInput(part)?.let { value ->
                        when (part) {
                            DatePart.YEAR -> year.requestScrollToPage(value - minimumYear)
                            DatePart.MONTH -> month.requestScrollToPage(value - 1)
                            DatePart.DAY -> day.requestScrollToPage(value - 1)
                        }
                        editing = null
                        keyboard?.hide()
                    }
                }, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun DateWheel(part: DatePart, pager: PagerState, first: Int, modifier: Modifier,
    onEdit: (DatePart, Int) -> Unit) {
    val slot = maxOf(48.dp, with(LocalDensity.current) { 24.sp.toDp() } + 12.dp)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(part.label, style = MaterialTheme.typography.labelLarge)
        VerticalPager(pager, Modifier.fillMaxWidth().height(slot * 3),
            contentPadding = PaddingValues(vertical = slot), pageSize = PageSize.Fixed(slot),
            flingBehavior = PagerDefaults.flingBehavior(pager, pagerSnapDistance = PagerSnapDistance.atMost(5))) { index ->
            val selectedPage = index == pager.currentPage
            val value = first + index
            val slotModifier = if (selectedPage) Modifier.background(MaterialTheme.colorScheme.primaryContainer,
                RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClickLabel = "手动输入${part.label}") {
                onEdit(part, value)
            } else Modifier
            Box(Modifier.fillMaxSize().then(slotModifier).semantics { selected = selectedPage },
                contentAlignment = Alignment.Center) {
                Text(value.toString(), style = MaterialTheme.typography.titleSmall,
                    color = if (selectedPage) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun LedgerDatePickerPreview() {
    LedgerTheme { LedgerDatePicker("2024-02-29", filter = true, onDismiss = {}, onSelected = {}) }
}
