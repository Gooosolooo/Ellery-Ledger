package cn.local.jiyibi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import java.math.BigDecimal
import java.time.YearMonth

/** Compose 的唯一界面状态持有者；数据库、OCR 和文件操作仍由 Activity 调度。 */
internal class LedgerUiHost(private val actions: Actions) {
    interface Actions {
        fun onAction(action: String)
        fun onOpenEntry(entry: LedgerEntry)
        fun onPageChanged(page: Int)
        fun onFilterChanged(filter: LedgerFilter)
        fun onCategoryOperation(operation: String, source: String, target: String)
    }

    class DialogAction(val label: String, val action: Runnable, val primary: Boolean,
        val destructive: Boolean)

    internal data class Operation(val title: String, val message: String, val actions: List<DialogAction>)
    internal var entries by mutableStateOf<List<LedgerEntry>>(emptyList())
        private set
    internal var draftEntries by mutableStateOf<List<LedgerEntry>>(emptyList())
        private set
    internal var filteredResult by mutableStateOf(LedgerFilter("", null, "").apply(emptyList()))
        private set
    internal var monthlyExpense by mutableStateOf("0.00")
        private set
    internal var categoryCounts by mutableStateOf<Map<String, Int>>(emptyMap())
        private set
    internal var categories by mutableStateOf<List<String>>(emptyList())
        private set
    internal var page by mutableIntStateOf(0)
    internal var filter by mutableStateOf(LedgerFilter("", null, ""))
    internal var loading by mutableStateOf(true)
        private set
    internal var error by mutableStateOf<String?>(null)
        private set
    internal var busy by mutableStateOf(false)
        private set
    internal var editor by mutableStateOf<EditorState?>(null)
        private set
    internal var operation by mutableStateOf<Operation?>(null)
    internal var managerOpen by mutableStateOf(false)
    internal var categoryError by mutableStateOf<String?>(null)
    internal var categoryBusy by mutableStateOf(false)
    internal var categoryVersion by mutableIntStateOf(0)
        private set
    internal var backupDirectory by mutableStateOf("")
        private set
    internal var backupSuccess by mutableStateOf("")
        private set
    internal var backupRunning by mutableStateOf(false)
        private set

    fun attach(activity: ComponentActivity) {
        activity.setContent { LedgerApplication(this, actions) }
    }

    fun showLoading(selectedPage: Int, selectedFilter: LedgerFilter) {
        page = selectedPage.coerceIn(0, 3)
        filter = selectedFilter
        editor = null
        error = null
        loading = true
    }

    fun showHome(records: List<LedgerEntry>, names: List<String>) {
        entries = records.toList()
        categories = names.toList()
        if (filter.category != null && filter.category !in names) filter = filter.withCategory(null)
        draftEntries = entries.filter { it.status == LedgerEntry.DRAFT }
        categoryCounts = entries.groupingBy { it.category }.eachCount()
        val month = YearMonth.now().toString()
        monthlyExpense = entries.filter { it.status == LedgerEntry.CONFIRMED && it.date.startsWith(month) }
            .fold(BigDecimal.ZERO) { total, entry -> total + entry.amount.toBigDecimal() }.toPlainString()
        filteredResult = filter.apply(entries)
        loading = false
        error = null
    }

    fun showLoadError(message: String) {
        loading = false
        error = message
    }

    fun showEditor(entry: LedgerEntry, names: List<String>) {
        editor = EditorState(entry)
        categories = names.toList()
        loading = false
        busy = false
    }

    fun updateCategories(names: List<String>) { categories = names.toList() }
    internal fun changeFilter(value: LedgerFilter) {
        filter = value
        filteredResult = value.apply(entries)
        actions.onFilterChanged(value)
    }
    fun updateBusy(value: Boolean) { busy = value }
    fun updateBackup(directory: String, success: String, running: Boolean) {
        backupDirectory = directory
        backupSuccess = success
        backupRunning = running
    }

    fun writeEditorTo(entry: LedgerEntry) {
        editor?.takeIf { it.id == entry.id }?.writeTo(entry)
    }

    fun showOperation(title: String, message: String, choices: List<DialogAction>) {
        operation = Operation(title, message, choices)
    }

    fun categoryFinished(message: String?) {
        categoryBusy = false
        categoryError = message
        if (message == null) categoryVersion++
    }

    fun back(): Boolean {
        if (operation != null) { operation = null; return true }
        if (managerOpen && !categoryBusy) { managerOpen = false; return true }
        if (editor?.sourceOpen == true) { editor?.closeSource(); return true }
        if (editor != null && !busy) { actions.onAction("back"); return true }
        return false
    }

    fun saveEditor(state: Bundle) { editor?.save(state) }
    fun restoreEditor(state: Bundle) { editor?.restore(state) }
}

