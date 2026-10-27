package cn.local.jiyibi;

import android.app.Instrumentation;
import android.os.SystemClock;
import android.text.Layout;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import java.util.ArrayList;
import java.util.List;

/** 通过实际 Android 排版和触摸事件检查行尾选文，不读取或保存用户账目。 */
final class SourceSelectionViewInstrumentation {
    private static final int WIDE_WIDTH_PIXELS = 800;
    private static final int WRAP_WIDTH_PIXELS = 180;
    private static final float OUTSIDE_LINE_PIXELS = 40f;

    private SourceSelectionViewInstrumentation() { }

    static void verify(Instrumentation instrumentation) {
        instrumentation.runOnMainSync(() -> {
            List<String> submitted = new ArrayList<>();
            SourceSelectionView manual = view(instrumentation, "品牌：甲店\n商品：牛奶", WIDE_WIDTH_PIXELS, submitted);
            Layout manualLayout = manual.getLayout();
            drag(manual, x(manual, manualLayout.getPrimaryHorizontal(3)), y(manual, 0),
                    endX(manual, 0), endX(manual, 0));
            equal("甲店", submitted.get(0));
            equal("甲店", manual.selectedText());

            String text = "商品原文自动折行必须能够选择每行最后一个字并且保留下一行的内容";
            submitted.clear();
            SourceSelectionView wrapped = view(instrumentation, text, WRAP_WIDTH_PIXELS, submitted);
            Layout wrappedLayout = wrapped.getLayout();
            if (wrappedLayout.getLineCount() < 2) {
                throw new AssertionError("测试文字必须发生自动折行");
            }
            int visibleEnd = wrappedLayout.getLineVisibleEnd(0);
            drag(wrapped, x(wrapped, 0), y(wrapped, 0), endX(wrapped, 0), endX(wrapped, 0));
            equal(text.substring(0, visibleEnd), submitted.get(0));
            // 从行尾反向拖选，仍需包含末字。
            submitted.clear();
            drag(wrapped, endX(wrapped, 0), y(wrapped, 0), x(wrapped, 0), x(wrapped, 0));
            equal(text.substring(0, visibleEnd), submitted.get(0));

            submitted.clear();
            SourceSelectionView release = view(instrumentation, "商品：牛奶", WIDE_WIDTH_PIXELS, submitted);
            drag(release, x(release, 0), y(release, 0),
                    x(release, release.getLayout().getPrimaryHorizontal(3)), endX(release, 0));
            equal("商品：牛奶", submitted.get(0));
            if (submitted.size() != 1) {
                throw new AssertionError("松手只能提交一次");
            }

            submitted.clear();
            SourceSelectionView emoji = view(instrumentation, "店🍵\n商品", WIDE_WIDTH_PIXELS, submitted);
            drag(emoji, x(emoji, emoji.getLayout().getPrimaryHorizontal(1)), y(emoji, 0),
                    endX(emoji, 0), endX(emoji, 0));
            equal("🍵", submitted.get(0));

            submitted.clear();
            SourceSelectionView blank = view(instrumentation, "甲\n\n乙", WIDE_WIDTH_PIXELS, submitted);
            drag(blank, x(blank, 0), y(blank, 1), x(blank, 100), x(blank, 100));
            if (!submitted.isEmpty()) {
                throw new AssertionError("空行拖选不应插入下一行文字");
            }
        });
    }

    private static SourceSelectionView view(Instrumentation instrumentation, String text, int width,
            List<String> submitted) {
        FrameLayout parent = new FrameLayout(instrumentation.getTargetContext());
        SourceSelectionView view = new SourceSelectionView(instrumentation.getTargetContext(), text,
                new SourceSelectionView.Listener() {
                    @Override
                    public void onSelectionStarted() { }

                    @Override
                    public void onSelectionFinished(String selected) {
                        submitted.add(selected);
                    }
                });
        parent.addView(view);
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        view.layout(0, 0, width, view.getMeasuredHeight());
        return view;
    }

    private static float x(SourceSelectionView view, float horizontal) {
        return view.getTotalPaddingLeft() + horizontal;
    }

    private static float y(SourceSelectionView view, int line) {
        return view.getTotalPaddingTop()
                + (view.getLayout().getLineTop(line) + view.getLayout().getLineBottom(line)) / 2f;
    }

    private static float endX(SourceSelectionView view, int line) {
        return x(view, view.getLayout().getLineRight(line) + OUTSIDE_LINE_PIXELS);
    }

    private static void drag(SourceSelectionView view, float startX, float y, float moveX, float releaseX) {
        long start = SystemClock.uptimeMillis();
        event(view, start, start, MotionEvent.ACTION_DOWN, startX, y);
        event(view, start, start + 20L, MotionEvent.ACTION_MOVE, moveX, y);
        event(view, start, start + 40L, MotionEvent.ACTION_UP, releaseX, y);
    }

    private static void event(SourceSelectionView view, long downTime, long time, int action, float x, float y) {
        MotionEvent event = MotionEvent.obtain(downTime, time, action, x, y, 0);
        try {
            view.onTouchEvent(event);
        } finally {
            event.recycle();
        }
    }

    private static void equal(String expected, String actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError("Expected [" + expected + "] but got [" + actual + "]");
        }
    }
}
