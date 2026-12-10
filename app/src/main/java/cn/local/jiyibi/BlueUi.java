package cn.local.jiyibi;

import android.content.Context;

/** 仅供保留的原文选文 View 使用；普通界面样式由 LedgerTheme 统一管理。 */
final class BlueUi {
    static final int INK = 0xFF2C4052;

    private BlueUi() { }

    static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
