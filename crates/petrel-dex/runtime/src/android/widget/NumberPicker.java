// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.text.Spanned;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import java.util.Locale;
import petrel.Looks;

/** A wheel of numbers or words. Between moves the chosen one is always exactly in the middle. */
public class NumberPicker extends LinearLayout {
    public interface OnValueChangeListener {
        void onValueChange(NumberPicker picker, int oldVal, int newVal);
    }

    public interface OnScrollListener {
        int SCROLL_STATE_IDLE = 0, SCROLL_STATE_TOUCH_SCROLL = 1, SCROLL_STATE_FLING = 2;
        void onScrollStateChange(NumberPicker view, int scrollState);
    }

    public interface Formatter {
        String format(int value);
    }

    private static final Formatter TWO = value -> value < 10 && value >= 0 ? "0" + value : String.valueOf(value);
    private static final int[] LOOK = {android.R.attr.solidColor};

    private final EditText input;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Scroller scroller;
    private final int row, slop, fast, top;
    private int min, max, value, solid, ink, lineInk, lineHeight, state;
    private boolean wraps, wantsWrap = true;
    private String[] words;
    /** The texts around the middle, so that none is made while the wheel turns. */
    private final String[] near = new String[9];
    private int nearOf = Integer.MIN_VALUE;
    private Formatter formatter;
    private OnValueChangeListener listener;
    private OnScrollListener scrolls;
    /** How far the chosen one is from the middle. */
    private int shift, lastY;
    private float downY;
    private boolean dragged, held;
    private long pace = 300;
    private VelocityTracker speed;
    private Runnable repeat;

