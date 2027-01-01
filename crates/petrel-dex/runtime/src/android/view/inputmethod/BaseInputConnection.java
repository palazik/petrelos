// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.inputmethod;

import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.text.Editable;
import android.text.Selection;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.view.View;

public class BaseInputConnection implements InputConnection {
    /** Marks the text that is not yet decided. */
    private static final class Composing implements android.text.NoCopySpan {}
    private static final Object COMPOSING = new Composing();

    final View view;
    private final boolean full;
    private Editable own;

    public BaseInputConnection(View view, boolean full) {
        this.view = view;
        this.full = full;
    }

    public static void removeComposingSpans(Spannable text) { text.removeSpan(COMPOSING); }
    public static void setComposingSpans(Spannable text) { setComposingSpans(text, 0, text.length()); }
    public static void setComposingSpans(Spannable text, int start, int end) { text.setSpan(COMPOSING, start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE | Spanned.SPAN_COMPOSING); }
    public static int getComposingSpanStart(Spannable text) { return text.getSpanStart(COMPOSING); }
    public static int getComposingSpanEnd(Spannable text) { return text.getSpanEnd(COMPOSING); }

    public Editable getEditable() {
        if (own == null) {
            own = new SpannableStringBuilder("");
            Selection.setSelection(own, 0);
        }
        return own;
    }

    public boolean beginBatchEdit() { return false; }
    public boolean endBatchEdit() { return false; }
    public void closeConnection() { finishComposingText(); }
    public boolean clearMetaKeyStates(int states) { return false; }
    public boolean commitCompletion(CompletionInfo text) { return false; }
    public boolean commitCorrection(CorrectionInfo info) { return false; }

    public boolean commitText(CharSequence text, int cursor) {
        replace(text, cursor, false);
        // Who has no text of its own is told which keys would have written it.
        if (!full && own != null && own.length() > 0) {
            String typed = own.toString();
            own.clear();
            KeyEvent[] events = android.view.KeyCharacterMap.load(-1).getEvents(typed.toCharArray());
            if (events != null) for (KeyEvent event : events) sendKeyEvent(event);
            else sendKeyEvent(new KeyEvent(SystemClock.uptimeMillis(), typed, -1, 0));
        }
        return true;
    }

    public boolean setComposingText(CharSequence text, int cursor) { replace(text, cursor, true); return true; }

    private void replace(CharSequence text, int cursor, boolean composing) {
        Editable content = getEditable();
        if (content == null) return;
        beginBatchEdit();
        int a = getComposingSpanStart(content), b = getComposingSpanEnd(content);
        if (a < 0 || b < 0) {
            a = Math.max(0, Selection.getSelectionStart(content));
            b = Math.max(0, Selection.getSelectionEnd(content));
        }
        int start = Math.min(a, b), end = Math.max(a, b);
        removeComposingSpans(content);
        int before = content.length();
        content.replace(start, end, text);
        // Filters may have changed how much there is.
        int length = Math.max(0, content.length() - before + end - start);
        if (composing && length > 0) setComposingSpans(content, start, start + length);
        int to = cursor > 0 ? start + length + cursor - 1 : start + cursor;
        Selection.setSelection(content, Math.max(0, Math.min(content.length(), to)));
        endBatchEdit();
    }

    public boolean deleteSurroundingText(int before, int after) {
        Editable content = getEditable();
        if (content == null) return false;
        beginBatchEdit();
        int a = Math.max(0, Selection.getSelectionStart(content)), b = Math.max(0, Selection.getSelectionEnd(content)), start = Math.min(a, b), end = Math.max(a, b);
        int from = getComposingSpanStart(content), to = getComposingSpanEnd(content);
        if (from >= 0 && to >= 0) {
            start = Math.min(start, Math.min(from, to));
            end = Math.max(end, Math.max(from, to));
        }
        if (after > 0) content.delete(end, Math.min(content.length(), end + after));
        if (before > 0) content.delete(Math.max(0, start - before), start);
        endBatchEdit();
        return true;
    }

