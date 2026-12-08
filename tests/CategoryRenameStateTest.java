package cn.local.jiyibi;

import java.util.List;

/** 原位编辑的有效修改、提交失败及连续改名状态回归测试。 */
public final class CategoryRenameStateTest {
    private static int checks;

    private CategoryRenameStateTest() { }

    public static void main(String[] args) {
        List<String> categories = List.of("提升", "餐饮", "Food", "未分类");
        CategoryRenameState state = new CategoryRenameState("提升", categories);
        equal(false, state.canSave());
        state.setDraftName("  提升  ");
        equal(false, state.canSave());
        state.setDraftName("学习");
        equal(true, state.canSave());
        equal("提升", state.getSavedName());
        equal("学习", state.getDraftName());
        state.setDraftName("提升");
        equal(false, state.canSave());
        state.setDraftName(" 学习 ");
        equal("学习", state.beginSave());
        equal(true, state.isSaving());
        equal(false, state.canSave());
        equal("提升", state.getSavedName());
        state.setDraftName("不应覆盖提交内容");
        equal(" 学习 ", state.getDraftName());
        state.failSave(null);
        equal(false, state.isSaving());
        equal(true, state.canSave());
        equal("提升", state.getSavedName());
        equal("学习", state.beginSave());
        state.completeSave("学习");
        equal("学习", state.getSavedName());
        equal("学习", state.getDraftName());
        equal(false, state.canSave());
        equal(false, state.isSaving());
        // 连续改名可改回原名，不能被旧目录缓存错误地视为重名。
        state.setDraftName("提升");
        equal(true, state.canSave());
        for (String invalid : new String[]{"", "   ", "餐饮", "food", "未分类", "全部类别", "请选择类别", "学习\n类别"}) {
            state.setDraftName(invalid);
            equal(false, state.canSave());
            equal(false, state.validationError().isEmpty());
            equal("学习", state.getSavedName());
        }
        state.setDraftName("训练");
        equal(true, state.canSave());
        equal("训练", state.beginSave());
        state.failSave("已存在同名类别");
        equal(false, state.canSave());
        equal("已存在同名类别", state.validationError());
        equal("训练", state.getDraftName());
        state.setDraftName("成长");
        equal(true, state.canSave());
        equal("", state.validationError());
        equal(categories, List.of("提升", "餐饮", "Food", "未分类"));
        CategoryRenameState caseOnly = new CategoryRenameState("Food", categories);
        caseOnly.setDraftName("food");
        equal(true, caseOnly.canSave());
        caseOnly.setDraftName("Food");
        equal(false, caseOnly.canSave());
        checks++;
        try {
            caseOnly.beginSave();
            throw new AssertionError("Unchanged name must not submit");
        } catch (IllegalStateException expected) {
            // 保存门禁也适用于程序化触发，不只依赖按钮置灰。
        }
        System.out.println("PASS: " + checks + " inline category rename checks");
    }

    private static void equal(Object expected, Object actual) {
        checks++;
        if (!expected.equals(actual)) {
            throw new AssertionError("Expected " + expected + ", got " + actual);
        }
    }
}
