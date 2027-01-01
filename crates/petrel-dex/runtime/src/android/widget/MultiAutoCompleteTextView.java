// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.text.Editable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.util.AttributeSet;

public class MultiAutoCompleteTextView extends AutoCompleteTextView {
    public interface Tokenizer {
        int findTokenStart(CharSequence text, int cursor);
        int findTokenEnd(CharSequence text, int cursor);
        CharSequence terminateToken(CharSequence text);
    }

    public static class CommaTokenizer implements Tokenizer {
        @Override public int findTokenStart(CharSequence text, int cursor) {
            int at = cursor;
            while (at > 0 && text.charAt(at - 1) != ',') at--;
            while (at < cursor && text.charAt(at) == ' ') at++;
            return at;
        }

        @Override public int findTokenEnd(CharSequence text, int cursor) {
            int at = cursor, end = text.length();
            while (at < end && text.charAt(at) != ',') at++;
            return at;
        }

        @Override public CharSequence terminateToken(CharSequence text) {
            int end = text.length();
            while (end > 0 && text.charAt(end - 1) == ' ') end--;
            if (end > 0 && text.charAt(end - 1) == ',') return text;
            if (!(text instanceof Spanned)) return text + ", ";
            SpannableString out = new SpannableString(text + ", ");
            TextUtils.copySpansFrom((Spanned) text, 0, text.length(), Object.class, out, 0);
            return out;
        }
    }

    private Tokenizer tokenizer;

    public MultiAutoCompleteTextView(Context context) { this(context, null); }
    public MultiAutoCompleteTextView(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.autoCompleteTextViewStyle); }
    public MultiAutoCompleteTextView(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }
    public MultiAutoCompleteTextView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) { super(context, attrs, defStyleAttr, defStyleRes); }

    public void setTokenizer(Tokenizer t) { tokenizer = t; }

    @Override protected void performFiltering(CharSequence text, int keyCode) {
        if (enoughToFilter()) {
            int end = getSelectionEnd();
            performFiltering(text, tokenizer.findTokenStart(text, end), end, keyCode);
        } else {
            dismissDropDown();
            if (getFilter() != null) getFilter().filter(null);
        }
    }

    @Override public boolean enoughToFilter() {
        int end = getSelectionEnd();
        return end >= 0 && tokenizer != null && end - tokenizer.findTokenStart(getText(), end) >= getThreshold();
    }

    /** Each part is looked at by itself, from the last to the first. */
    @Override public void performValidation() {
        Validator validator = getValidator();
        if (validator == null || tokenizer == null) return;
        Editable text = getText();
        int at = text.length();
        while (at > 0) {
            int start = tokenizer.findTokenStart(text, at), end = tokenizer.findTokenEnd(text, start);
            CharSequence part = text.subSequence(start, end);
            if (TextUtils.isEmpty(part)) text.replace(start, at, "");
            else if (!validator.isValid(part)) text.replace(start, at, tokenizer.terminateToken(validator.fixText(part)));
            at = start;
        }
    }

    protected void performFiltering(CharSequence text, int start, int end, int keyCode) { getFilter().filter(text.subSequence(start, end), this); }

    @Override protected void replaceText(CharSequence text) {
        clearComposingText();
        int end = getSelectionEnd(), start = tokenizer.findTokenStart(getText(), end);
        getText().replace(start, end, tokenizer.terminateToken(text));
    }

    @Override public CharSequence getAccessibilityClassName() { return "android.widget.MultiAutoCompleteTextView"; }
}
