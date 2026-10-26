package cn.local.jiyibi;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import android.os.SystemClock;
import java.time.LocalDateTime;

/** 记录最近一次手动识别的阶段和本地 OCR 文字；不保存图片、不上传。 */
public final class CaptureDiagnostics {
    private static final String PREFERENCES = "capture_diagnostics";
    private static final String REPORT = "last_report";
    private static final int MAX_REPORT_LENGTH = 6000;

    private CaptureDiagnostics() { }

    public static synchronized void begin(Context context) {
        long started = SystemClock.elapsedRealtime();
        preferences(context).edit().remove("last_ocr_text").putLong("started_elapsed", started)
                .putString(REPORT, "开始时间：" + LocalDateTime.now()).apply();
    }

    public static synchronized void append(Context context, String stage) {
        long now = SystemClock.elapsedRealtime();
        long started = preferences(context).getLong("started_elapsed", now);
        String timedStage = "[累计 " + Math.max(0L, now - started) + " ms] " + stage;
        String previous = read(context);
        String report = previous + "\n" + timedStage;
        if (report.length() > MAX_REPORT_LENGTH) {
            report = report.substring(report.length() - MAX_REPORT_LENGTH);
        }
        preferences(context).edit().putString(REPORT, report).apply();
        Log.i("LedgerCapture", timedStage);
    }

    /** 单调时钟计时，不受用户改时间或时区影响。 */
    static void elapsed(Context context, String stage, long started) {
        append(context, stage + "耗时=" + Math.max(0L, SystemClock.elapsedRealtime() - started) + " ms");
    }

    public static String read(Context context) {
        return preferences(context).getString(REPORT, "还没有手动识别记录");
    }

    /** 最近一次的 OCR 文字只保存在本机私有空间，供用户检查解析失败原因。 */
    public static void recordRecognizedText(Context context, String text) {
        preferences(context).edit().putString("last_ocr_text",
                text.substring(0, Math.min(text.length(), MAX_REPORT_LENGTH))).apply();
    }

    public static String readRecognizedText(Context context) {
        return preferences(context).getString("last_ocr_text", "本次没有 OCR 文字记录");
    }

    private static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
    }
}
