package cn.local.jiyibi;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.provider.Settings;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/** 单次动作按钮：服务已连接时读取当前页面，断开时提供恢复入口。 */
public final class LedgerTileService extends TileService {
    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTileState();
    }

    private void updateTileState() {
        Tile tile = getQsTile();
        if (tile != null) {
            tile.setIcon(Icon.createWithResource(this, R.drawable.ic_ledger_scan));
            tile.setLabel("识别当前账单");
            tile.setSubtitle(CaptureService.isAvailable() ? "点一次，识别一次"
                    : CaptureService.isEnabled(this) ? "已授权，识别服务未连接" : "需先开启识别服务");
            tile.setState(Tile.STATE_INACTIVE);
            tile.updateTile();
        }
    }

    @Override
    public void onClick() {
        super.onClick();
        if (isLocked()) {
            unlockAndRun(this::captureCurrentScreen);
        } else {
            captureCurrentScreen();
        }
    }

    private void captureCurrentScreen() {
        if (CaptureService.requestCaptureFromTile()) {
            return;
        }
        CaptureDiagnostics.begin(this);
        updateTileState();
        showUnavailableDialog(CaptureService.isEnabled(this));
    }

    private void showUnavailableDialog(boolean enabled) {
        CaptureDiagnostics.append(this, enabled ? "快捷识别失败：已授权，但识别服务未连接"
                : "快捷识别失败：无障碍服务未授权");
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(enabled ? "识别服务连接已断开" : "页面识别服务尚未启用")
                .setMessage(enabled
                        ? "无障碍权限仍然开启，但识别服务未连接，可能已被系统停止。请在无障碍设置中关闭再开启 Ellery Ledger 服务，然后返回账单页重新点击。\n\n为减少再次断开，建议将应用电池设置改为“不受限制”，并从休眠或深度休眠应用列表中移除。"
                        : "请启用 Ellery Ledger 的辅助功能页面识别服务，再返回账单页面点击此按钮。")
                .setPositiveButton(enabled ? "检查服务" : "去开启", (view, which) -> openAccessibilitySettings())
                .setNeutralButton("打开 App", (view, which) -> openActivity(
                        new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)))
                .setNegativeButton("取消", null)
                .create();
        showDialog(dialog);
    }

    private void openAccessibilitySettings() {
        Intent intent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        openActivity(intent);
    }

    @SuppressWarnings("deprecation")
    @SuppressLint("StartActivityAndCollapseDeprecated") // API 30–33 使用旧接口。
    private void openActivity(Intent intent) {
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        } else {
            startActivityAndCollapse(intent);
        }
    }
}
