// SPDX-License-Identifier: GPL-3.0-or-later
package android.content;

import android.os.Handler;
import android.os.Looper;
import java.util.ArrayList;

/** The phone's clipboard. What an app copies goes there, and it hears what is in it only when it asks. */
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
        petrel.Host.copy(said(clip));
        changed();
    }

    public void clearPrimaryClip() {
        clip = null;
        petrel.Host.copy("");
        changed();
    }

    private void changed() {
        for (OnPrimaryClipChangedListener one : new ArrayList<>(listeners)) new Handler(Looper.getMainLooper()).post(one::onPrimaryClipChanged);
    }

    private static String said(ClipData clip) { return clip.getItemCount() == 0 ? "" : String.valueOf(clip.getItemAt(0).coerceToText(petrel.AppContext.app())); }

    public ClipData getPrimaryClip() {
        String now = petrel.Host.paste();
        // What the app copied itself has more than its text.
        if (now == null || clip != null && now.equals(said(clip))) return clip;
        return clip = now.isEmpty() ? null : ClipData.newPlainText(null, now);
    }

    public ClipDescription getPrimaryClipDescription() {
        if (clip != null) return clip.getDescription();
        return hasPrimaryClip() ? new ClipDescription(null, new String[] {ClipDescription.MIMETYPE_TEXT_PLAIN}) : null;
    }

    public boolean hasPrimaryClip() { return clip != null || "1".equals(petrel.Host.info(petrel.Host.INFO_HAS_CLIP)); }
    public void addPrimaryClipChangedListener(OnPrimaryClipChangedListener listener) { listeners.add(listener); }
    public void removePrimaryClipChangedListener(OnPrimaryClipChangedListener listener) { listeners.remove(listener); }
    public CharSequence getText() {
        ClipData now = getPrimaryClip();
        return now == null || now.getItemCount() == 0 ? null : now.getItemAt(0).coerceToText(petrel.AppContext.app());
    }
    public void setText(CharSequence text) { setPrimaryClip(ClipData.newPlainText(null, text)); }
    public boolean hasText() { return hasPrimaryClip(); }
}
