package cn.local.jiyibi;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.Space;
import android.widget.TextView;

import java.util.List;
import java.util.function.IntConsumer;

/** 类别选择面板：标签横向排列，空间不足时自动换行。 */
@SuppressLint("ViewConstructor")
final class CategorySelector extends LinearLayout {
    private List<String> labels = List.of();
    private int selectedPosition;
    private IntConsumer selectionListener;
    private PopupWindow popup;

    CategorySelector(Context context) {
        super(context);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setPadding(BlueUi.dp(context, 12), BlueUi.dp(context, 12),
                BlueUi.dp(context, 12), BlueUi.dp(context, 12));
        setMinimumHeight(BlueUi.dp(context, 48));
        GradientDrawable background = BlueUi.round(context, BlueUi.CARD, 12);
        background.setStroke(BlueUi.dp(context, 1), BlueUi.BORDER);
        setBackground(background);
        setFocusable(true);
        setOnClickListener(view -> showOptions());
    }

    void setLabels(List<String> options) {
        dismissOptions();
        labels = List.copyOf(options);
        setSelection(0);
    }

    void setSelection(int position) {
        if (position < 0 || position >= labels.size()) {
            return;
        }
        selectedPosition = position;
        removeAllViews();
        String label = labels.get(position);
        TextView tag = position == 0 ? BlueUi.neutralTag(getContext(), label)
                : BlueUi.categoryTag(getContext(), label);
        tag.setTextSize(14);
        tag.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(tag, new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        addView(new Space(getContext()), new LayoutParams(0, 0, 1f));
        TextView arrow = BlueUi.text(getContext(), "▾", 16, BlueUi.DEEP_BLUE, true);
        arrow.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        LayoutParams arrowParams = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        arrowParams.setMarginStart(BlueUi.dp(getContext(), 8));
        addView(arrow, arrowParams);
        setStateDescription(label + "，点击选择类别");
    }

    int getSelectedItemPosition() {
        return selectedPosition;
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return Button.class.getName();
    }

    void setOnSelectionChanged(IntConsumer listener) {
        selectionListener = listener;
    }

    private void showOptions() {
        if (labels.isEmpty() || popup != null) {
            return;
        }
        Context context = getContext();
        int inset = BlueUi.dp(context, 16);
        android.graphics.Rect visible = new android.graphics.Rect();
        getWindowVisibleDisplayFrame(visible);
        int width = Math.max(1, visible.width() - inset * 2);
        CategoryButtonFlow flow = new CategoryButtonFlow(context);
        flow.setPadding(inset, inset, inset, inset);
        for (int index = 0; index < labels.size(); index++) {
            final int position = index;
            String category = position == 0 ? null : labels.get(position);
            Button tag = BlueUi.categoryButton(context, category, labels.get(position), () -> {
                boolean changed = selectedPosition != position;
                setSelection(position);
                dismissOptions();
                if (changed && selectionListener != null) {
                    selectionListener.accept(position);
                }
            });
            BlueUi.styleCategoryButton(tag, category, position == selectedPosition);
            flow.addView(tag);
        }
        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(false);
        scroll.addView(flow);
        scroll.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        int height = Math.min(scroll.getMeasuredHeight(), Math.max(1, visible.height() / 2));
        popup = new PopupWindow(scroll, width, height, true);
        popup.setBackgroundDrawable(BlueUi.round(context, BlueUi.CARD, 18));
        popup.setElevation(BlueUi.dp(context, 8));
        popup.setOutsideTouchable(true);
        popup.setOnDismissListener(() -> popup = null);
        int[] location = new int[2];
        getLocationOnScreen(location);
        popup.showAsDropDown(this, visible.left + inset - location[0], BlueUi.dp(context, 6));
    }

    private void dismissOptions() {
        if (popup != null) {
            popup.dismiss();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        dismissOptions();
        super.onDetachedFromWindow();
    }
}
