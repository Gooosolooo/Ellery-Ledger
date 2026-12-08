package cn.local.jiyibi;

import java.util.List;

/** 类别名称规则；未分类是保留账目时的系统兜底类别。 */
final class CategoryNames {
    static final String UNCLASSIFIED = "未分类";
    private static final List<String> DEFAULT_NAMES = List.of(
            "餐饮", "享受", "交通", "提升", "日用", "社交", "穿搭", "咪用", "大额", UNCLASSIFIED);

    private CategoryNames() { }

    static List<String> defaults() {
        return DEFAULT_NAMES;
    }

    static String normalize(String name) {
        return name == null ? "" : name.trim();
    }

    /** 与 SQLite NOCASE 保持一致：只折叠 ASCII 大写字母，不合并其他 Unicode 名称。 */
    static String comparisonKey(String name) {
        char[] characters = normalize(name).toCharArray();
        for (int index = 0; index < characters.length; index++) {
            if (characters[index] >= 'A' && characters[index] <= 'Z') {
                characters[index] = (char) (characters[index] + ('a' - 'A'));
            }
        }
        return new String(characters);
    }

    static boolean same(String first, String second) {
        if (first == null || second == null) {
            return first == second;
        }
        return comparisonKey(first).equals(comparisonKey(second));
    }

    static String requireEditableName(String name) {
        String normalized = normalize(name);
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("类别名称不能为空");
        }
        if (UNCLASSIFIED.equals(normalized) || "全部类别".equals(normalized)
                || "请选择类别".equals(normalized)) {
            throw new IllegalArgumentException("该名称为系统保留名称，请使用其他名称");
        }
        if (normalized.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("类别名称不能包含换行或控制字符");
        }
        return normalized;
    }

    /** 旧数据中不合新命名规则的类别也应允许被改名或删除。 */
    static String requireSourceName(String name) {
        String normalized = normalize(name);
        if (normalized.isEmpty() || UNCLASSIFIED.equals(normalized)) {
            throw new IllegalArgumentException("系统未分类不能改名或删除");
        }
        return normalized;
    }
}
