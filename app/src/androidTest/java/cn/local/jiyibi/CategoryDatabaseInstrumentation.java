package cn.local.jiyibi;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.json.JSONObject;

/** 使用独立数据库验证升级、类别事务与恢复，不读取或修改用户账目。 */
final class CategoryDatabaseInstrumentation {
    private CategoryDatabaseInstrumentation() { }

    static void verify(Context context) throws Exception {
        String name = "category-tests-" + UUID.randomUUID() + ".db";
        LedgerEntry confirmed = sample(LedgerEntry.CONFIRMED);
        LedgerEntry pending = sample(LedgerEntry.DRAFT);
        try {
            // 模拟升级前的 v1 数据库；用真实 Android SQLiteOpenHelper 执行 v1 -> v2。
            try (SQLiteDatabase legacy = SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(name), null)) {
                legacy.execSQL("CREATE TABLE ledger_entry (id TEXT PRIMARY KEY, date TEXT NOT NULL, "
                        + "shop TEXT NOT NULL, product TEXT NOT NULL, category TEXT NOT NULL, amount TEXT NOT NULL, "
                        + "note TEXT NOT NULL, source_text TEXT NOT NULL, status TEXT NOT NULL CHECK(status IN ('draft','confirmed')))");
                for (LedgerEntry entry : List.of(confirmed, pending)) {
                    legacy.execSQL("INSERT INTO ledger_entry VALUES (?,?,?,?,?,?,?,?,?)", new Object[]{
                            entry.getId(), entry.getDate(), entry.getShop(), entry.getProduct(), entry.getCategory(),
                            entry.getAmount(), entry.getNote(), entry.getSourceText(), entry.getStatus()});
                }
                legacy.setVersion(1);
            }
            try (LedgerDatabase database = new LedgerDatabase(context, name)) {
                check(database.getReadableDatabase().getVersion() == 2, "数据库版本未升级");
                check(database.list().size() == 2, "升级丢失账目");
                check(confirmed.getNote().equals(database.find(confirmed.getId()).getNote()), "升级改动评价");
                check(database.listCategories().contains("餐饮"), "默认类别未初始化");
                database.addCategory("  旅行  ");
                check(database.listCategories().contains("旅行"), "新增类别未保存");
                rejects(() -> database.addCategory("旅行"));
                database.addCategory("Food");
                rejects(() -> database.addCategory("food"));
                check(database.renameCategory("餐饮", "外出餐饮") == 2, "改名应包含草稿");
                check(!database.listCategories().contains("餐饮"), "改名后旧类别仍存在");
                check("外出餐饮".equals(database.find(confirmed.getId()).getCategory()), "已确认账目未改名");
                check("外出餐饮".equals(database.find(pending.getId()).getCategory()), "草稿未改名");
                check(database.merge(List.of(confirmed)) == 0, "旧备份覆盖了已有账目");
                check(!database.listCategories().contains("餐饮"), "跳过的旧记录复活了已改名类别");
                byte[] before = BackupCodec.encode(database.list(), database.listCategories());
                rejects(() -> database.renameCategory("外出餐饮", "旅行"));
                rejects(() -> database.deleteCategory("外出餐饮", "不存在的目标"));
                rejects(() -> database.deleteCategory("外出餐饮", "外出餐饮"));
                check(Arrays.equals(before, BackupCodec.encode(database.list(), database.listCategories())),
                        "失败操作改动了账目或类别");
                check(database.deleteCategory("外出餐饮", "日用") == 2, "迁移未包含全部账目");
                check(database.deleteCategory("日用", CategoryNames.UNCLASSIFIED) == 2, "直接删除未转为未分类");
                check(database.countConfirmed() == 1 && database.list().size() == 2, "删除类别误删账目或更改状态");
                LedgerEntry result = database.find(confirmed.getId());
                check(CategoryNames.UNCLASSIFIED.equals(result.getCategory()), "兜底类别错误");
                check(confirmed.getAmount().equals(result.getAmount()), "类别操作改动金额");
                check(confirmed.getDate().equals(result.getDate()), "类别操作改动日期");
                check(confirmed.getShop().equals(result.getShop()) && confirmed.getProduct().equals(result.getProduct()), "类别操作改动事项");
                check(confirmed.getNote().equals(result.getNote()) && confirmed.getSourceText().equals(result.getSourceText()), "类别操作改动原文或评价");
                check(result.validationError().isEmpty(), "转入未分类后账目无法确认或备份");
                check(LedgerEntry.DRAFT.equals(database.find(pending.getId()).getStatus()), "草稿被自动确认");
                rejects(() -> database.deleteCategory(CategoryNames.UNCLASSIFIED, "旅行"));
                rejects(() -> database.renameCategory(CategoryNames.UNCLASSIFIED, "其他"));
                byte[] backup = BackupCodec.encode(database.list(), database.listCategories());
                database.deleteCategory("旅行", CategoryNames.UNCLASSIFIED);
                check(database.merge(BackupCodec.decode(backup), BackupCodec.decodeCategories(backup)) == 0, "恢复重复账目");
                check(database.listCategories().contains("旅行"), "备份未恢复未使用的类别");
                JSONObject legacyBackup = new JSONObject(new String(backup, StandardCharsets.UTF_8));
                legacyBackup.remove("categories");
                byte[] old = legacyBackup.toString().getBytes(StandardCharsets.UTF_8);
                check(BackupCodec.decodeCategories(old).isEmpty() && BackupCodec.decode(old).size() == 2, "旧备份不兼容");
            }
            try (LedgerDatabase reopened = new LedgerDatabase(context, name)) {
                check(!reopened.listCategories().contains("餐饮"), "重启后旧类别复活");
                check(!reopened.listCategories().contains("日用"), "重启后已删除默认类别复活");
                check(reopened.listCategories().contains("旅行"), "重启后新增类别丢失");
                check(reopened.list().size() == 2, "重启后账目丢失");
            }
        } finally {
            context.deleteDatabase(name);
        }
    }

    private static LedgerEntry sample(String status) {
        LedgerEntry entry = new LedgerEntry();
        entry.setDate("2026-12-08");
        entry.setShop("商店");
        entry.setProduct("商品");
        entry.setCategory("餐饮");
        entry.setAmount(LedgerEntry.CONFIRMED.equals(status) ? "12.30" : "");
        entry.setNote("用户评价\n原样保留");
        entry.setSourceText("原始识别文字");
        entry.setStatus(status);
        return entry;
    }

    private static void rejects(Runnable task) {
        try {
            task.run();
            throw new AssertionError("无效类别操作未被拒绝");
        } catch (IllegalArgumentException expected) {
            // 拒绝后调用方继续验证事务与原数据。
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
