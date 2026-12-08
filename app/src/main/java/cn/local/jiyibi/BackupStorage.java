package cn.local.jiyibi;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;

import java.io.IOException;
import java.io.OutputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/** 用户授权目录中的手动备份；成功关闭文件后才记录完成时间。 */
public final class BackupStorage {
    private static final String PREFERENCES = "manual_backup";
    private static final String DIRECTORY_URI = "directory_uri";
    private static final String DIRECTORY_NAME = "directory_name";
    private static final String LAST_SUCCESS = "last_success";
    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");
    private static final DateTimeFormatter DISPLAY_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final ContentResolver resolver;
    private final SharedPreferences preferences;

    public BackupStorage(Context context) {
        resolver = context.getContentResolver();
        preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
    }

    public Uri getDirectory() {
        String value = preferences.getString(DIRECTORY_URI, "");
        return value.isEmpty() ? null : Uri.parse(value);
    }

    public String getDirectoryLabel() {
        return preferences.getString(DIRECTORY_NAME, "尚未设置");
    }

    public String getLastSuccess() {
        return preferences.getString(LAST_SUCCESS, "尚无成功备份");
    }

    public void setDirectory(Uri tree, int resultFlags) throws IOException {
        int requiredFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
        if (!DocumentsContract.isTreeUri(tree) || (resultFlags & requiredFlags) != requiredFlags) {
            throw new IOException("所选目录未授予读写权限，请重新选择");
        }
        Uri directory = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree));
        String name = "已选择的目录";
        try (Cursor cursor = resolver.query(directory, new String[]{
                DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_FLAGS},
                null, null, null)) {
            if (cursor == null || !cursor.moveToFirst()) {
                throw new IOException("无法读取所选目录，请重新选择");
            }
            if ((cursor.getInt(1) & DocumentsContract.Document.FLAG_DIR_SUPPORTS_CREATE) == 0) {
                throw new IOException("所选目录不支持新建文件，请选择其他目录");
            }
            if (!cursor.isNull(0)) {
                name = cursor.getString(0);
            }
        }
        resolver.takePersistableUriPermission(tree, requiredFlags);
        preferences.edit().putString(DIRECTORY_URI, tree.toString()).putString(DIRECTORY_NAME, name).apply();
    }

    public String writeBackup(Uri tree, byte[] bytes) throws IOException {
        Uri directory = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree));
        String name = "ellery-ledger-backup-" + LocalDateTime.now().format(FILE_TIME)
                + "-" + UUID.randomUUID() + ".json";
        Uri document = DocumentsContract.createDocument(resolver, directory, "application/json", name);
        if (document == null) {
            throw new IOException("无法在备份目录中新建文件");
        }
        try {
            try (OutputStream output = resolver.openOutputStream(document, "wt")) {
                if (output == null) {
                    throw new IOException("无法打开备份文件");
                }
                output.write(bytes);
                output.flush();
            }
        } catch (IOException | RuntimeException exception) {
            try {
                DocumentsContract.deleteDocument(resolver, document);
            } catch (IOException | RuntimeException cleanupException) {
                exception.addSuppressed(cleanupException);
            }
            throw exception;
        }
        preferences.edit().putString(LAST_SUCCESS, LocalDateTime.now().format(DISPLAY_TIME)).apply();
        return name;
    }
}
