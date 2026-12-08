package cn.local.jiyibi;

/** 类别名称验证与系统兜底规则；不依赖 Android。 */
public final class CategoryRulesTest {
    private static int checks;

    private CategoryRulesTest() { }

    public static void main(String[] args) {
        equal("咖啡", CategoryNames.requireEditableName("  咖啡  "));
        equal("Food & drink", CategoryNames.requireEditableName("Food & drink"));
        equal("出行: 打车", CategoryNames.requireEditableName("出行: 打车"));
        equal("商店'品牌", CategoryNames.requireEditableName("商店'品牌"));
        equal("", CategoryNames.normalize(null));
        equal("", CategoryNames.normalize(" \t "));
        equal("未分类", CategoryNames.UNCLASSIFIED);
        equal(true, CategoryNames.defaults().contains(CategoryNames.UNCLASSIFIED));
        equal(10, CategoryNames.defaults().size());
        equal(10L, CategoryNames.defaults().stream().distinct().count());
        equal(true, CategoryNames.same("Food", "food"));
        equal(false, CategoryNames.same("Ä", "ä"));
        equal(false, CategoryNames.same("", null));
        equal("food餐饮Ä", CategoryNames.comparisonKey(" Food餐饮Ä "));
        equal("全部类别", CategoryNames.requireSourceName("全部类别"));
        equal("旧类别\n名称", CategoryNames.requireSourceName("旧类别\n名称"));
        checks++;
        try {
            CategoryNames.requireSourceName(CategoryNames.UNCLASSIFIED);
            throw new AssertionError("System fallback must not be editable");
        } catch (IllegalArgumentException expected) {
            // 已有旧类别可修正，系统兜底仍然受保护。
        }
        for (String invalid : new String[]{null, "", "   ", "未分类", "全部类别", "请选择类别", "类别\n名称", "类别\t名称"}) {
            checks++;
            try {
                CategoryNames.requireEditableName(invalid);
                throw new AssertionError("Invalid category accepted: " + invalid);
            } catch (IllegalArgumentException expected) {
                // 用户可见的校验错误是预期结果。
            }
        }
        checks++;
        try {
            CategoryNames.defaults().clear();
            throw new AssertionError("Default seed list must be immutable");
        } catch (UnsupportedOperationException expected) {
            // 默认种子不允许被界面修改，已删除类别只由数据库管理。
        }
        System.out.println("PASS: " + checks + " category rule checks");
    }

    private static void equal(Object expected, Object actual) {
        checks++;
        if (!expected.equals(actual)) {
            throw new AssertionError("Expected " + expected + ", got " + actual);
        }
    }
}
