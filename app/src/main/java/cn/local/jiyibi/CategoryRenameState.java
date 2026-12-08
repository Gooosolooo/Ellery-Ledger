package cn.local.jiyibi;

import java.util.ArrayList;
import java.util.List;

/** 类别原位改名状态：未保存名称不改变删除对象，提交期间禁止重复提交。 */
final class CategoryRenameState {
    private final List<String> categories;
    private String savedName;
    private String draftName;
    private String rejectedNameError = "";
    private boolean saving;

    CategoryRenameState(String savedName, List<String> categories) {
        this.savedName = savedName;
        this.draftName = savedName;
        this.categories = new ArrayList<>(categories);
    }

    String getSavedName() {
        return savedName;
    }

    String getDraftName() {
        return draftName;
    }

    boolean isSaving() {
        return saving;
    }

    void setDraftName(String name) {
        if (!saving) {
            draftName = name;
            rejectedNameError = "";
        }
    }

    String validationError() {
        if (!rejectedNameError.isEmpty()) {
            return rejectedNameError;
        }
        String candidate;
        try {
            candidate = CategoryNames.requireEditableName(draftName);
        } catch (IllegalArgumentException exception) {
            return exception.getMessage();
        }
        for (String category : categories) {
            if (!CategoryNames.same(category, savedName) && CategoryNames.same(category, candidate)) {
                return "已存在同名类别，请使用迁移功能合并";
            }
        }
        return "";
    }

    boolean canSave() {
        return !saving && !CategoryNames.normalize(savedName).equals(CategoryNames.normalize(draftName))
                && validationError().isEmpty();
    }

    String beginSave() {
        if (!canSave()) {
            throw new IllegalStateException("没有可保存的有效修改");
        }
        saving = true;
        return CategoryNames.normalize(draftName);
    }

    void completeSave(String target) {
        categories.removeIf(name -> CategoryNames.same(name, savedName));
        categories.add(target);
        savedName = target;
        draftName = target;
        rejectedNameError = "";
        saving = false;
    }

    void failSave(String error) {
        saving = false;
        rejectedNameError = error == null ? "" : error;
    }
}
