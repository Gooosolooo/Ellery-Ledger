package cn.local.jiyibi;

import android.content.Context;
import android.graphics.Rect;
import android.os.SystemClock;
import java.util.ArrayList;
import java.util.List;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions;

/** 中文模型内置，识别后只创建草稿，不存在自动入账分支。 */
public final class LocalOcr {
    private LocalOcr() { }

    public static void recognize(Context context, InputImage image, Runnable release) {
        recognize(context, image, "分享或选择的图片", release);
    }

    public static void recognize(Context context, InputImage image, String source, Runnable release) {
        String readAt = java.time.LocalDateTime.now().toString();
        Context application = context.getApplicationContext();
        long ocrStarted = SystemClock.elapsedRealtime();
        TextRecognizer recognizer = TextRecognition.getClient(new ChineseTextRecognizerOptions.Builder().build());
        recognizer.process(image).addOnSuccessListener(result -> {
            LedgerEntry entry = extractWithDiagnostics(application, result, ocrStarted);
            String warning = entry.getAmount().isBlank() ? RecognitionDrafts.MISSING_AMOUNT_MESSAGE : "";
            persistDraft(application, RecognitionDrafts.prepare(entry, source, readAt, warning));
        }).addOnFailureListener(exception -> {
            LedgerEntry entry = new LedgerEntry();
            persistDraft(application, RecognitionDrafts.prepare(entry, source, readAt,
                    "本地识别失败，请手工填写或重新分享截图。"));
        }).addOnCompleteListener(task -> {
            recognizer.close();
            release.run();
        });
    }

    /** 当前页面识别结果由调用方校验来源后保存；失败时保留本次页面信息生成待核对草稿。 */
    public static void recognizeCurrentPage(Context context, InputImage image,
            java.util.function.Consumer<LedgerEntry> success, Runnable failure, Runnable release) {
        long ocrStarted = SystemClock.elapsedRealtime();
        TextRecognizer recognizer = TextRecognition.getClient(new ChineseTextRecognizerOptions.Builder().build());
        recognizer.process(image).addOnSuccessListener(result -> {
                    success.accept(extractWithDiagnostics(context, result, ocrStarted));
                })
                .addOnFailureListener(exception -> failure.run())
                .addOnCompleteListener(task -> {
                    recognizer.close();
                    release.run();
                });
    }

    private static LedgerEntry extractWithDiagnostics(Context context, Text result, long ocrStarted) {
        CaptureDiagnostics.elapsed(context, "本地 OCR（含模型初始化）", ocrStarted);
        CaptureDiagnostics.recordRecognizedText(context, result.getText());
        long extractionStarted = SystemClock.elapsedRealtime();
        LedgerEntry entry = extract(result);
        CaptureDiagnostics.elapsed(context, "字段提取", extractionStarted);
        CaptureDiagnostics.append(context, "字段结果：原文日期=" + !entry.getDate().isBlank()
                + "，店铺=" + !entry.getShop().isBlank() + "，商品=" + !entry.getProduct().isBlank()
                + "，实付金额=" + !entry.getAmount().isBlank());
        return entry;
    }

    public static LedgerEntry extract(Text result) {
        List<ReceiptLine> lines = new ArrayList<>();
        for (Text.TextBlock block : result.getTextBlocks()) {
            for (Text.Line line : block.getLines()) {
                Rect box = line.getBoundingBox();
                if (box != null) {
                    lines.add(new ReceiptLine(line.getText(), box.left, box.top, box.right, box.bottom));
                }
            }
        }
        LedgerEntry entry = lines.isEmpty() ? ReceiptParser.parse(result.getText())
                : ReceiptLayoutParser.parse(lines);
        return entry;
    }

    static void persistDraft(Context context, LedgerEntry entry) {
        long saveStarted = SystemClock.elapsedRealtime();
        try (LedgerDatabase database = new LedgerDatabase(context)) {
            database.save(entry);
        }
        CaptureDiagnostics.elapsed(context, "保存待核对草稿", saveStarted);
        long notificationStarted = SystemClock.elapsedRealtime();
        DraftNotifications.show(context, entry);
        CaptureDiagnostics.elapsed(context, "发送待核对通知", notificationStarted);
    }
}
