package cn.local.jiyibi;

import android.app.Activity;
import android.text.InputType;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.function.Consumer;

/** 类别管理对话框；数据库任务使用 Activity 拥有的后台执行器及独立连接。 */
final class CategoryManager {
    interface Listener {
        void onChanged(String original, String replacement);
    }

    private final Activity activity;
    private final ExecutorService executor;
    private final Listener listener;
    private final List<String> knownCategories = new ArrayList<>();

    CategoryManager(Activity activity, ExecutorService executor, Listener listener) {
        this.activity = activity;
        this.executor = executor;
        this.listener = listener;
    }

    void show() {
        execute(database -> {
            List<CategoryRow> rows = new ArrayList<>();
            for (String name : database.listCategories()) {
                rows.add(new CategoryRow(name, database.countCategory(name)));
            }
            return rows;
        }, this::showCatalog, this::showError);
    }

    private void showCatalog(List<CategoryRow> rows) {
        knownCategories.clear();
        for (CategoryRow row : rows) {
            knownCategories.add(row.name);
        }
        CategoryDialog dialog = new CategoryDialog(activity, "类别管理");
        dialog.message("笔数包含已确认账目与草稿，点击类别进行管理。");
        CategoryButtonFlow flow = new CategoryButtonFlow(activity);
        for (CategoryRow row : rows) {
            String label = row.name + " · " + row.count + " 笔"
                    + (CategoryNames.UNCLASSIFIED.equals(row.name) ? "（系统）" : "");
            Button category = BlueUi.categoryButton(activity, row.name, label, () -> {
                dialog.dismiss();
                showActions(row);
            });
            category.setContentDescription("管理类别“" + row.name + "”，关联 " + row.count + " 笔账目");
            category.setStateDescription(null);
            flow.addView(category);
        }
        dialog.content().addView(flow, BlueUi.below(activity, 12));
        dialog.actionRow(dialog.action("新增类别", true, false, () -> {
            dialog.dismiss();
            showNewCategory();
        }), dialog.action("关闭", false, false, dialog::dismiss));
        dialog.show();
    }

    private void showActions(CategoryRow row) {
        if (CategoryNames.UNCLASSIFIED.equals(row.name)) {
            CategoryDialog dialog = new CategoryDialog(activity, "未分类");
            dialog.message("删除类别时，保留的账目会转入这里。系统类别不能改名或删除。");
            dialog.actionRow(dialog.action("返回类别管理", false, false, () -> {
                dialog.dismiss();
                show();
            }));
            dialog.show();
            return;
        }
        CategoryDialog dialog = new CategoryDialog(activity, row.name);
        dialog.message("关联 " + row.count + " 笔账目（含草稿）。");
        CategoryRenameState state = new CategoryRenameState(row.name, knownCategories);
        EditText name = dialog.makeTitleEditable();
        Button save = dialog.action("保存修改", true, false, () -> { });
        Button delete = dialog.action("删除类别", false, true, () -> {
            dialog.dismiss();
            showDeleteOptions(state.getSavedName());
        });
        Button back = dialog.action("返回", false, false, () -> {
            dialog.dismiss();
            show();
        });
        Runnable updateControls = () -> {
            save.setEnabled(state.canSave());
            delete.setEnabled(!state.isSaving());
            back.setEnabled(!state.isSaving());
            dialog.setCancelable(!state.isSaving());
            dialog.setTitleEditingEnabled(!state.isSaving());
        };
        name.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
                state.setDraftName(text.toString());
                String error = state.validationError();
                name.setError(error.isEmpty() ? null : error);
                updateControls.run();
            }

