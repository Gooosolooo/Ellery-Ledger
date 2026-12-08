package cn.local.jiyibi;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

/** 应用私有目录中的本地数据库。 */
public final class LedgerDatabase extends SQLiteOpenHelper {
    private static final String TABLE = "ledger_entry";
    private static final int DATABASE_VERSION = 2;
    private static final String CATEGORY_TABLE = "ledger_category";
    static final String CREATE_CATEGORY_TABLE = "CREATE TABLE ledger_category (name TEXT PRIMARY KEY COLLATE NOCASE NOT NULL)";
    static final String MOVE_CATEGORY_SELECTION = "category = ? COLLATE NOCASE";
    private static final String CONFIRMED_SELECTION = "status = ?";

    public LedgerDatabase(Context context) {
        this(context, "ledger.db");
    }

    LedgerDatabase(Context context, String databaseName) {
        super(applicationContext(context), databaseName, null, DATABASE_VERSION);
    }

    private static Context applicationContext(Context context) {
        Context application = context.getApplicationContext();
        return application == null ? context : application;
    }

    @Override
    public void onCreate(SQLiteDatabase database) {
        database.execSQL("CREATE TABLE ledger_entry (id TEXT PRIMARY KEY, date TEXT NOT NULL, "
                + "shop TEXT NOT NULL, product TEXT NOT NULL, category TEXT NOT NULL, "
                + "amount TEXT NOT NULL, note TEXT NOT NULL, source_text TEXT NOT NULL, "
                + "status TEXT NOT NULL CHECK(status IN ('draft','confirmed')))");
        createCategories(database);
    }

    @Override
    public void onUpgrade(SQLiteDatabase database, int oldVersion, int newVersion) {
        if (oldVersion == 1 && newVersion == DATABASE_VERSION) {
            createCategories(database);
            return;
        }
        throw new IllegalStateException("不支持的数据库版本升级，账目未删除");
    }

    private static void createCategories(SQLiteDatabase database) {
        database.execSQL(CREATE_CATEGORY_TABLE);
        for (String name : CategoryNames.defaults()) {
            ensureCategory(database, name);
        }
        List<String> previous = new ArrayList<>();
        try (Cursor cursor = database.rawQuery("SELECT DISTINCT category FROM ledger_entry", null)) {
            while (cursor.moveToNext()) {
                previous.add(cursor.getString(0));
            }
        }
        for (String original : previous) {
            String canonical = ensureCategory(database, original);
            if (!canonical.equals(original)) {
                ContentValues changes = new ContentValues();
                changes.put("category", canonical);
                database.update(TABLE, changes, "category = ?", new String[]{original});
            }
        }
    }

    private static String ensureCategory(SQLiteDatabase database, String name) {
        String normalized = CategoryNames.normalize(name);
        if (normalized.isEmpty()) {
            return "";
        }
        ContentValues values = new ContentValues();
        values.put("name", normalized);
        database.insertWithOnConflict(CATEGORY_TABLE, null, values, SQLiteDatabase.CONFLICT_IGNORE);
        try (Cursor cursor = database.query(CATEGORY_TABLE, new String[]{"name"},
                "name = ?", new String[]{normalized}, null, null, null)) {
            if (!cursor.moveToFirst()) {
                throw new android.database.SQLException("类别保存失败");
            }
            return cursor.getString(0);
        }
    }

    public void save(LedgerEntry entry) {
        SQLiteDatabase database = getWritableDatabase();
        database.beginTransaction();
        try {
            ContentValues values = values(entry);
            values.put("category", ensureCategory(database, entry.getCategory()));
            if (database.insertWithOnConflict(TABLE, null, values, SQLiteDatabase.CONFLICT_REPLACE) == -1) {
                throw new android.database.SQLException("账目保存失败");
            }
            database.setTransactionSuccessful();
        } finally {
            database.endTransaction();
        }
    }

    /** 批量恢复采用事务并按稳定标识跳过已有记录，禁止覆盖用户后续编辑。 */
    public int merge(List<LedgerEntry> entries) {
        return merge(entries, List.of());
    }

    public int merge(List<LedgerEntry> entries, List<String> categories) {
        SQLiteDatabase database = getWritableDatabase();
        int count = 0;
        database.beginTransaction();
        try {
            for (String category : categories) {
                ensureCategory(database, category);
            }
            for (LedgerEntry entry : entries) {
                if (database.insertWithOnConflict(TABLE, null, values(entry), SQLiteDatabase.CONFLICT_IGNORE) != -1) {
                    ContentValues category = new ContentValues();
                    category.put("category", ensureCategory(database, entry.getCategory()));
                    database.update(TABLE, category, "id = ?", new String[]{entry.getId()});
                    count++;
                }
            }
            database.setTransactionSuccessful();
        } finally {
            database.endTransaction();
        }
        return count;
    }

    public List<String> listCategories() {
        List<String> names = new ArrayList<>();
        try (Cursor cursor = getReadableDatabase().query(CATEGORY_TABLE, new String[]{"name"},
                null, null, null, null, "CASE WHEN name='未分类' THEN 1 ELSE 0 END, rowid")) {
            while (cursor.moveToNext()) {
                names.add(cursor.getString(0));
            }
        }
        return names;
    }

