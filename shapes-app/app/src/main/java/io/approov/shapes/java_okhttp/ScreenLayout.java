// Screen column layout for Approov Shapes App Demo (using OkHttp)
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
 * The screen column: header, stage, card and action bar, top to bottom. The header and action bar take what they
 * need. The card takes what it needs too, but leaves the stage its smallest size and scrolls past that. The stage
 * gets the rest. The column is at most 480dp wide and centred, for tablets.
 */
public class ScreenLayout extends ViewGroup {
    private final int maxColumnWidth;

    public ScreenLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
        maxColumnWidth = getResources().getDimensionPixelSize(R.dimen.column_max_width);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = MeasureSpec.getSize(heightMeasureSpec);
        int column = Math.min(width - getPaddingLeft() - getPaddingRight(), maxColumnWidth);
        int columnSpec = MeasureSpec.makeMeasureSpec(column, MeasureSpec.EXACTLY);
        int unspecified = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        View header = getChildAt(0);
        StageView stage = (StageView) getChildAt(1);
        View card = getChildAt(2);
        View actions = getChildAt(3);

        header.measure(columnSpec, unspecified);
        actions.measure(columnSpec, unspecified);
        int free = Math.max(0, height - getPaddingTop() - getPaddingBottom()
                - header.getMeasuredHeight() - actions.getMeasuredHeight());
        int cardHeight = 0;
        if (card.getVisibility() != GONE) {
            int room = Math.max(0, free - stage.minimumContentHeight(column));
            card.measure(columnSpec, MeasureSpec.makeMeasureSpec(room, MeasureSpec.AT_MOST));
            cardHeight = card.getMeasuredHeight();
        }
        stage.measure(columnSpec, MeasureSpec.makeMeasureSpec(Math.max(0, free - cardHeight), MeasureSpec.EXACTLY));
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int y = getPaddingTop();
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            int x = getPaddingLeft() + (r - l - getPaddingLeft() - getPaddingRight() - child.getMeasuredWidth()) / 2;
            child.layout(x, y, x + child.getMeasuredWidth(), y + child.getMeasuredHeight());
            y += child.getMeasuredHeight();
        }
    }
}
