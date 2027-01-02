// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.inputmethod;

import android.os.Bundle;
import android.os.Handler;
import android.view.KeyEvent;

/** The way from a keyboard to the text that is written. */
public interface InputConnection {
    public static final int GET_TEXT_WITH_STYLES = 1, GET_EXTRACTED_TEXT_MONITOR = 1, HANDWRITING_GESTURE_RESULT_UNKNOWN = 0,
        HANDWRITING_GESTURE_RESULT_SUCCESS = 1, HANDWRITING_GESTURE_RESULT_UNSUPPORTED = 2,
        HANDWRITING_GESTURE_RESULT_FAILED = 3, HANDWRITING_GESTURE_RESULT_CANCELLED = 4,
        HANDWRITING_GESTURE_RESULT_FALLBACK = 5, CURSOR_UPDATE_IMMEDIATE = 1, CURSOR_UPDATE_MONITOR = 2,
        CURSOR_UPDATE_FILTER_EDITOR_BOUNDS = 4, CURSOR_UPDATE_FILTER_CHARACTER_BOUNDS = 8,
        CURSOR_UPDATE_FILTER_INSERTION_MARKER = 16, CURSOR_UPDATE_FILTER_VISIBLE_LINE_BOUNDS = 32,
        CURSOR_UPDATE_FILTER_TEXT_APPEARANCE = 64, INPUT_CONTENT_GRANT_READ_URI_PERMISSION = 1;
    CharSequence getTextBeforeCursor(int count, int flags);
    CharSequence getTextAfterCursor(int count, int flags);
    CharSequence getSelectedText(int flags);
    default SurroundingText getSurroundingText(int before, int after, int flags) {
        CharSequence one = getTextBeforeCursor(before, flags), two = getSelectedText(flags), three = getTextAfterCursor(after, flags);
        if (one == null || three == null) return null;
        String middle = two == null ? "" : two.toString();
        return new SurroundingText(one + middle + three, one.length(), one.length() + middle.length(), -1);
    }
    int getCursorCapsMode(int modes);
    ExtractedText getExtractedText(ExtractedTextRequest request, int flags);
    boolean deleteSurroundingText(int before, int after);
    boolean deleteSurroundingTextInCodePoints(int before, int after);
    boolean setComposingText(CharSequence text, int cursor);
    default boolean setComposingText(CharSequence text, int cursor, TextAttribute attribute) { return setComposingText(text, cursor); }
    boolean setComposingRegion(int start, int end);
    default boolean setComposingRegion(int start, int end, TextAttribute attribute) { return setComposingRegion(start, end); }
    boolean finishComposingText();
    boolean commitText(CharSequence text, int cursor);
    default boolean commitText(CharSequence text, int cursor, TextAttribute attribute) { return commitText(text, cursor); }
    boolean commitCompletion(CompletionInfo text);
    boolean commitCorrection(CorrectionInfo info);
    boolean setSelection(int start, int end);
    boolean performEditorAction(int action);
    boolean performContextMenuAction(int id);
    boolean beginBatchEdit();
    boolean endBatchEdit();
    boolean sendKeyEvent(KeyEvent event);
    boolean clearMetaKeyStates(int states);
    boolean reportFullscreenMode(boolean on);
    default boolean performSpellCheck() { return false; }
    boolean performPrivateCommand(String action, Bundle data);
    boolean requestCursorUpdates(int mode);
    default void performHandwritingGesture(HandwritingGesture gesture, java.util.concurrent.Executor on, java.util.function.IntConsumer result) { if (result != null && on != null) on.execute(() -> result.accept(HANDWRITING_GESTURE_RESULT_UNSUPPORTED)); }
    default boolean previewHandwritingGesture(PreviewableHandwritingGesture gesture, android.os.CancellationSignal stop) { return false; }
    default boolean requestCursorUpdates(int mode, int filter) { return filter == 0 && requestCursorUpdates(mode); }
    Handler getHandler();
    void closeConnection();
    boolean commitContent(InputContentInfo content, int flags, Bundle options);
    default boolean setImeConsumesInput(boolean on) { return false; }
    default boolean replaceText(int start, int end, CharSequence text, int cursor, TextAttribute attribute) {
        beginBatchEdit();
        finishComposingText();
        setSelection(start, end);
        commitText(text, cursor);
        endBatchEdit();
        return true;
    }
}
