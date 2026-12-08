package cn.local.jiyibi;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

/** 按钮按实际文字宽度换行，长名称允许在可用宽度内换行，不压缩点击区域。 */
final class CategoryButtonFlow extends ViewGroup {
    private final int gap;

    CategoryButtonFlow(Context context) {
        super(context);
        gap = BlueUi.dp(context, 8);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int widthLimit = MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED
                ? getResources().getDisplayMetrics().widthPixels : MeasureSpec.getSize(widthMeasureSpec);
        int available = Math.max(0, widthLimit - getPaddingLeft() - getPaddingRight());
        int rowWidth = 0;
        int rowHeight = 0;
        int usedWidth = 0;
        int usedHeight = 0;
        for (int index = 0; index < getChildCount(); index++) {
            View child = getChildAt(index);
            if (child.getVisibility() == GONE) {
                continue;
            }
            child.measure(MeasureSpec.makeMeasureSpec(available, MeasureSpec.AT_MOST),
                    MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            int width = child.getMeasuredWidth();
            if (rowWidth > 0 && rowWidth + gap + width > available) {
                usedWidth = Math.max(usedWidth, rowWidth);
                usedHeight += rowHeight + gap;
                rowWidth = 0;
                rowHeight = 0;
            }
            rowWidth += (rowWidth == 0 ? 0 : gap) + width;
            rowHeight = Math.max(rowHeight, child.getMeasuredHeight());
        }
        usedWidth = Math.max(usedWidth, rowWidth);
        usedHeight += rowHeight;
        setMeasuredDimension(resolveSize(usedWidth + getPaddingLeft() + getPaddingRight(), widthMeasureSpec),
                resolveSize(usedHeight + getPaddingTop() + getPaddingBottom(), heightMeasureSpec));
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        int available = right - left - getPaddingLeft() - getPaddingRight();
        int rowWidth = 0;
        int rowHeight = 0;
        int y = getPaddingTop();
        boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        for (int index = 0; index < getChildCount(); index++) {
            View child = getChildAt(index);
            if (child.getVisibility() == GONE) {
                continue;
            }
            int width = child.getMeasuredWidth();
            int height = child.getMeasuredHeight();
            if (rowWidth > 0 && rowWidth + gap + width > available) {
                y += rowHeight + gap;
                rowWidth = 0;
                rowHeight = 0;
            }
            int offset = rowWidth == 0 ? 0 : gap;
            int x = rtl ? getWidth() - getPaddingRight() - rowWidth - offset - width
                    : getPaddingLeft() + rowWidth + offset;
            child.layout(x, y, x + width, y + height);
            rowWidth += offset + width;
            rowHeight = Math.max(rowHeight, height);
        }
    }

    @Override
    protected LayoutParams generateDefaultLayoutParams() {
        return new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
    }
}
