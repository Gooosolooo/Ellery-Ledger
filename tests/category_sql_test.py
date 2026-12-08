"""SQLite SQL contract checks; do not claim Android helper/lifecycle coverage."""

import json
from pathlib import Path
import re
import sqlite3
import unittest


ROOT = Path(__file__).resolve().parents[1]
SOURCE = (ROOT / "app/src/main/java/cn/local/jiyibi/LedgerDatabase.java").read_text(encoding="utf-8")


def constant(name):
    match = re.search(r"\b" + name + r'\s*=\s*("(?:[^"\\]|\\.)*")\s*;', SOURCE)
    if not match:
        raise AssertionError(f"Missing SQL constant: {name}")
    return json.loads(match.group(1))


LEDGER_DDL = re.search(r'database\.execSQL\((.*?)\);', SOURCE, re.S)
if not LEDGER_DDL:
    raise AssertionError("Missing ledger table DDL")
LEDGER_DDL = "".join(json.loads(text) for text in re.findall(r'"(?:[^"\\]|\\.)*"', LEDGER_DDL.group(1)))


class CategorySqlTest(unittest.TestCase):
    def setUp(self):
        self.database = sqlite3.connect(":memory:")
        self.addCleanup(self.database.close)
        self.database.execute(LEDGER_DDL)
        for identifier, status, amount in [("confirmed", "confirmed", "12.30"), ("draft", "draft", "")]:
            self.database.execute(
                "INSERT INTO ledger_entry VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                (identifier, "2026-12-08", "店铺", "商品", "餐饮", amount, "我的评价", "原始文字", status),
            )
        self.before = self.database.execute("SELECT * FROM ledger_entry ORDER BY id").fetchall()
        self.database.execute(constant("CREATE_CATEGORY_TABLE"))
        self.database.executemany("INSERT INTO ledger_category VALUES (?)", [("餐饮",), ("日用",), ("未分类",)])
        self.database.commit()

    def move(self, source, target):
        self.database.execute("UPDATE ledger_entry SET category=? WHERE " + constant("MOVE_CATEGORY_SELECTION"), (target, source))

    def test_schema_addition_preserves_records(self):
        self.assertEqual(self.before, self.database.execute("SELECT * FROM ledger_entry ORDER BY id").fetchall())

    def test_new_unused_category_and_case_insensitive_duplicate(self):
        self.database.execute("INSERT INTO ledger_category VALUES (?)", ("Food",))
        with self.assertRaises(sqlite3.IntegrityError):
            self.database.execute("INSERT INTO ledger_category VALUES (?)", ("food",))

    def test_rename_includes_drafts_without_changing_other_fields(self):
        with self.database:
            self.database.execute("UPDATE ledger_category SET name=? WHERE name=?", ("外出餐饮", "餐饮"))
            self.move("餐饮", "外出餐饮")
        after = self.database.execute("SELECT * FROM ledger_entry ORDER BY id").fetchall()
        for previous, current in zip(self.before, after):
            self.assertEqual("外出餐饮", current[4])
            self.assertEqual(previous[:4] + previous[5:], current[:4] + current[5:])

    def test_direct_delete_reclassifies_instead_of_deleting_entries(self):
        with self.database:
            self.move("餐饮", "未分类")
            self.database.execute("DELETE FROM ledger_category WHERE name=?", ("餐饮",))
        self.assertEqual(2, self.database.execute("SELECT count(*) FROM ledger_entry").fetchone()[0])
        self.assertEqual(2, self.database.execute("SELECT count(*) FROM ledger_entry WHERE category='未分类'").fetchone()[0])
        self.assertIsNone(self.database.execute("SELECT name FROM ledger_category WHERE name='餐饮'").fetchone())
        self.assertEqual("12.30", self.database.execute("SELECT amount FROM ledger_entry WHERE status='confirmed'").fetchone()[0])

    def test_migration_reuses_existing_target(self):
        with self.database:
            self.move("餐饮", "日用")
            self.database.execute("DELETE FROM ledger_category WHERE name=?", ("餐饮",))
        self.assertEqual(2, self.database.execute("SELECT count(*) FROM ledger_entry WHERE category='日用'").fetchone()[0])
        self.assertEqual(1, self.database.execute("SELECT count(*) FROM ledger_category WHERE name='日用'").fetchone()[0])

    def test_write_failure_rolls_back_catalog_and_records(self):
        self.database.execute("CREATE TRIGGER fail_category BEFORE UPDATE OF category ON ledger_entry BEGIN SELECT RAISE(ABORT, 'test failure'); END")
        with self.assertRaises(sqlite3.IntegrityError):
            with self.database:
                self.database.execute("UPDATE ledger_category SET name=? WHERE name=?", ("新名称", "餐饮"))
                self.move("餐饮", "新名称")
        self.assertEqual(self.before, self.database.execute("SELECT * FROM ledger_entry ORDER BY id").fetchall())
        self.assertIsNotNone(self.database.execute("SELECT name FROM ledger_category WHERE name='餐饮'").fetchone())
        self.assertIsNone(self.database.execute("SELECT name FROM ledger_category WHERE name='新名称'").fetchone())

    def test_quote_in_category_is_bound_as_data(self):
        target = "店铺' OR 1=1 --"
        self.database.execute("INSERT INTO ledger_category VALUES (?)", (target,))
        self.move("餐饮", target)
        self.assertEqual(2, self.database.execute("SELECT count(*) FROM ledger_entry WHERE category=?", (target,)).fetchone()[0])
        self.assertEqual(4, self.database.execute("SELECT count(*) FROM ledger_category").fetchone()[0])


if __name__ == "__main__":
    unittest.main(verbosity=2)
