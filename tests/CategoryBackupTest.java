package cn.local.jiyibi;

import java.nio.charset.StandardCharsets;
import java.util.List;
import org.json.JSONObject;

/** 运行实际备份编解码，验证未使用类别及旧格式兼容。 */
public final class CategoryBackupTest {
    private static int checks;

    private CategoryBackupTest() { }

    public static void main(String[] args) throws Exception {
        LedgerEntry entry = new LedgerEntry();
        entry.setDate("2026-12-08");
        entry.setShop("测试店");
        entry.setProduct("商品");
        entry.setAmount("12.30");
        entry.setCategory(CategoryNames.UNCLASSIFIED);
        entry.setNote("用户评价\n不被类别操作修改");
        entry.setSourceText("原始识别文字");
        entry.setStatus(LedgerEntry.CONFIRMED);
        List<String> names = List.of("餐饮", "尚未使用的类别", CategoryNames.UNCLASSIFIED);
        byte[] bytes = BackupCodec.encode(List.of(entry), names);
        equal(names, BackupCodec.decodeCategories(bytes));
        LedgerEntry restored = BackupCodec.decode(bytes).get(0);
        equal(entry.getId(), restored.getId());
        equal(entry.getDate(), restored.getDate());
        equal(entry.getShop(), restored.getShop());
        equal(entry.getProduct(), restored.getProduct());
        equal(entry.getAmount(), restored.getAmount());
        equal(entry.getCategory(), restored.getCategory());
        equal(entry.getStatus(), restored.getStatus());
        equal(entry.getNote(), restored.getNote());
        equal(entry.getSourceText(), restored.getSourceText());
        byte[] emptyEntries = BackupCodec.encode(List.of(), names);
        equal(names, BackupCodec.decodeCategories(emptyEntries));
        equal(0, BackupCodec.decode(emptyEntries).size());
        JSONObject legacy = new JSONObject(new String(bytes, StandardCharsets.UTF_8));
        legacy.remove("categories");
        byte[] legacyBytes = legacy.toString().getBytes(StandardCharsets.UTF_8);
        equal(List.of(), BackupCodec.decodeCategories(legacyBytes));
        equal(entry.getId(), BackupCodec.decode(legacyBytes).get(0).getId());
        equal(List.of(), BackupCodec.decodeCategories(BackupCodec.encode(List.of(entry))));
        equal(List.of("Ä", "ä"), BackupCodec.decodeCategories(BackupCodec.encode(List.of(), List.of("Ä", "ä"))));
        JSONObject repeated = new JSONObject(new String(bytes, StandardCharsets.UTF_8));
        repeated.put("categories", List.of(" Food ", "food", "餐饮", "餐饮"));
        equal(List.of("Food", "餐饮"), BackupCodec.decodeCategories(repeated.toString().getBytes(StandardCharsets.UTF_8)));
        for (Object invalid : new Object[]{List.of(""), List.of("   "), List.of(42), "not an array"}) {
            JSONObject root = new JSONObject(new String(bytes, StandardCharsets.UTF_8));
            root.put("categories", invalid);
            checks++;
            try {
                BackupCodec.decodeCategories(root.toString().getBytes(StandardCharsets.UTF_8));
                throw new AssertionError("Invalid category metadata accepted");
            } catch (org.json.JSONException expected) {
                // 必须在数据库写入前完整拒绝无效元数据。
            }
        }
        equal("未分类", entry.getCategory());
        equal(1, new JSONObject(new String(bytes, StandardCharsets.UTF_8)).getInt("version"));
        System.out.println("PASS: " + checks + " category backup checks");
    }

    private static void equal(Object expected, Object actual) {
        checks++;
        if (!expected.equals(actual)) {
            throw new AssertionError("Expected " + expected + ", got " + actual);
        }
    }
}
