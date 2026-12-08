package cn.local.jiyibi;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 类别弹窗的主题标题、滚动内容与并排实体操作按钮。 */
final class CategoryDialog {
    private final Activity activity;
    private final Panel panel;
    private final AlertDialog dialog;
    private EditText titleEditor;
    private ImageButton editButton;

    CategoryDialog(Activity activity, String title) {
        this.activity = activity;
        panel = new Panel(activity, title);
        dialog = new AlertDialog.Builder(activity).setView(panel).create();
    }

    LinearLayout content() {
        return panel.content;
    }

    void message(String message) {
        BlueUi.appendText(panel.content, message, 14, BlueUi.SUB, false, 0);
    }

    Button action(String label, boolean primary, boolean destructive, Runnable action) {
        Button button = BlueUi.button(activity, label, primary, action);
        int textColor = destructive ? BlueUi.DANGER : primary ? 0xFFFFFFFF : BlueUi.DEEP_BLUE;
        int[] disabled = new int[]{-android.R.attr.state_enabled};
        button.setTextColor(new ColorStateList(new int[][]{disabled, new int[]{}},
                new int[]{BlueUi.SUB, textColor}));
        StateListDrawable surface = new StateListDrawable();
        surface.addState(disabled, BlueUi.round(activity, BlueUi.BORDER, 20));
        surface.addState(new int[]{}, BlueUi.round(activity, primary ? BlueUi.BLUE : BlueUi.PALE_BLUE, 20));
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22607D94), surface,
                BlueUi.round(activity, 0xFFFFFFFF, 20)));
        return button;
    }

    void actionRow(Button... buttons) {
        LinearLayout row = BlueUi.row(activity);
        row.setBaselineAligned(false);
        for (int index = 0; index < buttons.length; index++) {
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            if (index > 0) {
                params.setMarginStart(BlueUi.dp(activity, 8));
            }
            row.addView(buttons[index], params);
        }
        panel.footer.addView(row, BlueUi.below(activity, panel.footer.getChildCount() == 0 ? 0 : 8));
    }

    void setCancelable(boolean cancelable) {
        dialog.setCancelable(cancelable);
    }

    EditText makeTitleEditable() {
        if (titleEditor != null) {
            return titleEditor;
        }
        titleEditor = new EditText(activity);
        titleEditor.setText(panel.title.getText());
        titleEditor.setTextSize(20);
        titleEditor.setTypeface(null, Typeface.BOLD);
        titleEditor.setTextColor(BlueUi.DEEP_BLUE);
        titleEditor.setSingleLine(true);
        titleEditor.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        titleEditor.setImeOptions(EditorInfo.IME_ACTION_DONE);
        titleEditor.setContentDescription("编辑类别名称");
        titleEditor.setMinHeight(BlueUi.dp(activity, 48));
        int padding = BlueUi.dp(activity, 8);
        titleEditor.setPadding(padding, padding, padding, padding);
        titleEditor.setBackground(BlueUi.round(activity, BlueUi.PALE_BLUE, 10));
        titleEditor.setVisibility(View.GONE);
        panel.titleArea.addView(titleEditor, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_VERTICAL));
        panel.title.setMinHeight(BlueUi.dp(activity, 48));
        panel.title.setGravity(Gravity.CENTER_VERTICAL);
        panel.title.setOnClickListener(view -> beginTitleEdit());

        editButton = new ImageButton(activity);
        editButton.setImageResource(R.drawable.ic_edit);
        editButton.setImageTintList(new ColorStateList(new int[][]{
                new int[]{-android.R.attr.state_enabled}, new int[]{}}, new int[]{BlueUi.SUB, BlueUi.DEEP_BLUE}));
        editButton.setContentDescription("编辑类别名称");
        editButton.setTooltipText("编辑类别名称");
        int iconPadding = BlueUi.dp(activity, 12);
        editButton.setPadding(iconPadding, iconPadding, iconPadding, iconPadding);
        editButton.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22607D94),
                BlueUi.round(activity, BlueUi.PALE_BLUE, 12), BlueUi.round(activity, 0xFFFFFFFF, 12)));
        editButton.setOnClickListener(view -> beginTitleEdit());
        LinearLayout.LayoutParams editParams = new LinearLayout.LayoutParams(
                BlueUi.dp(activity, 48), BlueUi.dp(activity, 48));
        editParams.setMarginStart(BlueUi.dp(activity, 8));
        panel.header.addView(editButton, editParams);
        return titleEditor;
    }

    private void beginTitleEdit() {
        if (titleEditor == null || !titleEditor.isEnabled()) {
            return;
        }
        boolean entering = titleEditor.getVisibility() != View.VISIBLE;
        panel.title.setVisibility(View.GONE);
        titleEditor.setVisibility(View.VISIBLE);
        titleEditor.requestFocus();
        if (entering) {
            titleEditor.selectAll();
        }
        editButton.setSelected(true);
        editButton.setStateDescription("正在编辑类别名称");
        Window window = dialog.getWindow();
        if (window != null) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
        }
        titleEditor.post(() -> {
            if (dialog.isShowing() && titleEditor.hasFocus()) {
                InputMethodManager keyboard = activity.getSystemService(InputMethodManager.class);
                if (keyboard != null) {
                    keyboard.showSoftInput(titleEditor, InputMethodManager.SHOW_IMPLICIT);
                }
            }
        });
    }

    void setTitleEditingEnabled(boolean enabled) {
        titleEditor.setEnabled(enabled);
        editButton.setEnabled(enabled);
        panel.title.setEnabled(enabled);
    }

    void finishTitleEdit(String savedTitle) {
        hideKeyboard();
        panel.title.setText(savedTitle);
        titleEditor.setText(savedTitle);
        titleEditor.setError(null);
        titleEditor.clearFocus();
        titleEditor.setVisibility(View.GONE);
        panel.title.setVisibility(View.VISIBLE);
        editButton.setSelected(false);
        editButton.setStateDescription(null);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setTitle(savedTitle);
        }
    }

    void show() {
        if (activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            int width = Math.min(activity.getResources().getDisplayMetrics().widthPixels - BlueUi.dp(activity, 32),
                    BlueUi.dp(activity, 480));
            window.setBackgroundDrawableResource(android.R.color.transparent);
            window.setLayout(Math.max(0, width), ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            window.setTitle(panel.title.getText());
        }
    }

    void dismiss() {
        hideKeyboard();
        dialog.dismiss();
    }

    private void hideKeyboard() {
        InputMethodManager keyboard = activity.getSystemService(InputMethodManager.class);
        if (keyboard != null) {
            keyboard.hideSoftInputFromWindow(panel.getWindowToken(), 0);
        }
    }

    @SuppressLint("ViewConstructor")
    private static final class Panel extends LinearLayout {
        private final TextView title;
        private final LinearLayout header;
        private final FrameLayout titleArea;
        private final LimitedScrollView scroll;
        private final LinearLayout content;
        private final LinearLayout footer;

        private Panel(Context context, String heading) {
            super(context);
            setOrientation(VERTICAL);
            int padding = BlueUi.dp(context, 20);
            setPadding(padding, padding, padding, padding);
            setBackground(BlueUi.round(context, BlueUi.CARD, BlueUi.CARD_RADIUS_DP));
            title = BlueUi.text(context, heading, 20, BlueUi.DEEP_BLUE, true);
            title.setAccessibilityHeading(true);
            header = BlueUi.row(context);
            titleArea = new FrameLayout(context);
            titleArea.addView(title, new FrameLayout.LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER_VERTICAL));
            header.addView(titleArea, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
            addView(header, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
            scroll = new LimitedScrollView(context);
            content = BlueUi.column(context);
            scroll.addView(content);
            addView(scroll, BlueUi.below(context, 12));
            footer = BlueUi.column(context);
            addView(footer, BlueUi.below(context, 16));
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int width = Math.max(0, MeasureSpec.getSize(widthMeasureSpec) - getPaddingLeft() - getPaddingRight());
            int childWidth = MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY);
            int freeHeight = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
            header.measure(childWidth, freeHeight);
            footer.measure(childWidth, freeHeight);
            int height = MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED
                    ? getResources().getDisplayMetrics().heightPixels : MeasureSpec.getSize(heightMeasureSpec);
            scroll.maximumHeight = Math.max(0, height - getPaddingTop() - getPaddingBottom()
                    - header.getMeasuredHeight() - footer.getMeasuredHeight() - BlueUi.dp(getContext(), 28));
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        }
    }

    private static final class LimitedScrollView extends ScrollView {
        private int maximumHeight = Integer.MAX_VALUE;

        private LimitedScrollView(Context context) {
            super(context);
            setClipToPadding(false);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int height = MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED
                    ? maximumHeight : Math.min(maximumHeight, MeasureSpec.getSize(heightMeasureSpec));
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.AT_MOST));
        }
    }
}
