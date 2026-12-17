package cn.local.jiyibi

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** 验证迁移最易回归的草稿边界和原文选区插入，不读写真实账目。 */
class ComposeEditorStateTest {
    @Test fun editsDoNotMutateBusinessEntryBeforeExplicitCopy() {
        val entry = entry()
        val editor = EditorState(entry)
        editor.shop = TextFieldValue("新店铺")
        editor.category = "提升"
        assertEquals("测试店", entry.shop)
        assertEquals("餐饮", entry.category)
        editor.writeTo(entry)
        assertEquals("新店铺", entry.shop)
        assertEquals("提升", entry.category)
        assertEquals(LedgerEntry.DRAFT, entry.status)
    }

    @Test fun sourceSelectionUsesGestureStartTargetAndCursor() {
        val editor = EditorState(entry())
        editor.shop = TextFieldValue("前后", TextRange(1))
        editor.target = "shop"
        editor.beginSelection()
        editor.target = "product"
        editor.insertSelection("选文")
        assertEquals("前选文后", editor.shop.text)
        assertEquals(TextRange(3), editor.shop.selection)
        assertEquals("商品", editor.product.text)
    }

    @Test fun emptySourceSelectionDoesNotInsert() {
        val editor = EditorState(entry())
        editor.beginSelection()
        editor.insertSelection("")
        assertEquals("测试店", editor.shop.text)
    }

    @Test fun confirmedEntryIsNotAutoConfirmedOrSavedByUiState() {
        val entry = entry().apply { status = LedgerEntry.CONFIRMED }
        val editor = EditorState(entry)
        assertFalse(editor.draft)
        editor.note = TextFieldValue("修改后的评价")
        assertEquals("原评价", entry.note)
        editor.writeTo(entry)
        assertEquals("修改后的评价", entry.note)
        assertEquals(LedgerEntry.CONFIRMED, entry.status)
    }

    @Test fun multilineProductAndReviewArePreserved() {
        val entry = entry()
        val editor = EditorState(entry)
        editor.product = TextFieldValue("商品A\n商品B")
        editor.note = TextFieldValue("第一行\n第二行")
        editor.writeTo(entry)
        assertEquals("商品A\n商品B", entry.product)
        assertEquals("第一行\n第二行", entry.note)
    }

    @Test fun pageOrderAndCategorySemanticColorsStayStable() {
        assertEquals(listOf("总览", "全部账目", "待核对", "设置"), LedgerPage.entries.map { it.title })
        assertNotEquals(LedgerColors.category("餐饮"), LedgerColors.category("交通"))
        assertEquals(LedgerColors.category("自定义"), LedgerColors.category("未分类"))
    }

    @Test fun amountFormattingPreservesDecimalsAndMissingState() {
        assertEquals("¥ 12.30", formatAmount("12.3"))
        assertEquals("金额待补充", formatAmount(""))
        assertEquals("金额待核对", formatAmount("12.345"))
    }

    @Test fun hostSummaryAndFiltersExcludeDraftSpending() {
        val actions = object : LedgerUiHost.Actions {
            override fun onAction(action: String) = Unit
            override fun onOpenEntry(entry: LedgerEntry) = Unit
            override fun onPageChanged(page: Int) = Unit
            override fun onFilterChanged(filter: LedgerFilter) = Unit
            override fun onCategoryOperation(operation: String, source: String, target: String) = Unit
        }
        val confirmed = entry().apply {
            id = "confirmed"; date = java.time.LocalDate.now().toString(); status = LedgerEntry.CONFIRMED
        }
        val draft = entry().apply { id = "draft"; amount = "999.00" }
        val host = LedgerUiHost(actions)
        host.showHome(listOf(confirmed, draft), listOf("餐饮", "交通"))
        assertEquals("12.30", host.monthlyExpense)
        assertEquals(listOf("confirmed"), host.filteredResult.entries.map { it.id })
        assertEquals(listOf("draft"), host.draftEntries.map { it.id })
        assertEquals(2, host.categoryCounts["餐饮"])
        host.changeFilter(LedgerFilter("", "交通", ""))
        assertEquals(0, host.filteredResult.entries.size)
        assertEquals(java.math.BigDecimal.ZERO, host.filteredResult.expense)
    }

