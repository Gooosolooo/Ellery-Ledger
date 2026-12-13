@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class)

package cn.local.jiyibi

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.ViewOutlineProvider
import android.widget.ScrollView
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import kotlinx.coroutines.awaitCancellation
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
internal fun LedgerApplication(host: LedgerUiHost, actions: LedgerUiHost.Actions) {
    val editor = host.editor
    val page = if (editor == null) LedgerPage.at(host.page) else LedgerPage.ENTRIES
    LedgerTheme(page) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (editor != null) {
                        IconButton(onClick = { actions.onAction("back") }, enabled = !host.busy) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回账目列表")
                        }
                    }
                    Text(if (editor == null) "Ellery Ledger" else if (editor.draft) "核对这笔账" else "编辑账目",
                        Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary)
                    if (editor == null) LedgerButton("教程", { actions.onAction("guide") })
                }
                if (editor == null) HomePager(host, actions, Modifier.weight(1f))
                else EditorScreen(editor, host.categories, host.busy, actions::onAction, Modifier.weight(1f))
            }
        }
        if (host.managerOpen) CategoryManagerDialog(host, actions)
        host.operation?.let { OperationDialog(it) { host.operation = null } }
        BackHandler(enabled = editor != null || host.managerOpen || host.operation != null) {
            if (!host.busy && !host.categoryBusy) host.back()
        }
    }
}

