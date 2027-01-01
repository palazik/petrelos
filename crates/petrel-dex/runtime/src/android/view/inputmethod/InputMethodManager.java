// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.inputmethod;

import android.os.Bundle;
import android.os.IBinder;
import android.os.ResultReceiver;
import android.view.View;
import java.util.Collections;
import java.util.List;

public final class InputMethodManager {
    public static final int SHOW_IM_PICKER_MODE_AUTO = 0, SHOW_IM_PICKER_MODE_INCLUDE_AUXILIARY_SUBTYPES = 1,
        SHOW_IM_PICKER_MODE_EXCLUDE_AUXILIARY_SUBTYPES = 2, SHOW_IMPLICIT = 1, SHOW_FORCED = 2, RESULT_UNCHANGED_SHOWN = 0,
        RESULT_UNCHANGED_HIDDEN = 1, RESULT_SHOWN = 2, RESULT_HIDDEN = 3, HIDE_IMPLICIT_ONLY = 1, HIDE_NOT_ALWAYS = 2;
    public boolean showSoftInput(View view, int flags) { return petrel.Keyboard.show(view); }

    public boolean showSoftInput(View view, int flags, ResultReceiver result) {
        boolean done = showSoftInput(view, flags);
        if (result != null) result.send(done ? RESULT_SHOWN : RESULT_UNCHANGED_HIDDEN, null);
        return done;
    }

    public boolean hideSoftInputFromWindow(IBinder token, int flags) { return petrel.Keyboard.hide(); }

    public boolean hideSoftInputFromWindow(IBinder token, int flags, ResultReceiver result) {
        boolean done = petrel.Keyboard.hide();
        if (result != null) result.send(done ? RESULT_HIDDEN : RESULT_UNCHANGED_HIDDEN, null);
        return done;
    }

    public boolean hideSoftInputFromView(View view, int flags) { return petrel.Keyboard.hide(); }
    public void toggleSoftInputFromWindow(IBinder token, int show, int hide) { petrel.Keyboard.toggle(); }
    public void toggleSoftInput(int show, int hide) { petrel.Keyboard.toggle(); }
    public void restartInput(View view) { petrel.Keyboard.restart(view); }
    public void invalidateInput(View view) { petrel.Keyboard.restart(view); }
    public boolean isActive() { return petrel.Keyboard.isActive(); }
    public boolean isActive(View view) { return petrel.Keyboard.isActive(view); }
    public boolean isAcceptingText() { return petrel.Keyboard.isActive(); }
    public boolean isFullscreenMode() { return false; }
    public boolean isWatchingCursor(View view) { return false; }
    public boolean isStylusHandwritingAvailable() { return false; }
    public void startStylusHandwriting(View view) {}
    public void updateSelection(View view, int start, int end, int from, int to) {}
    public void updateExtractedText(View view, int token, ExtractedText text) {}
    public void updateCursorAnchorInfo(View view, CursorAnchorInfo info) {}
    public void updateCursor(View view, int left, int top, int right, int bottom) {}
    public void viewClicked(View view) {}
    public void displayCompletions(View view, CompletionInfo[] all) {}
    public void sendAppPrivateCommand(View view, String action, Bundle data) {}
    public void showInputMethodPicker() {}
    public List<InputMethodInfo> getInputMethodList() { return Collections.emptyList(); }
    public List<InputMethodInfo> getEnabledInputMethodList() { return Collections.emptyList(); }
    public List<InputMethodSubtype> getEnabledInputMethodSubtypeList(InputMethodInfo info, boolean implicit) { return Collections.emptyList(); }
    public InputMethodSubtype getCurrentInputMethodSubtype() { return null; }
}
