package cn.local.jiyibi;

import android.Manifest;
import android.app.StatusBarManager;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.WindowManager;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;
import androidx.core.view.WindowCompat;

import com.google.mlkit.vision.common.InputImage;

import java.io.InputStream;
import java.io.OutputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** Compose 界面的 Android 入口；所有数据库与文件操作在后台串行执行。 */
public final class MainActivity extends ComponentActivity {
    public static final String EXTRA_ENTRY_ID = "entry_id";
    public static final String EXTRA_SHOW_CAPTURE_SETUP = "show_capture_setup";
    private static final int PICK_IMAGE = 10;
    private static final int EXPORT_BACKUP = 11;
    private static final int IMPORT_BACKUP = 12;
    private static final int EXPORT_EXCEL = 13;
    private static final int IMPORT_EXCEL = 14;
    private static final int PICK_BACKUP_DIRECTORY = 15;
    private static final int PICK_DIRECTORY_AND_BACKUP = 16;
    private static final String EXCEL_MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final int IO_QUEUE_CAPACITY = 128;
    private final ExecutorService fileExecutor = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(IO_QUEUE_CAPACITY),
            runnable -> new Thread(runnable, "ledger-ui-io"), new ThreadPoolExecutor.AbortPolicy());
    private BackupStorage backupStorage;
    private LedgerUiHost composeUi;
    private LedgerEntry editing;
    private int activeTab;
    private int homeLoadGeneration;
    private boolean backupRunning;
    private boolean savingEntry;
    private LedgerFilter ledgerFilter = new LedgerFilter("", null, "");
    private List<String> availableCategories = new ArrayList<>();
    private String pendingPermissionAction;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        backupStorage = new BackupStorage(this);
        activeTab = state == null ? 0 : state.getInt("active_tab", 0);
        if (state != null) {
            ledgerFilter = new LedgerFilter(state.getString("ledger_filter_date", ""),
                    state.getString("ledger_filter_category"), state.getString("ledger_filter_keyword", ""),
                    LedgerFilter.SortOrder.fromSavedValue(state.getString("ledger_filter_sort")));
            pendingPermissionAction = state.getString("pending_permission_action");
        }
        composeUi = new LedgerUiHost(new LedgerUiHost.Actions() {
            @Override
            public void onAction(String action) { handleAction(action); }
            @Override
            public void onOpenEntry(LedgerEntry entry) { showEditor(copyEntry(entry)); }
            @Override
            public void onPageChanged(int page) {
                activeTab = page;
                if (page == 3) { updateBackupStatus(); }
            }
            @Override
            public void onFilterChanged(LedgerFilter filter) { ledgerFilter = filter; }
            @Override
            public void onCategoryOperation(String operation, String source, String target) {
                changeCategory(operation, source, target);
            }
        });
        composeUi.attach(this);
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (savingEntry || composeUi.back()) { return; }
                setEnabled(false);
                getOnBackPressedDispatcher().onBackPressed();
                setEnabled(true);
            }
        });
        updateBackupStatus();
        String restoredId = state == null ? null : state.getString(EXTRA_ENTRY_ID);
        if (restoredId != null) {
            loadEntry(restoredId, state);
        } else {
            acceptIntent(getIntent());
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        persistEditing();
        setIntent(intent);
        acceptIntent(intent);
    }

    private void acceptIntent(Intent intent) {
        String id = intent.getStringExtra(EXTRA_ENTRY_ID);
        if (id != null) {
            loadEntry(id, null);
            return;
        }
        showHome();
        if (intent.getBooleanExtra(EXTRA_SHOW_CAPTURE_SETUP, false)) {
            intent.removeExtra(EXTRA_SHOW_CAPTURE_SETUP);
            showCaptureSetup();
        }
        if (Intent.ACTION_SEND.equals(intent.getAction()) && intent.getType() != null
                && intent.getType().startsWith("image/")) {
            Uri uri = Build.VERSION.SDK_INT >= 33
                    ? intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri.class)
                    : intent.getParcelableExtra(Intent.EXTRA_STREAM);
            if (uri != null) { recognizeImage(uri); }
            intent.setAction(null);
        }
    }

    private void loadEntry(String id, Bundle restoredState) {
        int generation = ++homeLoadGeneration;
        editing = null;
        composeUi.showLoading(activeTab, ledgerFilter);
        execute(database -> database.find(id), entry -> {
            if (generation != homeLoadGeneration) { return; }
            if (entry == null) { showHome(); return; }
            showEditor(entry);
            if (restoredState != null) { composeUi.restoreEditor(restoredState); }
        }, exception -> {
            if (generation == homeLoadGeneration) {
                composeUi.showLoadError("无法打开这笔账目，请重试。" + exceptionMessage(exception));
            }
        });
    }

    private void showHome() {
        editing = null;
        composeUi.showLoading(activeTab, ledgerFilter);
        updateBackupStatus();
        int generation = ++homeLoadGeneration;
        fileExecutor.execute(() -> {
            try (LedgerDatabase database = new LedgerDatabase(getApplicationContext())) {
                List<LedgerEntry> entries = database.list();
                List<String> categories = database.listCategories();
                deliver(() -> {
                    if (editing == null && generation == homeLoadGeneration) {
                        availableCategories = categories;
                        if (ledgerFilter.getCategory() != null && !categories.contains(ledgerFilter.getCategory())) {
                            ledgerFilter = ledgerFilter.withCategory(null);
                        }
                        composeUi.showHome(entries, categories);
                    }
                });
            } catch (Exception exception) {
                deliver(() -> {
                    if (generation == homeLoadGeneration) {
                        composeUi.showLoadError("请稍后重试。" + exceptionMessage(exception));
                    }
                });
            }
        });
    }

    private void showEditor(LedgerEntry entry) {
        ++homeLoadGeneration;
        editing = entry;
        savingEntry = false;
        composeUi.showEditor(entry, availableCategories);
        execute(LedgerDatabase::listCategories, categories -> {
            if (editing == entry) {
                availableCategories = categories;
                composeUi.updateCategories(categories);
            }
        });
    }

    private void handleAction(String action) {
        switch (action) {
            case "reload": showHome(); break;
            case "guide": showCaptureSetup(); break;
            case "pick_image":
            case "paste_image": requestRecognitionPermission(action); break;
            case "manual": newManualEntry(); break;
            case "back": if (!savingEntry) { persistEditing(); showHome(); } break;
            case "save_entry": confirmEditing(); break;
            case "delete_entry": deleteEditing(); break;
            case "diagnostics": showDiagnostics(); break;
            case "add_tile": requestQuickSettingsTile(); break;
            case "backup_directory": chooseBackupDirectory(PICK_BACKUP_DIRECTORY); break;
            case "backup_now": backupNow(); break;
            case "export_backup": create("application/json", "ellery-ledger-backup-" + LocalDate.now() + ".json", EXPORT_BACKUP); break;
            case "import_backup": pick("application/json", IMPORT_BACKUP); break;
            case "export_excel": create(EXCEL_MIME, "ellery-ledger-" + LocalDate.now() + ".xlsx", EXPORT_EXCEL); break;
            case "import_excel": pick(EXCEL_MIME, IMPORT_EXCEL); break;
            case "clear_confirmed": showClearConfirmedDialog(); break;
            default: throw new IllegalArgumentException("未知界面操作：" + action);
        }
    }

    private void newManualEntry() {
        if (savingEntry) { return; }
        savingEntry = true;
        LedgerEntry entry = new LedgerEntry();
        entry.setDate(LocalDate.now().toString());
        execute(database -> { database.save(entry); return entry; }, this::showEditor,
                exception -> { savingEntry = false; showError("未能创建草稿", exceptionMessage(exception)); });
    }

    private void confirmEditing() {
        if (editing == null || savingEntry) { return; }
        composeUi.writeEditorTo(editing);
        String error = editing.validationError();
        if (!error.isEmpty()) { showError("请核对账目信息", error); return; }
        savingEntry = true;
        composeUi.updateBusy(true);
        LedgerEntry confirmed = copyEntry(editing);
        confirmed.setStatus(LedgerEntry.CONFIRMED);
        execute(database -> { database.save(confirmed); return confirmed; }, saved -> {
            savingEntry = false;
            composeUi.updateBusy(false);
            DraftNotifications.cancel(this, saved.getId());
            showHome();
            message("已入账");
        }, exception -> {
            savingEntry = false;
            composeUi.updateBusy(false);
            showError("保存未完成", exceptionMessage(exception));
        });
    }

    private void deleteEditing() {
        if (editing == null || savingEntry) { return; }
        String id = editing.getId();
        operation("确认删除？", "删除后仅能从你之前导出的备份恢复。",
                action("取消", () -> { }, false, false), action("删除", () -> {
                    savingEntry = true;
                    composeUi.updateBusy(true);
                    execute(database -> { database.delete(id); return id; }, deleted -> {
                        savingEntry = false;
                        composeUi.updateBusy(false);
                        DraftNotifications.cancel(this, deleted);
                        showHome();
                    }, exception -> {
                        savingEntry = false;
                        composeUi.updateBusy(false);
                        showError("删除未完成", exceptionMessage(exception));
                    });
                }, false, true));
    }

    private void persistEditing() {
        if (editing == null || savingEntry) { return; }
        composeUi.writeEditorTo(editing);
        if (!LedgerEntry.DRAFT.equals(editing.getStatus())) { return; }
        LedgerEntry snapshot = copyEntry(editing);
        execute(database -> { database.save(snapshot); return snapshot; }, ignored -> { });
    }

    private void changeCategory(String operation, String source, String target) {
        execute(database -> {
            switch (operation) {
                case "add": database.addCategory(CategoryNames.requireEditableName(target)); return 0;
                case "rename": return database.renameCategory(source, CategoryNames.requireEditableName(target));
                case "delete": return database.deleteCategory(source, target);
                default: throw new IllegalArgumentException("未知类别操作");
            }
        }, affected -> {
            if (!source.isEmpty() && CategoryNames.same(source, ledgerFilter.getCategory())) {
                ledgerFilter = ledgerFilter.withCategory(target);
            }
            composeUi.categoryFinished(null);
            showHome();
            message("类别已更新，同步 " + affected + " 笔账目");
        }, exception -> composeUi.categoryFinished(exceptionMessage(exception)));
    }

    private void showClearConfirmedDialog() {
        execute(LedgerDatabase::countConfirmed, count -> {
            if (count == 0) { message("没有可清空的已确认账单，待核对草稿已保留"); return; }
            operation("清空已确认账单？", "将删除全部 " + count + " 笔已确认账单，删除后无法撤销，建议先导出备份。\n\n"
                            + "待核对草稿、App 设置和已导出的备份文件都会保留。",
                    action("取消", () -> { }, false, false), action("确认清空", () ->
                            execute(LedgerDatabase::clearConfirmed, deleted -> {
                                showHome(); message("已清空 " + deleted + " 笔已确认账单");
                            }), false, true));
        });
    }

    private void showCaptureSetup() {
        String state = CaptureService.isAvailable() ? "页面识别服务：已连接，可识别。"
                : CaptureService.isEnabled(this) ? "已授权，但连接已断开。请关闭再开启无障碍服务，并检查电池休眠设置。"
                : "页面识别服务尚未启用。";
        operation("怎样识别当前账单", state + "\n\n1. 系统辅助功能 → 已安装的应用程序 → Ellery Ledger，允许手动读取页面及截图。"
                        + "\n\n2. 在支付成功或账单详情页面，下拉快捷面板，点“识别当前账单”。每点一次识别一笔。"
                        + "\n\n3. 点击待核对通知，补充商品与评价，确认后才入账。"
                        + "\n\n也可从相册选择、粘贴图片，或将截图分享给 App。所有识别都在本机完成。",
                action("关闭", () -> { }, false, false),
                action("打开无障碍设置", () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)), true, false),
                action("通知设置", () -> startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())), false, false));
    }

    private void showDiagnostics() {
        operation("最近一次识别诊断", CaptureDiagnostics.read(this),
                action("关闭", () -> { }, false, false),
                action("本次 OCR 原文", () -> showError("仅本机保存的最近一次 OCR 文字",
                        CaptureDiagnostics.readRecognizedText(this)), true, false));
    }

    private void requestRecognitionPermission(String requestedAction) {
        if (Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED) {
            continueRecognition(requestedAction); return;
        }
        operation("允许待核对通知", "识别结果会先保存为草稿。允许通知后，可以直接点击通知核对；不允许也能在“待核对”页面查看。",
                action("暂不开启", () -> continueRecognition(requestedAction), false, false),
                action("允许并继续", () -> {
                    pendingPermissionAction = requestedAction;
                    requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
                }, true, false));
    }

    private void continueRecognition(String action) {
        if ("pick_image".equals(action)) { pickReceiptImage(); } else { recognizeClipboardImage(); }
    }

    @Override
    public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request == 1 && pendingPermissionAction != null) {
            String action = pendingPermissionAction;
            pendingPermissionAction = null;
            continueRecognition(action);
        }
    }

    private void updateBackupStatus() {
        if (composeUi != null) {
            composeUi.updateBackup(backupStorage.getDirectoryLabel(), backupStorage.getLastSuccess(), backupRunning);
        }
    }

    private void chooseBackupDirectory(int request) {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
        try { startActivityForResult(intent, request); }
        catch (ActivityNotFoundException exception) { message("设备没有目录选择器，可使用“导出完整备份”"); }
    }

    private void backupNow() {
        if (backupRunning) { return; }
        Uri directory = backupStorage.getDirectory();
        if (directory == null) { chooseBackupDirectory(PICK_DIRECTORY_AND_BACKUP); return; }
        backupRunning = true;
        updateBackupStatus();
        execute(database -> backupStorage.writeBackup(directory, BackupCodec.encode(database.list(), database.listCategories())),
                name -> finishManualBackup("备份完成：" + name, false),
                exception -> finishManualBackup("请检查目录授权、存储空间或重新设置备份目录。\n" + exceptionMessage(exception), true));
    }

    private void finishManualBackup(String detail, boolean failed) {
        backupRunning = false;
        updateBackupStatus();
        if (failed) {
            operation("备份失败", detail, action("关闭", () -> { }, false, false),
                    action("重新设置目录", () -> chooseBackupDirectory(PICK_BACKUP_DIRECTORY), true, false));
        } else { message(detail); }
    }

    private void requestQuickSettingsTile() {
        if (Build.VERSION.SDK_INT < 33) {
            message("请在快捷面板的编辑页面添加“识别当前账单”");
            return;
        }
        StatusBarManager manager = getSystemService(StatusBarManager.class);
        manager.requestAddTileService(new ComponentName(this, LedgerTileService.class), "识别当前账单",
                Icon.createWithResource(this, R.drawable.ic_ledger_scan), getMainExecutor(), result -> {
                    if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED) {
                        message("已添加“识别当前账单”到快捷面板");
                    } else if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED) {
                        message("按钮已在面板中，可通过面板编辑调整到前面");
                    } else if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED) {
                        message("本次未添加，可稍后重试");
                    } else {
                        message("系统暂时无法添加，请使用快捷面板的编辑功能");
                    }
                });
    }

    /** 图片使用照片选择界面；Excel 和备份仍使用文档选择器。 */
    private void pickReceiptImage() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Intent picker = new Intent(MediaStore.ACTION_PICK_IMAGES).setType("image/*");
            try {
                startActivityForResult(picker, PICK_IMAGE);
                return;
            } catch (ActivityNotFoundException exception) {
                // 某些定制系统未提供照片选择器，继续尝试系统相册。
            }
        }
        Intent gallery = new Intent(Intent.ACTION_PICK)
                .setDataAndType(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*");
        try {
            startActivityForResult(gallery, PICK_IMAGE);
        } catch (ActivityNotFoundException exception) {
            message("设备没有可用的照片选择器，请从相册将图片分享给 Ellery Ledger");
        }
    }

    private void pick(String mimeType, int request) {
        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType(mimeType)
                .addCategory(Intent.CATEGORY_OPENABLE), request);
    }

    private void create(String mimeType, String name, int request) {
        startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType(mimeType)
                .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, name), request);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent intent) {
        super.onActivityResult(request, result, intent);
        if (result != RESULT_OK || intent == null || intent.getData() == null) {
            return;
        }
        Uri uri = intent.getData();
        if (request == PICK_BACKUP_DIRECTORY || request == PICK_DIRECTORY_AND_BACKUP) {
            fileExecutor.execute(() -> {
                try {
                    backupStorage.setDirectory(uri, intent.getFlags());
                    deliver(() -> {
                        updateBackupStatus();
                        if (request == PICK_DIRECTORY_AND_BACKUP) { backupNow(); }
                    });
                } catch (Exception exception) {
                    deliver(() -> showError("备份目录设置失败", exceptionMessage(exception)));
                }
            });
            return;
        }
        if (request == PICK_IMAGE) {
            recognizeImage(uri);
            return;
        }
        fileExecutor.execute(() -> {
            try {
                if (request == EXPORT_BACKUP || request == EXPORT_EXCEL) {
                    byte[] bytes;
                    try (LedgerDatabase reader = new LedgerDatabase(getApplicationContext())) {
                        List<LedgerEntry> snapshot = reader.list();
                        bytes = request == EXPORT_BACKUP ? BackupCodec.encode(snapshot, reader.listCategories())
                                : ExcelTransfer.write(snapshot);
                    }
                    try (OutputStream output = getContentResolver().openOutputStream(uri, "wt")) {
                        if (output == null) {
                            throw new java.io.IOException("无法写入所选位置");
                        }
                        output.write(bytes);
                        output.flush();
                    }
                    deliver(() -> message("导出完成，请将备份另存到手机以外的位置"));
                } else {
                    byte[] bytes;
                    try (InputStream input = getContentResolver().openInputStream(uri)) {
                        bytes = ExcelTransfer.readLimited(input, ExcelTransfer.MAX_FILE_BYTES);
                    }
                    if (request == IMPORT_BACKUP) {
                        List<LedgerEntry> entries = BackupCodec.decode(bytes);
                        List<String> categories = BackupCodec.decodeCategories(bytes);
                        deliver(() -> previewImport(entries, categories, "完整备份；合并账目和类别，不覆盖已有记录。"));
                    } else if (request == IMPORT_EXCEL) {
                        ExcelTransfer.ImportResult parsed = ExcelTransfer.read(bytes);
                        deliver(() -> previewImport(parsed.getEntries(),
                                "支持五列事项及六列明细；事项按首个半角或全角冒号拆分。无效或缺失金额、日期等的行已跳过："
                                        + (parsed.getSkippedRows().isEmpty() ? "无" : parsed.getSkippedRows().toString())));
                    }
                }
            } catch (Exception exception) {
                deliver(() -> showError("操作未完成", "账目库保持不变。请检查文件、保存位置或可用空间。\n" + exception.getMessage()));
            }
        });
    }

    private void previewImport(List<LedgerEntry> entries, String explanation) {
        previewImport(entries, List.of(), explanation);
    }

    private void previewImport(List<LedgerEntry> entries, List<String> categories, String explanation) {
        StringBuilder preview = new StringBuilder(explanation).append("\n\n共 ").append(entries.size()).append(" 条候选记录。\n");
        for (int index = 0; index < Math.min(entries.size(), 5); index++) {
            LedgerEntry entry = entries.get(index);
            preview.append(entry.getDate()).append(" ").append(entry.item()).append(" ¥").append(entry.getAmount()).append("\n");
        }
        preview.append("\n按记录标识跳过已有账目，不覆盖现有内容。Excel 文件重新排序后仍需核对重复。");
        operation("核对导入内容", preview.toString(), action("取消", () -> { }, false, false),
                action("确认导入", () -> execute(database -> database.merge(entries, categories), inserted -> {
                    if (editing == null) { showHome(); }
                    message("新增 " + inserted + " 条，跳过已有标识 " + (entries.size() - inserted) + " 条");
                }), true, false));
    }

    /** 仅在用户点击按钮时读取一次剪贴板，不订阅剪贴板变化。 */
    private void recognizeClipboardImage() {
        ClipboardManager clipboard = getSystemService(ClipboardManager.class);
        ClipData clip;
        try {
            clip = clipboard == null ? null : clipboard.getPrimaryClip();
        } catch (SecurityException exception) {
            message("系统未允许读取剪贴板，请保持 App 在前台后重试");
            return;
        }
        if (clip == null || clip.getItemCount() == 0) {
            message("剪贴板为空或系统没有提供图片，请先复制截图再点击此按钮");
            return;
        }
        List<Uri> candidates = new ArrayList<>();
        for (int index = 0; index < clip.getItemCount(); index++) {
            Uri uri = clip.getItemAt(index).getUri();
            if (uri != null && "content".equals(uri.getScheme())) {
                candidates.add(uri);
            }
        }
        if (candidates.isEmpty()) {
            message("剪贴板没有可读取的图片。若三星剪贴板中能看到图片，请用截图预览的分享功能发送给 Ellery Ledger");
            return;
        }
        boolean imageAdvertised = clip.getDescription().hasMimeType("image/*");
        fileExecutor.execute(() -> {
            for (Uri candidate : candidates) {
                try {
                    String mimeType = getContentResolver().getType(candidate);
                    if ((mimeType != null && mimeType.startsWith("image/"))
                            || (mimeType == null && imageAdvertised)) {
                        deliver(() -> {
                            if (!isFinishing() && !isDestroyed()) {
                                recognizeImage(candidate, "剪贴板图片");
                            }
                        });
                        return;
                    }
                } catch (SecurityException exception) {
                    // 当前图片可能已过期；继续检查本次剪贴板中的其他图片。
                }
            }
            deliver(() -> message("剪贴板图片无法读取或已失效，请重新复制，或从截图预览分享给 Ellery Ledger"));
        });
    }

    private void recognizeImage(Uri uri) {
        recognizeImage(uri, "选择或分享的图片");
    }

    private void recognizeImage(Uri uri, String source) {
        activeTab = 2;
        composeUi.showLoading(activeTab, ledgerFilter);
        String readAt = java.time.LocalDateTime.now().toString();
        message("正在本地识别，完成后会产生待核对通知");
        CaptureDiagnostics.begin(getApplicationContext());
        long imageStarted = android.os.SystemClock.elapsedRealtime();
        fileExecutor.execute(() -> {
            try {
                InputImage image = InputImage.fromFilePath(getApplicationContext(), uri);
                CaptureDiagnostics.elapsed(getApplicationContext(), "读取图片", imageStarted);
                deliver(() -> LocalOcr.recognize(this, image, source, () -> {
                    if (!isFinishing() && !isDestroyed() && editing == null) {
                        showHome();
                    }
                }));
            } catch (Exception exception) {
                LocalOcr.persistDraft(getApplicationContext(), RecognitionDrafts.prepare(new LedgerEntry(),
                        source, readAt, "图片无法打开或读取权限已失效，请手工补充或重新分享截图。"));
                deliver(() -> {
                    if (!isFinishing() && !isDestroyed() && editing == null) {
                        showHome();
                    }
                    message("图片无法读取，已保存待核对草稿，请手工补充或重新分享截图");
                });
            }
        });
    }

    private void operation(String title, String message, LedgerUiHost.DialogAction... actions) {
        composeUi.showOperation(title, message, Arrays.asList(actions));
    }

    private static LedgerUiHost.DialogAction action(String label, Runnable action, boolean primary, boolean destructive) {
        return new LedgerUiHost.DialogAction(label, action, primary, destructive);
    }

    private void showError(String title, String message) {
        operation(title, message, action("关闭", () -> { }, true, false));
    }

    private static String exceptionMessage(Exception exception) {
        String message = exception.getMessage();
        return message == null ? "操作未完成，请稍后重试。" : message;
    }

    private void message(String text) { Toast.makeText(this, text, Toast.LENGTH_LONG).show(); }

    private void deliver(Runnable action) {
        runOnUiThread(() -> { if (!isFinishing() && !isDestroyed()) { action.run(); } });
    }

    private <T> void execute(DatabaseTask<T> task, Consumer<T> success) {
        execute(task, success, exception -> showError("操作未完成", exceptionMessage(exception)));
    }

    private <T> void execute(DatabaseTask<T> task, Consumer<T> success, Consumer<Exception> failure) {
        fileExecutor.execute(() -> {
            try (LedgerDatabase database = new LedgerDatabase(getApplicationContext())) {
                T result = task.run(database);
                deliver(() -> success.accept(result));
            } catch (Exception exception) {
                deliver(() -> failure.accept(exception));
            }
        });
    }

    private interface DatabaseTask<T> { T run(LedgerDatabase database) throws Exception; }

    private static LedgerEntry copyEntry(LedgerEntry entry) {
        LedgerEntry copy = new LedgerEntry();
        copy.setId(entry.getId()); copy.setDate(entry.getDate()); copy.setShop(entry.getShop());
        copy.setProduct(entry.getProduct()); copy.setCategory(entry.getCategory()); copy.setAmount(entry.getAmount());
        copy.setNote(entry.getNote()); copy.setSourceText(entry.getSourceText()); copy.setStatus(entry.getStatus());
        return copy;
    }

    @Override
    protected void onResume() { super.onResume(); updateBackupStatus(); }

    @Override
    protected void onPause() { persistEditing(); super.onPause(); }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        persistEditing();
        if (editing != null) { state.putString(EXTRA_ENTRY_ID, editing.getId()); }
        state.putInt("active_tab", activeTab);
        state.putString("ledger_filter_date", ledgerFilter.getDatePrefix());
        state.putString("ledger_filter_category", ledgerFilter.getCategory());
        state.putString("ledger_filter_keyword", ledgerFilter.getKeyword());
        state.putString("ledger_filter_sort", ledgerFilter.getSortOrder().name());
        state.putString("pending_permission_action", pendingPermissionAction);
        composeUi.saveEditor(state);
        super.onSaveInstanceState(state);
    }

    @Override
    protected void onDestroy() { fileExecutor.shutdown(); super.onDestroy(); }
}
