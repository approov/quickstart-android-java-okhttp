// Stage view for Approov Shapes App Demo (using OkHttp)
//
// MIT License
//
// Copyright (c) 2016-present, Approov Ltd.
//
// Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation files
// (the "Software"), to deal in the Software without restriction, including without limitation the rights to use, copy, modify, merge,
// publish, distribute, sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is furnished to do so,
// subject to the following conditions:
//
// The above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.
//
// THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF
// MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR
// ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH
// THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.

package io.approov.shapes.java_okhttp;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

/**
 * The stage: the graphic and an optional caption, centred together. The graphic is 168dp when there is room and
 * shrinks to 88dp when the card is tall.
 */
public class StageView extends ViewGroup {
    private final int maxGraphic;
    private final int minGraphic;
    private final int gap;

    public StageView(Context context, AttributeSet attrs) {
        super(context, attrs);
        maxGraphic = getResources().getDimensionPixelSize(R.dimen.size_stage);
        minGraphic = getResources().getDimensionPixelSize(R.dimen.size_stage_min);
        gap = getResources().getDimensionPixelSize(R.dimen.space_3);
    }

    private View graphic() {
        return getChildAt(0);
    }

    private View caption() {
        return getChildAt(1);
    }

    private int captionHeight(int width) {
        View caption = caption();
        if (caption.getVisibility() == GONE) return 0;
        int innerWidth = Math.max(0, width - getPaddingLeft() - getPaddingRight());
        caption.measure(MeasureSpec.makeMeasureSpec(innerWidth, MeasureSpec.AT_MOST),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        return gap + caption.getMeasuredHeight();
    }

    /** The height the stage needs with its graphic at the smallest size. */
    int minimumContentHeight(int width) {
        return getPaddingTop() + getPaddingBottom() + minGraphic + captionHeight(width);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = MeasureSpec.getSize(heightMeasureSpec);
        int room = height - getPaddingTop() - getPaddingBottom() - captionHeight(width);
        int size = Math.min(Math.max(room, minGraphic), Math.min(maxGraphic, width - getPaddingLeft() - getPaddingRight()));
        graphic().measure(MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY));
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        View graphic = graphic();
        View caption = caption();
        int width = r - l;
        int captionPart = caption.getVisibility() == GONE ? 0 : gap + caption.getMeasuredHeight();
        int content = graphic.getMeasuredHeight() + captionPart;
        int y = getPaddingTop() + Math.max(0, (b - t - getPaddingTop() - getPaddingBottom() - content) / 2);
        int gx = (width - graphic.getMeasuredWidth()) / 2;
        graphic.layout(gx, y, gx + graphic.getMeasuredWidth(), y + graphic.getMeasuredHeight());
        if (caption.getVisibility() != GONE) {
            y += graphic.getMeasuredHeight() + gap;
            int cx = (width - caption.getMeasuredWidth()) / 2;
            caption.layout(cx, y, cx + caption.getMeasuredWidth(), y + caption.getMeasuredHeight());
        }
    }
}