    public boolean deleteSurroundingTextInCodePoints(int before, int after) {
        Editable content = getEditable();
        if (content == null) return false;
        int a = Math.max(0, Selection.getSelectionStart(content)), b = Math.max(0, Selection.getSelectionEnd(content)), start = Math.min(a, b), end = Math.max(a, b), from = start, to = end;
        for (int i = 0; i < before && from > 0; i++) from -= Character.charCount(Character.codePointBefore(content, from));
        for (int i = 0; i < after && to < content.length(); i++) to += Character.charCount(Character.codePointAt(content, to));
        return deleteSurroundingText(start - from, to - end);
    }

    public boolean finishComposingText() {
        Editable content = getEditable();
        if (content != null) {
            beginBatchEdit();
            removeComposingSpans(content);
            endBatchEdit();
        }
        return true;
    }

    public int getCursorCapsMode(int modes) {
        Editable content = getEditable();
        return content == null ? 0 : TextUtils.getCapsMode(content, Math.max(0, Math.min(Selection.getSelectionStart(content), Selection.getSelectionEnd(content))), modes);
    }

    public ExtractedText getExtractedText(ExtractedTextRequest request, int flags) { return null; }

    private CharSequence part(int start, int end, int flags) {
        Editable content = getEditable();
        start = Math.max(0, start);
        end = Math.min(content.length(), end);
        return start >= end ? "" : (flags & GET_TEXT_WITH_STYLES) != 0 ? content.subSequence(start, end) : TextUtils.substring(content, start, end);
    }

    public CharSequence getTextBeforeCursor(int count, int flags) {
        Editable content = getEditable();
        if (content == null) return null;
        int at = Math.min(Selection.getSelectionStart(content), Selection.getSelectionEnd(content));
        return part(at - count, at, flags);
    }

    public CharSequence getTextAfterCursor(int count, int flags) {
        Editable content = getEditable();
        if (content == null) return null;
        int at = Math.max(0, Math.max(Selection.getSelectionStart(content), Selection.getSelectionEnd(content)));
        return part(at, (int) Math.min(Integer.MAX_VALUE, (long) at + count), flags);
    }

    public CharSequence getSelectedText(int flags) {
        Editable content = getEditable();
        if (content == null) return null;
        int a = Selection.getSelectionStart(content), b = Selection.getSelectionEnd(content);
        return a == b || a < 0 || b < 0 ? null : part(Math.min(a, b), Math.max(a, b), flags);
    }

    public boolean performEditorAction(int action) {
        sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER));
        sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER));
        return true;
    }

    public boolean performContextMenuAction(int id) { return false; }
    public boolean performPrivateCommand(String action, Bundle data) { return false; }
    public boolean requestCursorUpdates(int mode) { return false; }
    public Handler getHandler() { return null; }

    public boolean setComposingRegion(int start, int end) {
        Editable content = getEditable();
        if (content == null) return true;
        beginBatchEdit();
        removeComposingSpans(content);
        int length = content.length(), a = Math.max(0, Math.min(length, Math.min(start, end))), b = Math.max(0, Math.min(length, Math.max(start, end)));
        if (a < b) setComposingSpans(content, a, b);
        endBatchEdit();
        return true;
    }

    public boolean setSelection(int start, int end) {
        Editable content = getEditable();
        if (content == null) return false;
        // The two may be out of step for a moment. That is not an error.
        if (start < 0 || end < 0 || start > content.length() || end > content.length()) return true;
        Selection.setSelection(content, start, end);
        return true;
    }

    public boolean sendKeyEvent(KeyEvent event) { return view != null && view.dispatchKeyEvent(event); }
    public boolean reportFullscreenMode(boolean on) { return true; }
    public boolean commitContent(InputContentInfo content, int flags, Bundle options) { return false; }
}
