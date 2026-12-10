package cn.local.jiyibi

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview

/** 预览专用样本，不访问数据库、文件或识别服务。 */
private object PreviewActions : LedgerUiHost.Actions {
    override fun onAction(action: String) = Unit
    override fun onOpenEntry(entry: LedgerEntry) = Unit
    override fun onPageChanged(page: Int) = Unit
    override fun onFilterChanged(filter: LedgerFilter) = Unit
    override fun onCategoryOperation(operation: String, source: String, target: String) = Unit
}

private fun previewEntry(draft: Boolean = false) = LedgerEntry().apply {
    date = "2026-12-09"
    shop = "街角咖啡"
    product = "燕麦拿铁\n全麦三明治"
    amount = "38.50"
    category = "餐饮"
    note = "咖啡顺口，三明治分量合适。"
    sourceText = "街角咖啡\n商品：燕麦拿铁、全麦三明治\n实付金额 ¥38.50\n2026-12-09"
    status = if (draft) LedgerEntry.DRAFT else LedgerEntry.CONFIRMED
}

@Composable
private fun PreviewApplication(page: Int = 0, empty: Boolean = false,
    error: Boolean = false, editor: Boolean = false) {
    val host = remember {
        LedgerUiHost(PreviewActions).apply {
            showLoading(page, LedgerFilter("", null, ""))
            showHome(if (empty) emptyList() else listOf(previewEntry(), previewEntry(true)), CategoryNames.defaults())
            updateBackup("Documents / Ledger", "2026-12-09 10:30:00", false)
            if (error) showLoadError("暂时无法读取账目，请点击重试。")
            if (editor) showEditor(previewEntry(true), CategoryNames.defaults())
        }
    }
    LedgerApplication(host, PreviewActions)
}

@Preview(name = "总览 · 紫色", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun OverviewPreview() = PreviewApplication()

@Preview(name = "全部账目 · 蓝色", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun EntriesPreview() = PreviewApplication(page = 1)

@Preview(name = "待核对 · 绿色", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun DraftsPreview() = PreviewApplication(page = 2)

@Preview(name = "设置 · 灰色", showBackground = true, widthDp = 360, heightDp = 900)
@Composable
private fun SettingsPreview() = PreviewApplication(page = 3)

@Preview(name = "核对表单", showBackground = true, widthDp = 360, heightDp = 900)
@Composable
private fun EditorPreview() = PreviewApplication(editor = true)

@Preview(name = "空账目 · 窄屏大字体", showBackground = true, widthDp = 320, heightDp = 800, fontScale = 1.5f)
@Composable
private fun EmptyLargeFontPreview() = PreviewApplication(page = 2, empty = true)

@Preview(name = "可恢复错误", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun ErrorPreview() = PreviewApplication(error = true)

@Preview(name = "类别标签选择", showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun CategoryPickerPreview() {
    LedgerTheme { CategoryPicker("选择类别", CategoryNames.defaults(), "餐饮", false, {}, {}) }
}

@Preview(name = "删除操作弹窗 · 大字体", showBackground = true, widthDp = 320, heightDp = 640, fontScale = 1.5f)
@Composable
private fun OperationPreview() {
    LedgerTheme { OperationDialog(LedgerUiHost.Operation("确认删除？", "删除后仅能从你之前导出的备份恢复。",
        listOf(LedgerUiHost.DialogAction("取消", Runnable {}, false, false),
            LedgerUiHost.DialogAction("删除", Runnable {}, false, true))), {}) }
}