    @Test fun spaceAndEnterInsertAtCursorWithoutOpeningKeyboard() {
        val editor = EditorState(entry()).apply {
            target = "product"
            sourceOpen = true
            product = TextFieldValue("甲乙", TextRange(1))
        }
        editor.insertSymbol(" ")
        editor.insertSymbol("\n")
        assertEquals("甲 \n乙", editor.product.text)
        assertEquals(TextRange(3), editor.product.selection)
        editor.target = "note"
        editor.note = TextFieldValue("好用", TextRange(1))
        editor.insertSymbol("\n")
        assertEquals("好\n用", editor.note.text)
        assertEquals(TextRange(2), editor.note.selection)
        assertFalse(editor.keyboardRequested)
    }

    @Test fun shortcutsFollowCursorWithoutChangingSourceSelection() {
        val editor = EditorState(entry()).apply {
            target = "product"
            sourceOpen = true
            product = TextFieldValue("甲乙", TextRange(1))
            selectedSource = "原文"
        }
        editor.insertSymbol("（）")
        assertEquals("甲（）乙", editor.product.text)
        assertEquals(TextRange(3), editor.product.selection)
        editor.backspace()
        editor.backspace()
        assertEquals("甲乙", editor.product.text)
        assertEquals(TextRange(1), editor.product.selection)
        assertEquals("原文", editor.selectedSource)
        assertEquals(true, editor.sourceOpen)
        assertFalse(editor.keyboardRequested)
    }

    @Test fun shortcutsHandleReverseSelectionEmojiAndStartOfField() {
        val editor = EditorState(entry())
        editor.shop = TextFieldValue("甲乙丙丁", TextRange(3, 1))
        editor.insertSymbol("🍵")
        assertEquals("甲🍵丁", editor.shop.text)
        editor.backspace()
        assertEquals("甲丁", editor.shop.text)
        editor.shop = editor.shop.copy(selection = TextRange(2, 0))
        editor.backspace()
        editor.backspace()
        assertEquals("", editor.shop.text)
        assertEquals(TextRange.Zero, editor.shop.selection)
        assertEquals("商品", editor.product.text)
    }

    @Test fun amountSourceFiltersTextButKeepsOriginalForCopy() {
        val editor = EditorState(entry().apply { amount = "" })
        editor.target = "amount"
        editor.beginSelection()
        editor.insertSelection("实付 ¥38.50 元")
        assertEquals("实付 ¥38.50 元", editor.selectedSource)
        assertEquals(TextFieldValue("38.50", TextRange(5)), editor.amount)
        editor.beginSelection()
        editor.insertSelection("元 ABC")
        assertEquals(TextFieldValue("38.50", TextRange(5)), editor.amount)
    }

    @Test fun amountKeepsExistingPointAndMovesCursorOnlyByInsertedDigits() {
        val editor = EditorState(entry())
        editor.target = "amount"
        editor.change("amount", editor.amount.copy(selection = TextRange(1)))
        editor.beginSelection()
        editor.insertSelection("¥ 4.5元")
        assertEquals(TextFieldValue("1452.30", TextRange(3)), editor.amount)
        editor.insertSymbol(".")
        editor.insertSymbol("元")
        assertEquals(TextFieldValue("1452.30", TextRange(3)), editor.amount)
    }

    @Test fun amountPasteReplacementAndDeletionFollowDecimalRules() {
        val editor = EditorState(entry())
        editor.change("amount", editor.amount.copy(selection = TextRange(5, 0)))
        editor.change("amount", TextFieldValue("A1.2.3元", TextRange(7)))
        assertEquals(TextFieldValue("12.3", TextRange(4)), editor.amount)
        editor.change("amount", TextFieldValue("12.3.", TextRange(5)))
        assertEquals(TextFieldValue("12.3", TextRange(4)), editor.amount)
        editor.change("amount", TextFieldValue(""))
        assertEquals("", editor.amount.text)
        editor.change("amount", TextFieldValue("0.1234", TextRange(6)))
        assertEquals("0.1234", editor.amount.text)
    }

    private fun entry() = LedgerEntry().apply {
        date = "2026-12-09"; shop = "测试店"; product = "商品"; amount = "12.30"
        category = "餐饮"; note = "原评价"
    }
}