/** 保留未被替换的小数点。一次插入多个点时沿用原生输入框的规则，取最后一个。 */
private fun filterAmountEdit(previous: TextFieldValue, proposed: TextFieldValue): TextFieldValue {
    val text = proposed.text
    if (text == previous.text) return proposed
    val oldPoint = previous.text.indexOf('.')
    val lastPoint = text.lastIndexOf('.')
    val point = if (oldPoint >= 0 && oldPoint < previous.selection.min &&
        text.regionMatches(0, previous.text, 0, oldPoint + 1)
    ) oldPoint else lastPoint
    fun keep(index: Int) = text[index] in '0'..'9' || index == point
    if (text.indices.all(::keep)) return proposed

    val filtered = text.filterIndexed { index, _ -> keep(index) }
    fun offset(position: Int) = (0 until position).count(::keep)
    fun remap(range: TextRange) = TextRange(offset(range.start), offset(range.end))
    return TextFieldValue(filtered, remap(proposed.selection),
        proposed.composition?.let(::remap)?.takeUnless { it.collapsed })
}

/** 字段持有完整 TextFieldValue，保留光标、选区和输入法组合文本。 */
internal class EditorState(entry: LedgerEntry) {
    val id: String = entry.id
    val draft: Boolean = entry.status == LedgerEntry.DRAFT
    val source: String = entry.sourceText
    var date by mutableStateOf(TextFieldValue(entry.date))
    var shop by mutableStateOf(TextFieldValue(entry.shop))
    var product by mutableStateOf(TextFieldValue(entry.product))
    var amount by mutableStateOf(TextFieldValue(entry.amount))
    var note by mutableStateOf(TextFieldValue(entry.note))
    var category by mutableStateOf(entry.category)
    var sourceOpen by mutableStateOf(false)
    var keyboardRequested by mutableStateOf(false)
    var target by mutableStateOf("shop")
    var selectedSource by mutableStateOf("")
    private var gestureTarget = "shop"
    private var gestureOffset = 0

    fun value(field: String): TextFieldValue = when (field) {
        "date" -> date
        "shop" -> shop
        "product" -> product
        "amount" -> amount
        else -> note
    }

    fun change(field: String, value: TextFieldValue) {
        when (field) {
            "date" -> date = value
            "shop" -> shop = value
            "product" -> product = value
            "amount" -> amount = filterAmountEdit(amount, value)
            else -> note = value
        }
    }

    fun beginSelection() {
        gestureTarget = target
        gestureOffset = value(target).selection.end
    }

    fun insertSelection(selected: String) {
        if (selected.isEmpty()) return
        selectedSource = selected
        val previous = value(gestureTarget)
        val offset = gestureOffset.coerceIn(0, previous.text.length)
        val text = previous.text.substring(0, offset) + selected + previous.text.substring(offset)
        val proposed = TextFieldValue(text, TextRange(offset + selected.length))
        if (gestureTarget == "amount") {
            // 原文按手势开始时的光标插入，不替换选区。
            amount = filterAmountEdit(previous.copy(selection = TextRange(offset)), proposed)
        } else {
            change(gestureTarget, proposed)
        }
    }

    fun insertSymbol(symbol: String) {
        if (symbol.isEmpty()) return
        val field = value(target)
        val start = field.selection.min
        val updated = field.text.replaceRange(start, field.selection.max, symbol)
        change(target, TextFieldValue(updated, TextRange(start + symbol.length)))
    }

    fun backspace() {
        val field = value(target)
        val end = field.selection.max
        if (end == 0) return
        val start = if (field.selection.collapsed) {
            Character.offsetByCodePoints(field.text, end, -1)
        } else field.selection.min
        change(target, TextFieldValue(field.text.removeRange(start, end), TextRange(start)))
    }

    fun closeSource() { sourceOpen = false; keyboardRequested = false }

    fun writeTo(entry: LedgerEntry) {
        entry.date = date.text.trim()
        entry.shop = shop.text.trim()
        entry.product = product.text.trim()
        entry.amount = amount.text.trim()
        entry.note = note.text
        entry.category = category
    }

    fun save(state: Bundle) {
        state.putString("compose_editor_id", id)
        for (field in listOf("date", "shop", "product", "amount", "note")) {
            val value = value(field)
            state.putString("compose_$field", value.text)
            state.putInt("compose_${field}_start", value.selection.start)
            state.putInt("compose_${field}_end", value.selection.end)
        }
        state.putString("compose_category", category)
        state.putString("compose_target", target)
        state.putBoolean("compose_source", sourceOpen)
    }

    fun restore(state: Bundle) {
        if (state.getString("compose_editor_id") != id) return
        for (field in listOf("date", "shop", "product", "amount", "note")) {
            val text = state.getString("compose_$field") ?: continue
            val start = state.getInt("compose_${field}_start").coerceIn(0, text.length)
            val end = state.getInt("compose_${field}_end").coerceIn(0, text.length)
            change(field, TextFieldValue(text, TextRange(start, end)))
        }
        category = state.getString("compose_category", category)
        target = state.getString("compose_target", "shop")
        sourceOpen = state.getBoolean("compose_source")
    }
}
