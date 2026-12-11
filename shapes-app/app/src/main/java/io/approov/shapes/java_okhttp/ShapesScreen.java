// The screen of Approov Shapes App Demo (using OkHttp)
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

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Draws the Shapes screen: the protection meter, the stage, the result card and the action bar.
 * MainActivity makes the requests and tells this class what to show.
 */
public class ShapesScreen {
    private final Activity activity;
    private final Resources res;
    private final View protectionView;
    private final TextView protectionPath;
    private final View protectionTrack;
    private final TextView protectionNote;
    private final ViewGroup[] segments;
    private final ImageView stageGraphic;
    private final TextView stageCaption;
    private final ScrollView cardScroll;
    private final View card;
    private final TextView pill;
    private final TextView code;
    private final TextView cardTitle;
    private final TextView cardBody;
    private final View hint;
    private final TextView hintText;
    private final View foot;
    private final TextView requestIdView;
    private final SpinnerView helloSpinner;
    private final SpinnerView shapeSpinner;

    private Outcome.Graphic shownGraphic;
    private String requestId;

    public ShapesScreen(Activity activity, Runnable onHello, Runnable onShape) {
        this.activity = activity;
        res = activity.getResources();
        protectionView = activity.findViewById(R.id.protection);
        protectionPath = activity.findViewById(R.id.protectionPath);
        protectionTrack = activity.findViewById(R.id.protectionTrack);
        protectionNote = activity.findViewById(R.id.protectionNote);
        segments = new ViewGroup[] {
                activity.findViewById(R.id.segmentApiKey),
                activity.findViewById(R.id.segmentApproov),
                activity.findViewById(R.id.segmentSignature),
        };
        stageGraphic = activity.findViewById(R.id.stageGraphic);
        stageCaption = activity.findViewById(R.id.stageCaption);
        cardScroll = activity.findViewById(R.id.cardScroll);
        card = activity.findViewById(R.id.card);
        pill = activity.findViewById(R.id.pill);
        code = activity.findViewById(R.id.code);
        cardTitle = activity.findViewById(R.id.cardTitle);
        cardBody = activity.findViewById(R.id.cardBody);
        hint = activity.findViewById(R.id.hint);
        hintText = activity.findViewById(R.id.hintText);
        foot = activity.findViewById(R.id.foot);
        requestIdView = activity.findViewById(R.id.requestId);
        helloSpinner = activity.findViewById(R.id.helloSpinner);
        shapeSpinner = activity.findViewById(R.id.shapeSpinner);
        View helloButton = activity.findViewById(R.id.helloButton);
        View shapeButton = activity.findViewById(R.id.shapeButton);

        activity.findViewById(R.id.screen).setOnApplyWindowInsetsListener(ShapesScreen::applyInsets);
        helloSpinner.setColor(activity.getColor(R.color.ink));
        shapeSpinner.setColor(activity.getColor(R.color.on_action_primary));
        helloButton.setOnClickListener(view -> onHello.run());
        shapeButton.setOnClickListener(view -> onShape.run());
        // The buttons are layouts with a spinner and a label, so say they are buttons
        View.AccessibilityDelegate asButton = new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(Button.class.getName());
            }
        };
        helloButton.setAccessibilityDelegate(asButton);
        shapeButton.setAccessibilityDelegate(asButton);
        activity.findViewById(R.id.copy).setOnClickListener(view -> copyRequestId());
        showIdle();
    }

    /** Fills the protection meter for the configured shapes path. */
    public void showProtection(String path, Protection protection) {
        protectionPath.setText(res.getString(R.string.protection_path, path));
        boolean known = protection.isKnown();
        protectionTrack.setVisibility(known ? View.VISIBLE : View.GONE);
        protectionNote.setVisibility(known ? View.VISIBLE : View.GONE);
        protectionNote.setText(protection.sentence);
        protectionView.setContentDescription(known ? protection.accessibilityLabel() : "Protection: GET " + path);
        boolean[] on = { protection.apiKey, protection.approov, protection.signature };
        for (int i = 0; i < segments.length; i++) styleSegment(segments[i], i, on[i]);
    }

    /** Before the first request: the dashed outline and its caption, and no card. */
    public void showIdle() {
        showGraphic(Outcome.Graphic.IDLE, res.getString(R.string.stage_idle), false);
        stageCaption.setText(R.string.idle_caption);
        stageCaption.setVisibility(View.VISIBLE);
    }

    /** While a request is in flight: a spinner in the tapped button, the outline and "Calling <path>…". The card stays. */
    public void showLoading(boolean hello, String path) {
        (hello ? helloSpinner : shapeSpinner).start();
        showGraphic(Outcome.Graphic.IDLE, res.getString(R.string.stage_idle), shownGraphic != Outcome.Graphic.IDLE);
        stageCaption.setText(res.getString(R.string.loading_caption, path));
        stageCaption.setVisibility(View.VISIBLE);
    }

    /** Shows the result of a request on the stage and in the card. */
    public void showOutcome(Outcome outcome, boolean animate) {
        helloSpinner.stop();
        shapeSpinner.stop();
        stageCaption.setVisibility(View.GONE);
        showGraphic(outcome.graphic, stageLabel(outcome), animate);

        pill.setText(outcome.pill);
        int tone;
        switch (outcome.tone) {
            case OK: tone = R.color.status_ok; break;
            case NETWORK: tone = R.color.status_network; break;
            default: tone = R.color.status_error; break;
        }
        pill.setBackgroundTintList(ColorStateList.valueOf(activity.getColor(tone)));
        setText(code, outcome.code);
        cardTitle.setText(outcome.title);
        setText(cardBody, outcome.body);
        hint.setVisibility(outcome.hint != null ? View.VISIBLE : View.GONE);
        hintText.setText(outcome.hint);
        requestId = outcome.requestId;
        foot.setVisibility(requestId != null ? View.VISIBLE : View.GONE);
        requestIdView.setText(requestId != null
                ? res.getString(R.string.request_id, requestId.substring(0, Math.min(8, requestId.length()))) : null);

        cardScroll.scrollTo(0, 0);
        if (cardScroll.getVisibility() != View.VISIBLE || animate) {
            cardScroll.setVisibility(View.VISIBLE);
            if (animate) {
                card.setAlpha(0f);
                card.animate().alpha(1f).setDuration(120).start();
            }
        }
    }

    private String stageLabel(Outcome outcome) {
        switch (outcome.graphic) {
            case CIRCLE:
            case SQUARE:
            case TRIANGLE:
            case RECTANGLE:
                return outcome.title;
            case HELLO: return res.getString(R.string.stage_hello);
            case REJECTED: return res.getString(R.string.stage_rejected);
            case OFFLINE: return res.getString(R.string.stage_offline);
            default: return res.getString(outcome.isShape ? R.string.stage_unknown : R.string.stage_idle);
        }
    }

    // Sets the stage graphic. A new graphic enters with scale 0.92 to 1 and a fade over 180 ms, with no scale when
    // animations are off.
    private void showGraphic(Outcome.Graphic graphic, String label, boolean animate) {
        stageGraphic.setContentDescription(label);
        if (graphic == shownGraphic) return;
        shownGraphic = graphic;
        int drawable;
        switch (graphic) {
            case HELLO: drawable = R.drawable.stage_mark_hello; break;
            case CIRCLE: drawable = R.drawable.stage_circle; break;
            case SQUARE: drawable = R.drawable.stage_square; break;
            case TRIANGLE: drawable = R.drawable.stage_triangle; break;
            case RECTANGLE: drawable = R.drawable.stage_rectangle; break;
            case REJECTED: drawable = R.drawable.stage_rejected; break;
            case OFFLINE: drawable = R.drawable.stage_offline; break;
            default: drawable = R.drawable.stage_outline; break;
        }
        stageGraphic.setImageResource(drawable);
        if (!animate) return;
        float scale = SpinnerView.reduceMotion(activity) ? 1f : 0.92f;
        stageGraphic.setAlpha(0f);
        stageGraphic.setScaleX(scale);
        stageGraphic.setScaleY(scale);
        stageGraphic.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(180)
                .setInterpolator(new DecelerateInterpolator()).start();
    }

    // Filled segments are action-primary with a tick. Empty ones are surface-sunken with a hairline edge.
    // The outer ends are fully rounded and the inner corners 4dp, so the row reads as one meter.
    private void styleSegment(ViewGroup segment, int index, boolean on) {
        float inner = res.getDimension(R.dimen.meter_inner_radius);
        float outer = res.getDimension(R.dimen.meter_height) / 2;
        boolean rtl = segment.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        float left = index == 0 ? (rtl ? inner : outer) : index == 2 ? (rtl ? outer : inner) : inner;
        float right = index == 0 ? (rtl ? outer : inner) : index == 2 ? (rtl ? inner : outer) : inner;
        GradientDrawable background = new GradientDrawable();
        background.setCornerRadii(new float[] { left, left, right, right, right, right, left, left });
        background.setColor(activity.getColor(on ? R.color.action_primary : R.color.surface_sunken));
        if (!on) background.setStroke(res.getDimensionPixelSize(R.dimen.meter_line), activity.getColor(R.color.line));
        segment.setBackground(background);
        TextView label = (TextView) segment.getChildAt(0);
        label.setTextColor(activity.getColor(on ? R.color.on_action_primary : R.color.ink_muted));
        label.setTypeface(Typeface.create(on ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        label.setCompoundDrawablesRelativeWithIntrinsicBounds(on ? R.drawable.ic_tick : 0, 0, 0, 0);
    }

    private static void setText(TextView view, String text) {
        view.setText(text);
        view.setVisibility(text == null || text.isEmpty() ? View.GONE : View.VISIBLE);
    }

    // Copies the full request ID, for support tickets
    private void copyRequestId() {
        if (requestId == null) return;
        ClipboardManager clipboard = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText(res.getString(R.string.copy_request_id), requestId));
        String copied = res.getString(R.string.request_id_copied);
        // Android 13 and later show their own clipboard confirmation, so only announce it there
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) card.announceForAccessibility(copied);
        else Toast.makeText(activity, copied, Toast.LENGTH_SHORT).show();
    }

    // Keeps the screen inside the safe area: the status bar, the navigation bar and any display cutout
    @SuppressWarnings("deprecation")
    private static WindowInsets applyInsets(View view, WindowInsets insets) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
        } else {
            view.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
        }
        return insets;
    }
}