@Composable
private fun HomePager(host: LedgerUiHost, actions: LedgerUiHost.Actions, modifier: Modifier = Modifier) {
    val pager = rememberPagerState(initialPage = host.page, pageCount = { LedgerPage.entries.size })
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(pager) {
        snapshotFlow { pager.currentPage }.distinctUntilChanged().collect { index ->
            host.page = index
            actions.onPageChanged(index)
            keyboard?.hide()
        }
    }
    LaunchedEffect(host.page) {
        if (pager.currentPage != host.page) pager.scrollToPage(host.page)
    }
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LedgerPage.entries.forEachIndexed { index, page ->
                LedgerTheme(page) {
                    Surface(Modifier.weight(1f), shape = RoundedCornerShape(20.dp),
                        color = if (pager.currentPage == index) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.primaryContainer) {
                        Tab(selected = pager.currentPage == index,
                            onClick = { scope.launch { pager.animateScrollToPage(index) } },
                            modifier = Modifier.heightIn(min = 48.dp),
                            selectedContentColor = MaterialTheme.colorScheme.onPrimary,
                            unselectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
                            Text(page.title, Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
                                style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
        HorizontalPager(pager, Modifier.weight(1f), verticalAlignment = Alignment.Top,
            beyondViewportPageCount = 1, key = { LedgerPage.at(it).name }) { index ->
            LedgerTheme(LedgerPage.at(index)) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    when {
                        host.loading -> LoadingPanel(Modifier.padding(16.dp))
                        host.error != null -> EmptyPanel("账目暂时无法读取", host.error.orEmpty(),
                            Modifier.padding(16.dp), retry = { actions.onAction("reload") })
                        index == 0 -> OverviewScreen(host, actions, Modifier.fillMaxSize())
                        index == 1 -> EntriesScreen(host, actions, Modifier.fillMaxSize())
                        index == 2 -> DraftsScreen(host.draftEntries, actions, Modifier.fillMaxSize())
                        else -> SettingsScreen(host, actions, Modifier.fillMaxSize())
                    }
                }
            }
        }
    }
}

private val ledgerCardSpacing = 12.dp
private val ledgerSectionSpacing = 16.dp

/** 列表统一使用卡片间距，仅在非账单区块后补足区块间距。 */
private fun LazyListScope.ledgerSection(key: String, content: @Composable () -> Unit) {
    item(key) {
        Box(Modifier.padding(bottom = ledgerSectionSpacing - ledgerCardSpacing)) {
            content()
        }
    }
}

@Composable
private fun OverviewScreen(host: LedgerUiHost, actions: LedgerUiHost.Actions,
    modifier: Modifier = Modifier) {
    val month = YearMonth.now()
    val drafts = host.draftEntries.size
    val recent = host.entries.take(5)
    LazyColumn(modifier, state = rememberLazyListState(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(ledgerCardSpacing)) {
        ledgerSection("summary") {
            LedgerCard {
                SupportingText("${month.monthValue} 月支出")
                Text(formatAmount(host.monthlyExpense), style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary)
                SupportingText("待核对 $drafts 笔 · 确认后计入支出")
            }
        }
        ledgerSection("capture") {
            LedgerCard {
                SectionTitle("图片记账")
                SupportingText("识别后核对，确认再入账。")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LedgerButton("从相册选择", { actions.onAction("pick_image") }, Modifier.weight(1f), primary = true)
                    LedgerButton("粘贴图片", { actions.onAction("paste_image") }, Modifier.weight(1f))
                }
                LedgerButton("手工记账", { actions.onAction("manual") }, Modifier.fillMaxWidth())
            }
        }
        ledgerSection("recent_title") { SectionTitle("最近账目") }
        if (recent.isEmpty()) item("empty") {
            EmptyPanel("从第一笔开始", "选择支付截图，或手工记录一笔支出。")
        }
        items(recent, key = { it.id }) { EntryCard(it, { actions.onOpenEntry(it) }) }
    }
}

@Composable
private fun DraftsScreen(entries: List<LedgerEntry>, actions: LedgerUiHost.Actions,
    modifier: Modifier = Modifier) {
    val drafts = entries
    LazyColumn(modifier, state = rememberLazyListState(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(ledgerCardSpacing)) {
        ledgerSection("heading") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionTitle("待核对账目 · ${drafts.size} 笔")
                SupportingText("核对识别结果，补充商品与评价，确认后入账。")
            }
        }
        if (drafts.isEmpty()) item("empty") {
            EmptyPanel("暂时没有待核对账目", "新识别的账单会先保存到这里。")
        }
        items(drafts, key = { it.id }) { EntryCard(it, { actions.onOpenEntry(it) }) }
    }
}

@Composable
private fun EntriesScreen(host: LedgerUiHost, actions: LedgerUiHost.Actions,
    modifier: Modifier = Modifier) {
    val result = host.filteredResult
    val order = host.filter.sortOrder
    var categoryPicker by rememberSaveable { mutableStateOf(false) }
    var datePicker by rememberSaveable { mutableStateOf(false) }
    fun change(filter: LedgerFilter) { host.changeFilter(filter) }
    LazyColumn(modifier, state = rememberLazyListState(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(ledgerCardSpacing)) {
        ledgerSection("filters") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionTitle("全部账目")
                OutlinedTextField(host.filter.keyword, { change(host.filter.withKeyword(it)) },
                    Modifier.fillMaxWidth(), label = { Text("搜索店铺、商品或评价") },
                    singleLine = true, shape = RoundedCornerShape(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectorField("日期", host.filter.datePrefix.ifEmpty { "全部日期" },
                        { datePicker = true }, Modifier.weight(1f), expanded = datePicker,
                        compact = true, tonal = true)
                    LedgerButton("日期 ${sortIndicator(order.isDateSort, order.isAscending)}",
                        { change(host.filter.toggleDateSort()) }, primary = order.isDateSort)
                }
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val category = host.filter.category
                    SelectorField("类别", category ?: "全部类别", { categoryPicker = true },
                        Modifier.weight(1f), category = category.orEmpty(),
                        expanded = categoryPicker, compact = true)
                    LedgerButton("重置", { change(LedgerFilter("", null, "")) })
                }
            }
        }
        ledgerSection("total") {
            LedgerCard {
                SupportingText("筛选结果 · ${result.entries.size} 笔")
                Text(formatAmount(result.expense.toPlainString()), style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary)
                SupportingText("仅已确认账目计入支出，草稿不计入。")
            }
        }
        ledgerSection("details") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionTitle("账目明细", Modifier.weight(1f))
                LedgerButton("价格 ${sortIndicator(!order.isDateSort, order.isAscending)}",
                    { change(host.filter.togglePriceSort()) }, primary = !order.isDateSort)
            }
        }
        if (result.entries.isEmpty()) item("empty") {
            EmptyPanel("没有符合条件的账目", "试试更换日期、类别或关键词。")
        }
        items(result.entries, key = { it.id }) { EntryCard(it, { actions.onOpenEntry(it) }) }
    }
    if (categoryPicker) CategoryPicker("按类别筛选", host.categories, host.filter.category,
        allowAll = true, onDismiss = { categoryPicker = false }) {
        change(host.filter.withCategory(it)); categoryPicker = false
    }
    if (datePicker) LedgerDatePicker(host.filter.datePrefix, filter = true, onDismiss = { datePicker = false }) {
        change(host.filter.withDatePrefix(it)); datePicker = false
    }
}

