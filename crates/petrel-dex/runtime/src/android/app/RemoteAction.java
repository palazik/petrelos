// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.graphics.drawable.Icon;
import android.os.Parcel;
import android.os.Parcelable;

public final class RemoteAction implements Parcelable {
    private final Icon icon;
    private final CharSequence title, text;
    private final PendingIntent intent;
    private boolean enabled = true, shows = true;

    public RemoteAction(Icon icon, CharSequence title, CharSequence text, PendingIntent intent) {
        if (icon == null || title == null || text == null || intent == null) throw new IllegalArgumentException("Expected icon, title, content description and action callback");
        this.icon = icon;
        this.title = title;
        this.text = text;
        this.intent = intent;
    }

    public void setEnabled(boolean on) { enabled = on; }
    public boolean isEnabled() { return enabled; }
    public void setShouldShowIcon(boolean on) { shows = on; }
    public boolean shouldShowIcon() { return shows; }
    public Icon getIcon() { return icon; }
    public CharSequence getTitle() { return title; }
    public CharSequence getContentDescription() { return text; }
    public PendingIntent getActionIntent() { return intent; }

    public RemoteAction clone() {
        RemoteAction out = new RemoteAction(icon, title, text, intent);
        out.enabled = enabled;
        out.shows = shows;
        return out;
    }

    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { throw new UnsupportedOperationException("android.app.RemoteAction.writeToParcel is not supported"); }
}
