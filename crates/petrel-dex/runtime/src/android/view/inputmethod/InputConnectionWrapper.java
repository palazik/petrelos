// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.inputmethod;

import android.os.Bundle;
import android.os.Handler;
import android.view.KeyEvent;

public class InputConnectionWrapper implements InputConnection {
    private InputConnection to;
    private final boolean mutable;

    public InputConnectionWrapper(InputConnection to, boolean mutable) {
        this.to = to;
        this.mutable = mutable;
    }

    public void setTarget(InputConnection to) {
        if (this.to != null && !mutable) throw new SecurityException("not mutable");
        this.to = to;
    }

    public CharSequence getTextBeforeCursor(int count, int flags) { return to.getTextBeforeCursor(count, flags); }
    public CharSequence getTextAfterCursor(int count, int flags) { return to.getTextAfterCursor(count, flags); }
    public CharSequence getSelectedText(int flags) { return to.getSelectedText(flags); }
    public SurroundingText getSurroundingText(int before, int after, int flags) { return to.getSurroundingText(before, after, flags); }
    public int getCursorCapsMode(int modes) { return to.getCursorCapsMode(modes); }
    public ExtractedText getExtractedText(ExtractedTextRequest request, int flags) { return to.getExtractedText(request, flags); }
    public boolean deleteSurroundingText(int before, int after) { return to.deleteSurroundingText(before, after); }
    public boolean deleteSurroundingTextInCodePoints(int before, int after) { return to.deleteSurroundingTextInCodePoints(before, after); }
    public boolean setComposingText(CharSequence text, int cursor) { return to.setComposingText(text, cursor); }
    public boolean setComposingRegion(int start, int end) { return to.setComposingRegion(start, end); }
    public boolean finishComposingText() { return to.finishComposingText(); }
    public boolean commitText(CharSequence text, int cursor) { return to.commitText(text, cursor); }
    public boolean commitCompletion(CompletionInfo text) { return to.commitCompletion(text); }
    public boolean commitCorrection(CorrectionInfo info) { return to.commitCorrection(info); }
    public boolean setSelection(int start, int end) { return to.setSelection(start, end); }
    public boolean performEditorAction(int action) { return to.performEditorAction(action); }
    public boolean performContextMenuAction(int id) { return to.performContextMenuAction(id); }
    public boolean beginBatchEdit() { return to.beginBatchEdit(); }
    public boolean endBatchEdit() { return to.endBatchEdit(); }
    public boolean sendKeyEvent(KeyEvent event) { return to.sendKeyEvent(event); }
    public boolean clearMetaKeyStates(int states) { return to.clearMetaKeyStates(states); }
    public boolean reportFullscreenMode(boolean on) { return to.reportFullscreenMode(on); }
    public boolean performPrivateCommand(String action, Bundle data) { return to.performPrivateCommand(action, data); }
    public void performHandwritingGesture(HandwritingGesture gesture, java.util.concurrent.Executor on, java.util.function.IntConsumer result) { to.performHandwritingGesture(gesture, on, result); }
    public boolean previewHandwritingGesture(PreviewableHandwritingGesture gesture, android.os.CancellationSignal stop) { return to.previewHandwritingGesture(gesture, stop); }
    public boolean requestCursorUpdates(int mode) { return to.requestCursorUpdates(mode); }
    public Handler getHandler() { return to.getHandler(); }
    public void closeConnection() { to.closeConnection(); }
    public boolean commitContent(InputContentInfo content, int flags, Bundle options) { return to.commitContent(content, flags, options); }
}