private fun sortIndicator(active: Boolean, ascending: Boolean): String = when {
    !active -> "↕"
    ascending -> "升序 ↑"
    else -> "降序 ↓"
}

/** 选择器始终保留与输入框一致的边框和尾部展开提示。 */
@Composable
internal fun SelectorField(label: String, value: String, onClick: () -> Unit,
    modifier: Modifier = Modifier, category: String? = null, enabled: Boolean = true, expanded: Boolean = false,
    compact: Boolean = false, tonal: Boolean = false) {
    Surface(onClick = onClick, enabled = enabled, modifier = modifier.fillMaxWidth().heightIn(min = if (compact) 48.dp else 64.dp).semantics {
        role = Role.Button
        if (compact) contentDescription = "$label：$value"
        stateDescription = if (expanded) "已展开" else "已收起"
    },
        shape = if (tonal) RoundedCornerShape(20.dp) else RoundedCornerShape(12.dp),
        color = if (tonal) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = if (tonal) null else androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = if (compact) 6.dp else 10.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!compact) Text(label, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (category != null && (compact || category.isNotEmpty())) LedgerTag(value, LedgerColors.category(category))
                else Text(value, style = MaterialTheme.typography.bodyLarge)
            }
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null)
        }
    }
}

@Composable
private fun SettingsScreen(host: LedgerUiHost, actions: LedgerUiHost.Actions, modifier: Modifier = Modifier) {
    LazyColumn(modifier, state = rememberLazyListState(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item("categories") {
            LedgerCard {
                SectionTitle("类别")
                SupportingText("管理分类名称，或将账目迁移到其他类别。")
                LedgerButton("类别管理", { host.managerOpen = true }, Modifier.fillMaxWidth())
            }
        }
        item("permissions") {
            LedgerCard {
                SectionTitle("识别与权限")
                LedgerButton("页面识别权限与使用教程", { actions.onAction("guide") }, Modifier.fillMaxWidth())
                LedgerButton("最近一次识别诊断", { actions.onAction("diagnostics") }, Modifier.fillMaxWidth())
                LedgerButton("添加快捷面板按钮", { actions.onAction("add_tile") }, Modifier.fillMaxWidth())
            }
        }
        item("backup") {
            LedgerCard {
                SectionTitle("备份与恢复")
                SupportingText("备份目录：${host.backupDirectory}")
                SupportingText("最近成功备份：${host.backupSuccess}")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LedgerButton("设置目录", { actions.onAction("backup_directory") }, Modifier.weight(1f), enabled = !host.backupRunning)
                    LedgerButton(if (host.backupRunning) "正在备份…" else "立即备份", { actions.onAction("backup_now") },
                        Modifier.weight(1f), primary = true, enabled = !host.backupRunning)
                }
                SupportingText("每次备份新建文件；完整备份保留草稿、类别及识别原文。")
                LedgerButton("导出完整备份", { actions.onAction("export_backup") }, Modifier.fillMaxWidth())
                LedgerButton("恢复完整备份", { actions.onAction("import_backup") }, Modifier.fillMaxWidth())
            }
        }
        item("excel") {
            LedgerCard {
                SectionTitle("Excel 明细")
                SupportingText("Excel 用于查看和导入旧账，完整迁移请使用备份。")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LedgerButton("导入明细", { actions.onAction("import_excel") }, Modifier.weight(1f))
                    LedgerButton("导出明细", { actions.onAction("export_excel") }, Modifier.weight(1f))
                }
            }
        }
        item("data") {
            LedgerCard {
                SectionTitle("数据管理")
                SupportingText("清空只影响已确认账单，待核对草稿会保留。")
                LedgerButton("清空已确认账单", { actions.onAction("clear_confirmed") },
                    Modifier.fillMaxWidth(), destructive = true)
            }
        }
        item("footer") { SupportingText("Ellery Ledger · 本地识别版") }
    }
}

