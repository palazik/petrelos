// SPDX-License-Identifier: GPL-3.0-or-later
package android.content;

import android.os.Handler;
import android.os.Looper;
import java.util.ArrayList;

/** What is copied in an app stays in this app. */
public class ClipboardManager extends android.text.ClipboardManager {
    private static final ClipboardManager ONE = new ClipboardManager();

    public interface OnPrimaryClipChangedListener {
        void onPrimaryClipChanged();
    }

    private final ArrayList<OnPrimaryClipChangedListener> listeners = new ArrayList<>();
    private ClipData clip;

    private ClipboardManager() {}

    public static ClipboardManager petrelGet() { return ONE; }

    public void setPrimaryClip(ClipData clip) {
        if (clip == null) throw new NullPointerException("clip is null");
        clip.getDescription().time = System.currentTimeMillis();
        this.clip = clip;
        changed();
    }

    public void clearPrimaryClip() {
        clip = null;
        changed();
    }

    private void changed() {
        for (OnPrimaryClipChangedListener one : new ArrayList<>(listeners)) new Handler(Looper.getMainLooper()).post(one::onPrimaryClipChanged);
    }

    public ClipData getPrimaryClip() { return clip; }
    public ClipDescription getPrimaryClipDescription() { return clip == null ? null : clip.getDescription(); }
    public boolean hasPrimaryClip() { return clip != null; }
    public void addPrimaryClipChangedListener(OnPrimaryClipChangedListener listener) { listeners.add(listener); }
    public void removePrimaryClipChangedListener(OnPrimaryClipChangedListener listener) { listeners.remove(listener); }
    public CharSequence getText() { return clip == null || clip.getItemCount() == 0 ? null : clip.getItemAt(0).coerceToText(petrel.AppContext.app()); }
    public void setText(CharSequence text) { setPrimaryClip(ClipData.newPlainText(null, text)); }
    public boolean hasText() { return clip != null && clip.getItemCount() > 0 && clip.getItemAt(0).getText() != null && clip.getItemAt(0).getText().length() > 0; }
}