    public NumberPicker(Context context) { this(context, null); }
    public NumberPicker(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.numberPickerStyle); }
    public NumberPicker(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public NumberPicker(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, defStyleAttr, defStyleRes);
        solid = a.getColor(0, 0);
        a.recycle();
        setWillNotDraw(false);
        setFocusable(true);
        setVerticalFadingEdgeEnabled(false);
        row = Looks.dp(44);
        ViewConfiguration how = ViewConfiguration.get(context);
        slop = how.getScaledTouchSlop();
        fast = how.getScaledMinimumFlingVelocity();
        top = how.getScaledMaximumFlingVelocity() / 4;
        scroller = new Scroller(context);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(Looks.dp(20));
        ink = Looks.color(context, android.R.attr.textColorPrimary, 0xff1d2024);
        lineInk = Looks.faint(Looks.accent(context), 0.6f);
        lineHeight = Math.max(1, Looks.dp(1.5f));
        input = new EditText(context);
        input.setBackground(null);
        input.setPadding(0, 0, 0, 0);
        input.setGravity(Gravity.CENTER);
        input.setSingleLine(true);
        input.setTextSize(TypedValue.COMPLEX_UNIT_PX, paint.getTextSize());
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setImeOptions(EditorInfo.IME_ACTION_DONE);
        input.setVisibility(INVISIBLE);
        input.setFilters(new InputFilter[] {this::filter});
        input.setOnEditorActionListener((view, action, event) -> {
            typed();
            return true;
        });
        input.setOnFocusChangeListener((view, has) -> { if (!has) typed(); });
        addView(input, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    public static final Formatter getTwoDigitFormatter() { return TWO; }

    // ---- Size

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        int wide = input.getMeasuredWidth(), high = input.getMeasuredHeight(), x = (getWidth() - wide) / 2, y = (getHeight() - high) / 2;
        input.layout(x, y, x + wide, y + high);
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        float widest = 0;
        if (words != null) for (String word : words) widest = Math.max(widest, paint.measureText(word));
        else widest = Math.max(paint.measureText(text(max)), paint.measureText(text(min)));
        int wide = Math.max((int) Math.ceil(widest) + Looks.dp(24), Looks.dp(64)) + getPaddingLeft() + getPaddingRight();
        int high = row * 4 + getPaddingTop() + getPaddingBottom();
        setMeasuredDimension(resolveSizeAndState(Math.max(wide, getSuggestedMinimumWidth()), widthMeasureSpec, 0),
            resolveSizeAndState(Math.max(high, getSuggestedMinimumHeight()), heightMeasureSpec, 0));
        input.measure(MeasureSpec.makeMeasureSpec(getMeasuredWidth(), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(row, MeasureSpec.EXACTLY));
    }

    // ---- The finger

    @Override public boolean onInterceptTouchEvent(MotionEvent event) {
        if (!isEnabled()) return false;
        if (event.getActionMasked() != MotionEvent.ACTION_DOWN) return dragged;
        return !(input.getVisibility() == VISIBLE && Math.abs(event.getY() - getHeight() / 2f) < row / 2f) && take(event);
    }

    private boolean take(MotionEvent event) {
        hideInput();
        downY = event.getY();
        lastY = (int) downY;
        held = !scroller.isFinished();
        scroller.abortAnimation();
        dragged = false;
        stopRepeat();
        int side = side(downY);
        if (!held && side != 0) {
            repeat = new Runnable() {
                @Override public void run() {
                    held = true;
                    turn(side, 120);
                    postDelayed(this, pace);
                }
            };
            postDelayed(repeat, ViewConfiguration.getLongPressTimeout());
        }
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
        return true;
    }

    /** -1 above the middle, 1 below it. */
    private int side(float y) {
        float away = y - getHeight() / 2f;
        return away < -row / 2f ? -1 : away > row / 2f ? 1 : 0;
    }

    private void stopRepeat() {
        if (repeat != null) removeCallbacks(repeat);
        repeat = null;
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) return false;
        if (speed == null) speed = VelocityTracker.obtain();
        speed.addMovement(event);
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                take(event);
                break;
            case MotionEvent.ACTION_MOVE:
                int y = (int) event.getY();
                if (!dragged) {
                    if (Math.abs(y - downY) <= slop) break;
                    dragged = true;
                    lastY = y;
                    stopRepeat();
                    state(OnScrollListener.SCROLL_STATE_TOUCH_SCROLL);
                    break;
                }
                scrollBy(0, y - lastY);
                lastY = y;
                break;
            case MotionEvent.ACTION_UP:
                stopRepeat();
                if (dragged) {
                    speed.computeCurrentVelocity(1000, top);
                    fling((int) speed.getYVelocity());
                } else if (!held) {
                    int side = side(event.getY());
                    if (side != 0) turn(side, 250);
                    else performClick();
                } else {
                    settle();
                }
                endTouch();
                break;
            case MotionEvent.ACTION_CANCEL:
                stopRepeat();
                settle();
                endTouch();
                break;
            default:
        }
        return true;
    }

    private void endTouch() {
        dragged = held = false;
        if (speed != null) speed.recycle();
        speed = null;
    }

    private void state(int now) {
        if (state == now) return;
        state = now;
        if (scrolls != null) scrolls.onScrollStateChange(this, now);
    }

    private void fling(int velocity) {
        if (Math.abs(velocity) < fast) {
            settle();
            return;
        }
        scroller.fling(0, 0, 0, velocity, 0, 0, Integer.MIN_VALUE, Integer.MAX_VALUE);
        int way = scroller.getFinalY(), steps = Math.round((shift + way) / (float) row);
        if (!wraps) steps = Math.max(value - max, Math.min(value - min, steps));
        int exact = steps * row - shift;
        if (exact == 0) {
            scroller.abortAnimation();
            settle();
            return;
        }
        if (Math.abs(way) > Math.abs(exact) * 3 / 2) scroller.startScroll(0, 0, 0, exact, 400);
        else scroller.setFinalY(exact);
        run(OnScrollListener.SCROLL_STATE_FLING);
    }

    private void run(int state) {
        lastRun = 0;
        state(state);
        postInvalidateOnAnimation();
    }

    private int lastRun;

    /** Into the middle. */
    private void settle() {
        if (shift == 0) {
            state(OnScrollListener.SCROLL_STATE_IDLE);
            return;
        }
        scroller.startScroll(0, 0, 0, -shift, 200);
        lastRun = 0;
        postInvalidateOnAnimation();
    }

    private void turn(int by, int time) {
        if (!wraps && (by > 0 ? value >= max : value <= min)) return;
        if (!scroller.isFinished()) finish();
        scroller.startScroll(0, 0, 0, -by * row - shift, time);
        run(OnScrollListener.SCROLL_STATE_FLING);
    }

    private void finish() {
        int rest = scroller.getFinalY() - lastRun;
        scroller.abortAnimation();
        lastRun = 0;
        scrollBy(0, rest);
    }

    @Override public void computeScroll() {
        if (scroller.isFinished()) return;
        boolean goes = scroller.computeScrollOffset();
        int now = scroller.getCurrY(), by = now - lastRun;
        lastRun = now;
        if (by != 0) scrollBy(0, by);
        if (goes && !scroller.isFinished()) postInvalidateOnAnimation();
        else if (shift != 0) settle();
        else state(OnScrollListener.SCROLL_STATE_IDLE);
    }

    @Override public void scrollBy(int x, int y) {
        shift += y;
        if (!wraps && (shift > 0 && value <= min || shift < 0 && value >= max)) shift = 0;
        while (shift > row / 2) {
            shift -= row;
            step(-1);
            if (!wraps && value <= min && shift > 0) shift = 0;
        }
        while (shift < -row / 2) {
            shift += row;
            step(1);
            if (!wraps && value >= max && shift < 0) shift = 0;
        }
        invalidate();
    }

    private void step(int by) { set(value + by, true); }

    private int around(int v) {
        if (v >= min && v <= max) return v;
        if (!wraps) return v > max ? max : min;
        int count = max - min + 1;
        return min + ((v - min) % count + count) % count;
    }

    private void set(int next, boolean tells) {
        next = around(next);
        if (next == value) return;
        int old = value;
        value = next;
        if (tells && listener != null) listener.onValueChange(this, old, next);
        invalidate();
    }

    // ---- Keys and typing

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();
        if ((code == KeyEvent.KEYCODE_DPAD_DOWN || code == KeyEvent.KEYCODE_DPAD_UP) && isEnabled()) {
            int by = code == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : -1;
            if (wraps || (by > 0 ? value < max : value > min)) {
                if (event.getAction() == KeyEvent.ACTION_DOWN) {
                    hideInput();
                    turn(by, 150);
                }
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override public boolean performClick() {
        if (super.performClick()) return true;
        showInput();
        return true;
    }

    @Override public boolean performLongClick() {
        if (!super.performLongClick()) showInput();
        return true;
    }

    private void showInput() {
        if (words != null || getDescendantFocusability() == FOCUS_BLOCK_DESCENDANTS || !input.isFocusable()) return;
        input.setText(text(value));
        input.setVisibility(VISIBLE);
        input.requestFocus();
        input.selectAll();
        manager().showSoftInput(input, 0);
        invalidate();
    }

    private InputMethodManager manager() { return (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE); }

    private void hideInput() { if (input.getVisibility() == VISIBLE) typed(); }

    /** What was written becomes the value. */
    private void typed() {
        if (input.getVisibility() != VISIBLE) return;
        input.setVisibility(INVISIBLE);
        manager().hideSoftInputFromWindow(getWindowToken(), 0);
        try {
            int wanted = Integer.parseInt(input.getText().toString().trim());
            set(Math.max(min, Math.min(max, wanted)), true);
        } catch (NumberFormatException e) {
            // Nothing that counts: the old value stays.
        }
        invalidate();
    }

    private CharSequence filter(CharSequence source, int start, int end, Spanned to, int from, int until) {
        String all = to.subSequence(0, from) + source.subSequence(start, end).toString() + to.subSequence(until, to.length());
        if (all.isEmpty() || all.equals("-") || all.equals(text(value))) return null;
        try {
            return Integer.parseInt(all) > max || all.length() > Math.max(String.valueOf(max).length(), text(max).length()) ? "" : null;
        } catch (NumberFormatException e) {
            return "";
        }
    }

    // ---- What it holds

    @Override public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (input != null) input.setEnabled(enabled);
        invalidate();
    }

    public void setOnValueChangedListener(OnValueChangeListener onValueChangedListener) { listener = onValueChangedListener; }
    public void setOnScrollListener(OnScrollListener onScrollListener) { scrolls = onScrollListener; }

    public void setFormatter(Formatter formatter) {
        if (formatter == this.formatter) return;
        this.formatter = formatter;
        again();
    }

    private void again() {
        nearOf = Integer.MIN_VALUE;
        invalidate();
    }

    public void setValue(int value) {
        scroller.abortAnimation();
        shift = 0;
        set(value, false);
        again();
    }

    public boolean getWrapSelectorWheel() { return wraps; }

    public void setWrapSelectorWheel(boolean wrapSelectorWheel) {
        wantsWrap = wrapSelectorWheel;
        wrap();
    }

    /** A wheel with few things on it would show some of them twice. */
    private void wrap() {
        wraps = wantsWrap && max - min >= 4;
        again();
    }

    public void setOnLongPressUpdateInterval(long intervalMillis) { pace = Math.max(20, intervalMillis); }
    public int getValue() { return value; }
    public int getMinValue() { return min; }

    public void setMinValue(int minValue) {
        if (min == minValue) return;
        if (minValue < 0) throw new IllegalArgumentException("minValue must be >= 0");
        min = minValue;
        if (min > value) value = min;
        wrap();
        requestLayout();
    }

    public int getMaxValue() { return max; }

    public void setMaxValue(int maxValue) {
        if (max == maxValue) return;
        if (maxValue < 0) throw new IllegalArgumentException("maxValue must be >= 0");
        max = maxValue;
        if (max < value) value = max;
        wrap();
        requestLayout();
    }

    public String[] getDisplayedValues() { return words; }

    public void setDisplayedValues(String[] displayedValues) {
        if (words == displayedValues) return;
        words = displayedValues;
        requestLayout();
        again();
    }

    public CharSequence getDisplayedValueForCurrentSelection() { return text(value); }
    public void setSelectionDividerHeight(int height) { lineHeight = height; invalidate(); }
    public int getSelectionDividerHeight() { return lineHeight; }

    public void setTextColor(int color) {
        ink = color;
        input.setTextColor(color);
        invalidate();
    }

    public int getTextColor() { return ink; }

    public void setTextSize(float size) {
        paint.setTextSize(size);
        input.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
        requestLayout();
        invalidate();
    }

    public float getTextSize() { return paint.getTextSize(); }

    private String text(int v) {
        if (words != null) return v - min < words.length && v >= min ? words[v - min] : "";
        return formatter != null ? formatter.format(v) : String.format(Locale.getDefault(), "%d", v);
    }

    // ---- Drawing

    @Override public int getSolidColor() { return solid; }
    @Override protected int computeVerticalScrollOffset() { return (value - min) * row - shift; }
    @Override protected int computeVerticalScrollRange() { return (max - min + 1) * row; }
    @Override protected int computeVerticalScrollExtent() { return getHeight(); }
    @Override protected float getTopFadingEdgeStrength() { return 0.9f; }
    @Override protected float getBottomFadingEdgeStrength() { return 0.9f; }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        stopRepeat();
        if (!scroller.isFinished()) finish();
        shift = 0;
    }

    @Override protected void onDraw(Canvas canvas) {
        int middle = getHeight() / 2, half = near.length / 2;
        if (nearOf != value) {
            for (int i = 0; i < near.length; i++) {
                int v = value + i - half;
                near[i] = wraps || v >= min && v <= max ? text(around(v)) : null;
            }
            nearOf = value;
        }
        float x = getWidth() / 2f, base = middle - (paint.ascent() + paint.descent()) / 2, dim = isEnabled() ? 1 : 0.4f;
        boolean typing = input.getVisibility() == VISIBLE;
        for (int i = 0; i < near.length; i++) {
            float away = (i - half) * row + shift, part = Math.abs(away) / (getHeight() / 2f + 1);
            if (near[i] == null || part > 1.3f || typing && i == half) continue;
            paint.setColor(Looks.faint(ink, Math.max(0.08f, 1 - Math.min(1, part) * 0.85f) * dim));
            canvas.drawText(near[i], x, base + away, paint);
        }
        paint.setColor(lineInk);
        float side = Looks.dp(6);
        canvas.drawRect(side, middle - row / 2f - lineHeight, getWidth() - side, middle - row / 2f, paint);
        canvas.drawRect(side, middle + row / 2f, getWidth() - side, middle + row / 2f + lineHeight, paint);
    }

    @Override public CharSequence getAccessibilityClassName() { return "android.widget.NumberPicker"; }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setText(text(value));
        info.setScrollable(true);
        if (wraps || value < max) info.addAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD);
        if (wraps || value > min) info.addAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD);
    }

    @Override public boolean performAccessibilityAction(int action, Bundle arguments) {
        if (super.performAccessibilityAction(action, arguments)) return true;
        boolean on = action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD;
        if (!isEnabled() || !on && action != AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) return false;
        turn(on ? 1 : -1, 200);
        return true;
    }
}