@Composable
private fun EditorScreen(state: EditorState, categories: List<String>, busy: Boolean,
    onAction: (String) -> Unit, modifier: Modifier = Modifier) {
    var categoryPicker by rememberSaveable(state.id) { mutableStateOf(false) }
    var datePicker by rememberSaveable(state.id) { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val requests = remember(state.id) { listOf("shop", "product", "amount", "note")
        .associateWith { FocusRequester() } }
    LaunchedEffect(state.sourceOpen, state.keyboardRequested) {
        if (state.sourceOpen && !state.keyboardRequested) keyboard?.hide()
        else if (state.keyboardRequested) { requests[state.target]?.requestFocus(); keyboard?.show() }
    }
    BoxWithConstraints(modifier) {
        val panelHeight = (maxHeight * if (state.keyboardRequested) 0.65f else 0.42f).coerceAtMost(380.dp)
        Column(Modifier.fillMaxSize()) {
            LazyColumn(Modifier.weight(1f), state = rememberLazyListState(), contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                item("hint") { SupportingText("核对识别结果，补充商品和你的使用评价。") }
                item("form") {
                    LedgerCard {
                        SelectorField("日期", state.date.text.ifEmpty { "请选择日期" },
                            { datePicker = true }, enabled = !busy, expanded = datePicker)
                        listOf("shop" to "店铺／品牌",
                            "product" to "商品名称（多件可逐行填写）", "amount" to "实付金额（元）").forEach { (key, label) ->
                            EditorField(key, label, state, requests.getValue(key), busy)
                        }
                        SelectorField("类别", state.category.ifEmpty { "请选择类别" }, { categoryPicker = true },
                            category = state.category, enabled = !busy, expanded = categoryPicker)
                        EditorField("note", "备注／评价（选填）", state, requests.getValue("note"), busy)
                    }
                }
                item("actions") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (state.source.isNotEmpty()) LedgerButton("查看本地识别原文", {
                            state.sourceOpen = true; state.keyboardRequested = false
                        }, Modifier.fillMaxWidth(), enabled = !busy)
                        LedgerButton(if (busy) "正在保存…" else "确认并保存账目", { onAction("save_entry") },
                            Modifier.fillMaxWidth(), primary = true, enabled = !busy)
                        LedgerButton(if (state.draft) "保存草稿并返回" else "返回（不保存修改）", { onAction("back") },
                            Modifier.fillMaxWidth(), enabled = !busy)
                        LedgerButton(if (state.draft) "丢弃这笔草稿" else "删除这笔账目", { onAction("delete_entry") },
                            Modifier.fillMaxWidth(), destructive = true, enabled = !busy)
                    }
                }
            }
            if (state.sourceOpen) SourcePanel(state, Modifier.fillMaxWidth().height(panelHeight))
        }
    }
    if (categoryPicker) CategoryPicker("选择类别", categories, state.category, false,
        { categoryPicker = false }) { state.category = it.orEmpty(); categoryPicker = false }
    if (datePicker) LedgerDatePicker(state.date.text, filter = false, onDismiss = { datePicker = false }) {
        state.date = TextFieldValue(it)
        datePicker = false
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun EditorField(key: String, label: String, state: EditorState, requester: FocusRequester,
    busy: Boolean, modifier: Modifier = Modifier) {
    val suppressKeyboard = state.sourceOpen && !state.keyboardRequested
    // 原文插入时只拦截输入法会话，保留输入框的原生光标和点按定位。
    InterceptPlatformTextInput(interceptor = { request, nextHandler ->
        if (suppressKeyboard) awaitCancellation()
        else nextHandler.startInputMethod(request)
    }) {
        OutlinedTextField(value = state.value(key), onValueChange = { state.change(key, it) },
            modifier = modifier.fillMaxWidth().focusRequester(requester).onFocusChanged {
                if (it.isFocused) state.target = key
            }, enabled = !busy, label = { Text(label) }, shape = RoundedCornerShape(12.dp),
            singleLine = key !in listOf("product", "note"), minLines = if (key in listOf("product", "note")) 2 else 1,
            keyboardOptions = KeyboardOptions(keyboardType = if (key == "amount") KeyboardType.Decimal else KeyboardType.Text))
    }
}

@Composable
private fun SourcePanel(state: EditorState, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val threshold = with(LocalDensity.current) { 56.dp.toPx() }
    val keyboard = LocalSoftwareKeyboardController.current
    fun copy(value: String) {
        if (value.isEmpty()) Toast.makeText(context, "请先拖选原文", Toast.LENGTH_SHORT).show()
        else (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
            .setPrimaryClip(ClipData.newPlainText("识别原文", value))
    }
    Surface(modifier, color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        tonalElevation = 2.dp, shadowElevation = 4.dp) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            Box(Modifier.fillMaxWidth().height(24.dp).pointerInput(state.id) {
                var distance = 0f
                detectVerticalDragGestures(onDragStart = { distance = 0f },
                    onDragEnd = { if (distance > threshold) state.closeSource() },
                    onVerticalDrag = { change, amount -> change.consume(); distance += amount })
            }, contentAlignment = Alignment.Center) {
                Box(Modifier.size(36.dp, 4.dp).background(MaterialTheme.colorScheme.outline, RoundedCornerShape(2.dp)))
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("本地识别原文", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                IconToggleButton(checked = state.keyboardRequested, onCheckedChange = { state.keyboardRequested = it }) {
                    Icon(painterResource(R.drawable.ic_keyboard),
                        contentDescription = if (state.keyboardRequested) "隐藏键盘" else "显示键盘")
                }
                LedgerButton("收起", { state.closeSource(); keyboard?.hide() })
            }
            val label = when (state.target) { "date" -> "日期"; "shop" -> "店铺／品牌";
                "product" -> "商品"; "amount" -> "金额"; else -> "评价" }
            Row(Modifier.weight(1f).fillMaxWidth().padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("填入：$label · 按住原文拖选，松手插入光标处", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    AndroidView(factory = { viewContext ->
                        ScrollView(viewContext).apply {
                            // 嵌入的原生滚动区按自身边界裁剪，避免覆盖标题和复制按钮。
                            outlineProvider = ViewOutlineProvider.BOUNDS
                            clipToOutline = true
                            addView(SourceSelectionView(viewContext, state.source, object : SourceSelectionView.Listener {
                                override fun onSelectionStarted() { state.beginSelection() }
                                override fun onSelectionFinished(selected: String) { state.insertSelection(selected) }
                            }))
                        }
                    }, modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds())
                }
                SourcePanelKeys(state)
            }
            Row(Modifier.padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LedgerButton("复制选中", { copy(state.selectedSource) }, Modifier.weight(1f))
                SourceSpaceKey({ state.insertSymbol(" ") }, Modifier.weight(1f), enabled = state.target != "amount")
            }
        }
    }
}