            @Override
            public void afterTextChanged(Editable text) { }
        });
        save.setOnClickListener(view -> {
            if (!state.canSave()) {
                return;
            }
            String original = state.getSavedName();
            String target = state.beginSave();
            updateControls.run();
            execute(database -> database.renameCategory(original, target), affected -> {
                state.completeSave(target);
                dialog.finishTitleEdit(target);
                updateControls.run();
                listener.onChanged(original, target);
                toast("类别已改名，已同步 " + affected + " 笔账目");
            }, exception -> {
                state.failSave(exception instanceof IllegalArgumentException ? exception.getMessage() : null);
                updateControls.run();
                name.setError(exception.getMessage());
            });
        });
        dialog.actionRow(save, delete);
        dialog.actionRow(back);
        updateControls.run();
        dialog.show();
    }

    private void showNewCategory() {
        CategoryDialog dialog = new CategoryDialog(activity, "新增类别");
        EditText name = new EditText(activity);
        name.setSingleLine(true);
        name.setInputType(InputType.TYPE_CLASS_TEXT);
        name.setHint("输入类别名称");
        name.setContentDescription("类别名称");
        name.setSelectAllOnFocus(true);
        name.setTextSize(16);
        name.setTextColor(BlueUi.INK);
        name.setHintTextColor(BlueUi.SUB);
        name.setMinHeight(BlueUi.dp(activity, BlueUi.BUTTON_HEIGHT_DP));
        int padding = BlueUi.dp(activity, 12);
        name.setPadding(padding, padding, padding, padding);
        name.setBackground(BlueUi.round(activity, BlueUi.PALE_BLUE, 12));
        dialog.content().addView(name, BlueUi.below(activity, 0));
        Button cancel = dialog.action("取消", false, false, () -> {
            dialog.dismiss();
            show();
        });
        Button save = dialog.action("保存", true, false, () -> { });
        save.setOnClickListener(button -> {
            String target;
            try {
                target = CategoryNames.requireEditableName(name.getText().toString());
            } catch (IllegalArgumentException exception) {
                name.setError(exception.getMessage());
                return;
            }
            save.setEnabled(false);
            cancel.setEnabled(false);
            dialog.setCancelable(false);
            execute(database -> {
                database.addCategory(target);
                return 0;
            }, affected -> {
                dialog.dismiss();
                listener.onChanged(null, target);
                toast("类别已新增，下拉框中可以选择");
                show();
            }, exception -> {
                save.setEnabled(true);
                cancel.setEnabled(true);
                dialog.setCancelable(true);
                name.setError(exception.getMessage());
            });
        });
        dialog.actionRow(cancel, save);
        dialog.show();
    }

    private void showDeleteOptions(String source) {
        execute(database -> database.countCategory(source), count -> {
            CategoryDialog dialog = new CategoryDialog(activity, "删除类别：" + source);
            dialog.message("关联 " + count + " 笔账目（含草稿）。\n\n确认并删除：保留账目，转为“未分类”。"
                    + "\n迁移：选择其他已有类别，迁移后删除本类别。");
            dialog.actionRow(dialog.action("确认并删除", false, true, () -> {
                dialog.dismiss();
                delete(source, CategoryNames.UNCLASSIFIED);
            }), dialog.action("迁移", true, false, () -> {
                dialog.dismiss();
                showMigration(source);
            }));
            dialog.actionRow(dialog.action("取消", false, false, () -> {
                dialog.dismiss();
                show();
            }));
            dialog.show();
        }, this::showError);
    }

    private void showMigration(String source) {
        execute(database -> {
            List<String> targets = new ArrayList<>(database.listCategories());
            targets.removeIf(name -> CategoryNames.same(source, name));
            return targets;
        }, targets -> {
            if (targets.isEmpty()) {
                showError(new IllegalArgumentException("没有其他可迁移类别，请先新增类别"));
                return;
            }
            String[] chosen = new String[1];
            CategoryDialog dialog = new CategoryDialog(activity, "迁移“" + source + "”到");
            dialog.message("选择一个已有类别，全部关联账目迁移后删除原类别。");
            CategoryButtonFlow flow = new CategoryButtonFlow(activity);
            List<Button> choices = new ArrayList<>();
            Button confirm = dialog.action("迁移并删除", true, false, () -> {
                dialog.dismiss();
                delete(source, chosen[0]);
            });
            confirm.setEnabled(false);
            for (String target : targets) {
                Button choice = BlueUi.categoryButton(activity, target, target, () -> {
                    chosen[0] = target;
                    for (int index = 0; index < choices.size(); index++) {
                        String category = targets.get(index);
                        boolean selected = CategoryNames.same(category, target);
                        Button candidate = choices.get(index);
                        candidate.setText(selected ? "✓ " + category : category);
                        BlueUi.styleCategoryButton(candidate, category, selected);
                    }
                    confirm.setEnabled(true);
                });
                choice.setContentDescription("迁移到类别“" + target + "”");
                choices.add(choice);
                flow.addView(choice);
            }
            dialog.content().addView(flow, BlueUi.below(activity, 12));
            dialog.actionRow(dialog.action("取消", false, false, () -> {
                dialog.dismiss();
                showDeleteOptions(source);
            }), confirm);
            dialog.show();
        }, this::showError);
    }

    private void delete(String source, String target) {
        execute(database -> database.deleteCategory(source, target), affected -> {
            listener.onChanged(source, target);
            toast("已删除类别，" + affected + " 笔账目已转为“" + target + "”");
            show();
        }, this::showError);
    }

    private <T> void execute(DatabaseTask<T> task, Consumer<T> success, Consumer<Exception> failure) {
        if (activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        executor.execute(() -> {
            try (LedgerDatabase database = new LedgerDatabase(activity.getApplicationContext())) {
                T result = task.run(database);
                activity.runOnUiThread(() -> {
                    if (!activity.isFinishing() && !activity.isDestroyed()) {
                        success.accept(result);
                    }
                });
            } catch (Exception exception) {
                activity.runOnUiThread(() -> {
                    if (!activity.isFinishing() && !activity.isDestroyed()) {
                        failure.accept(exception);
                    }
                });
            }
        });
    }

    private void showError(Exception exception) {
        CategoryDialog dialog = new CategoryDialog(activity, "类别操作未完成");
        dialog.message(exception.getMessage() == null ? "请稍后重试。" : exception.getMessage());
        dialog.actionRow(dialog.action("返回类别管理", true, false, () -> {
            dialog.dismiss();
            show();
        }), dialog.action("关闭", false, false, dialog::dismiss));
        dialog.show();
    }

    private void toast(String message) {
        Toast.makeText(activity, message, Toast.LENGTH_LONG).show();
    }

    private interface DatabaseTask<T> {
        T run(LedgerDatabase database);
    }

    private static final class CategoryRow {
        private final String name;
        private final long count;

        private CategoryRow(String name, long count) {
            this.name = name;
            this.count = count;
        }
    }
}