    public long countCategory(String name) {
        return android.database.DatabaseUtils.queryNumEntries(getReadableDatabase(), TABLE,
                MOVE_CATEGORY_SELECTION, new String[]{name});
    }

    public void addCategory(String name) {
        String normalized = CategoryNames.requireEditableName(name);
        ContentValues values = new ContentValues();
        values.put("name", normalized);
        try {
            getWritableDatabase().insertOrThrow(CATEGORY_TABLE, null, values);
        } catch (android.database.sqlite.SQLiteConstraintException exception) {
            throw new IllegalArgumentException("已存在同名类别", exception);
        }
    }

    public int renameCategory(String original, String name) {
        String source = CategoryNames.requireSourceName(original);
        String target = CategoryNames.requireEditableName(name);
        SQLiteDatabase database = getWritableDatabase();
        database.beginTransaction();
        try {
            requireCategory(database, source);
            if (!source.equals(target)) {
                ContentValues category = new ContentValues();
                category.put("name", target);
                try {
                    database.update(CATEGORY_TABLE, category, "name = ?", new String[]{source});
                } catch (android.database.sqlite.SQLiteConstraintException exception) {
                    throw new IllegalArgumentException("已存在同名类别，请使用迁移功能合并", exception);
                }
            }
            int affected = moveEntries(database, source, target);
            database.setTransactionSuccessful();
            return affected;
        } finally {
            database.endTransaction();
        }
    }

    /** 迁移与删除在同一事务内完成；直接删除时 target 为系统未分类。 */
    public int deleteCategory(String original, String target) {
        String source = CategoryNames.requireSourceName(original);
        String destination = CategoryNames.normalize(target);
        if (CategoryNames.same(source, destination)) {
            throw new IllegalArgumentException("请选择另一个已有类别");
        }
        SQLiteDatabase database = getWritableDatabase();
        database.beginTransaction();
        try {
            requireCategory(database, source);
            String canonical = requireCategory(database, destination);
            int affected = moveEntries(database, source, canonical);
            database.delete(CATEGORY_TABLE, "name = ?", new String[]{source});
            database.setTransactionSuccessful();
            return affected;
        } finally {
            database.endTransaction();
        }
    }

    private static String requireCategory(SQLiteDatabase database, String name) {
        try (Cursor cursor = database.query(CATEGORY_TABLE, new String[]{"name"},
                "name = ?", new String[]{name}, null, null, null)) {
            if (!cursor.moveToFirst()) {
                throw new IllegalArgumentException("类别已不存在，请重新选择");
            }
            return cursor.getString(0);
        }
    }

    private static int moveEntries(SQLiteDatabase database, String source, String target) {
        ContentValues values = new ContentValues();
        values.put("category", target);
        return database.update(TABLE, values, MOVE_CATEGORY_SELECTION, new String[]{source});
    }

    public List<LedgerEntry> list() {
        List<LedgerEntry> result = new ArrayList<>();
        try (Cursor cursor = getReadableDatabase().query(TABLE, null, null, null, null, null,
                "CASE WHEN status='draft' THEN 0 ELSE 1 END, date DESC, rowid DESC")) {
            while (cursor.moveToNext()) {
                LedgerEntry entry = new LedgerEntry();
                entry.setId(value(cursor, "id"));
                entry.setDate(value(cursor, "date"));
                entry.setShop(value(cursor, "shop"));
                entry.setProduct(value(cursor, "product"));
                entry.setCategory(value(cursor, "category"));
                entry.setAmount(value(cursor, "amount"));
                entry.setNote(value(cursor, "note"));
                entry.setSourceText(value(cursor, "source_text"));
                entry.setStatus(value(cursor, "status"));
                result.add(entry);
            }
        }
        return result;
    }

    public LedgerEntry find(String id) {
        for (LedgerEntry entry : list()) {
            if (entry.getId().equals(id)) {
                return entry;
            }
        }
        return null;
    }

    public long countConfirmed() {
        return android.database.DatabaseUtils.queryNumEntries(getReadableDatabase(), TABLE,
                CONFIRMED_SELECTION, new String[]{LedgerEntry.CONFIRMED});
    }

    /** 单条 SQL 原子删除已确认账目，任何待核对草稿都不在删除范围内。 */
    public int clearConfirmed() {
        return getWritableDatabase().delete(TABLE, CONFIRMED_SELECTION,
                new String[]{LedgerEntry.CONFIRMED});
    }

    public void delete(String id) {
        getWritableDatabase().delete(TABLE, "id=?", new String[]{id});
    }

    private static String value(Cursor cursor, String name) {
        return cursor.getString(cursor.getColumnIndexOrThrow(name));
    }

    private static ContentValues values(LedgerEntry entry) {
        ContentValues values = new ContentValues();
        values.put("id", entry.getId());
        values.put("date", entry.getDate());
        values.put("shop", entry.getShop());
        values.put("product", entry.getProduct());
        values.put("category", entry.getCategory());
        values.put("amount", entry.getAmount());
        values.put("note", entry.getNote());
        values.put("source_text", entry.getSourceText());
        values.put("status", entry.getStatus());
        return values;
    }
}
