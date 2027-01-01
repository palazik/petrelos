// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.graphics.Rect;
import android.text.Editable;
import android.text.InputFilter;
import android.text.Spannable;
import android.text.Spanned;
import android.text.TextWatcher;
import android.util.AttributeSet;
import android.view.KeyEvent;

/** Two fields that one set of keys writes into: the letters and the digits on them. */
@Deprecated
public class DialerFilter extends RelativeLayout {
    public static final int DIGITS_AND_LETTERS = 1, DIGITS_AND_LETTERS_NO_DIGITS = 2, DIGITS_AND_LETTERS_NO_LETTERS = 3, DIGITS_ONLY = 4, LETTERS_ONLY = 5;

    EditText mLetters, mDigits;
    private int mode = DIGITS_AND_LETTERS;
    private final boolean keys;

    public DialerFilter(Context context) { this(context, null); }

    public DialerFilter(Context context, AttributeSet attrs) {
        super(context, attrs);
        keys = getResources().getConfiguration().keyboard == android.content.res.Configuration.KEYBOARD_QWERTY;
    }

    @Override protected void onFinishInflate() {
        super.onFinishInflate();
        InputFilter[] large = {new InputFilter.AllCaps()};
        mLetters = findViewById(android.R.id.hint);
        if (mLetters == null) throw new IllegalStateException("DialerFilter must have a child EditText named hint");
        mLetters.setFilters(large);
        mDigits = findViewById(android.R.id.primary);
        if (mDigits == null) throw new IllegalStateException("DialerFilter must have a child EditText named primary");
        mDigits.setFilters(new InputFilter[] {DialerFilter::digits});
        for (EditText one : new EditText[] {mLetters, mDigits}) {
            one.setMovementMethod(null);
            one.setCursorVisible(false);
            one.setFocusable(false);
        }
        setMode(DIGITS_AND_LETTERS);
    }

    private static CharSequence digits(CharSequence source, int start, int end, Spanned dest, int from, int to) {
        StringBuilder out = new StringBuilder();
        for (int i = start; i < end; i++) {
            char c = source.charAt(i);
            if (c >= '0' && c <= '9' || "*#+,;/().- ".indexOf(c) >= 0) out.append(c);
        }
        return out.length() == end - start ? null : out;
    }

    @Override protected void onFocusChanged(boolean focused, int direction, Rect previouslyFocusedRect) {
        super.onFocusChanged(focused, direction, previouslyFocusedRect);
        invalidate();
    }

    public boolean isQwertyKeyboard() { return keys; }

    private boolean letters() { return mode != DIGITS_ONLY && mode != DIGITS_AND_LETTERS_NO_LETTERS; }
    private boolean numbers() { return mode != LETTERS_ONLY && mode != DIGITS_AND_LETTERS_NO_DIGITS; }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        boolean handled = false;
        if (keyCode == KeyEvent.KEYCODE_DEL) {
            if (letters()) handled = back(mLetters);
            if (numbers()) handled |= back(mDigits);
        } else if (!KeyEvent.isModifierKey(keyCode) && event.getUnicodeChar() > ' ') {
            char letter = (char) event.getUnicodeChar(), digit = Character.isDigit(letter) ? letter : event.getNumber();
            if (letters()) handled = put(mLetters, letter);
            if (numbers() && digit != 0) handled |= put(mDigits, digit);
        }
        return handled || super.onKeyDown(keyCode, event);
    }

    private static boolean back(EditText field) {
        int length = field.length();
        if (length > 0) field.getText().delete(length - 1, length);
        return length > 0;
    }

    private static boolean put(EditText field, char c) {
        field.getText().append(c);
        return true;
    }

    public int getMode() { return mode; }

    public void setMode(int newMode) {
        int old = mode;
        mode = newMode;
        mLetters.setVisibility(newMode == DIGITS_ONLY || newMode == DIGITS_AND_LETTERS_NO_LETTERS ? INVISIBLE : VISIBLE);
        mDigits.setVisibility(newMode == LETTERS_ONLY || newMode == DIGITS_AND_LETTERS_NO_DIGITS ? INVISIBLE : VISIBLE);
        if (old != newMode) onModeChange(old, newMode);
    }

    public CharSequence getLetters() { return mLetters.getVisibility() == VISIBLE ? mLetters.getText() : ""; }
    public CharSequence getDigits() { return mDigits.getVisibility() == VISIBLE ? mDigits.getText() : ""; }
    public CharSequence getFilterText() { return letters() ? getLetters() : getDigits(); }

    public void append(String text) {
        if (numbers()) mDigits.getText().append(text);
        if (letters()) mLetters.getText().append(text);
    }

    public void clearText() {
        mLetters.getText().clear();
        mDigits.getText().clear();
        setMode(DIGITS_AND_LETTERS);
    }

    private static void watch(EditText field, TextWatcher watcher) {
        Editable text = field.getText();
        ((Spannable) text).setSpan(watcher, 0, text.length(), Spannable.SPAN_INCLUSIVE_INCLUSIVE);
    }

    public void setLettersWatcher(TextWatcher watcher) { watch(mLetters, watcher); }
    public void setDigitsWatcher(TextWatcher watcher) { watch(mDigits, watcher); }
    public void setFilterWatcher(TextWatcher watcher) { if (mode != DIGITS_ONLY) setLettersWatcher(watcher); else setDigitsWatcher(watcher); }
    public void removeFilterWatcher(TextWatcher watcher) { (mode != DIGITS_ONLY ? mLetters : mDigits).getText().removeSpan(watcher); }
    protected void onModeChange(int oldMode, int newMode) {}
    @Override public CharSequence getAccessibilityClassName() { return "android.widget.DialerFilter"; }
}
