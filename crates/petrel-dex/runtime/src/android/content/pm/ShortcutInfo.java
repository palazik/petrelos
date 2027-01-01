// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.pm;

import android.app.Person;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.LocusId;
import android.graphics.drawable.Icon;
import android.os.Parcel;
import android.os.Parcelable;
import android.os.PersistableBundle;
import android.os.UserHandle;
import java.util.HashSet;
import java.util.Set;

public final class ShortcutInfo implements Parcelable {
    public static final int DISABLED_REASON_NOT_DISABLED = 0, DISABLED_REASON_BY_APP = 1,
        DISABLED_REASON_APP_CHANGED = 2, DISABLED_REASON_UNKNOWN = 3, DISABLED_REASON_VERSION_LOWER = 100,
        DISABLED_REASON_BACKUP_NOT_SUPPORTED = 101, DISABLED_REASON_SIGNATURE_MISMATCH = 102,
        DISABLED_REASON_OTHER_RESTORE_ISSUE = 103, SURFACE_LAUNCHER = 1;
    public static final String SHORTCUT_CATEGORY_CONVERSATION = "android.shortcut.conversation";

    public static final Parcelable.Creator<ShortcutInfo> CREATOR = new Parcelable.Creator<ShortcutInfo>() {
        public ShortcutInfo createFromParcel(Parcel in) { return (ShortcutInfo) in.readValue(null); }
        public ShortcutInfo[] newArray(int size) { return new ShortcutInfo[size]; }
    };

    public static class Builder {
        private final Context context;
        private String id;
        private ComponentName activity;
        private LocusId locus;
        private Icon icon;
        private CharSequence brief, full, disabled;
        private Set<String> categories;
        private Intent[] intents;
        private int rank = Integer.MAX_VALUE;
        private PersistableBundle extras;

        public Builder(Context context, String id) {
            if (id == null || id.isEmpty()) throw new IllegalArgumentException("id cannot be empty");
            this.context = context;
            this.id = id;
        }

        public Builder setLocusId(LocusId locus) { this.locus = locus; return this; }
        public Builder setActivity(ComponentName activity) { this.activity = activity; return this; }
        public Builder setIcon(Icon icon) { this.icon = icon; return this; }
        public Builder setStartingTheme(int theme) { return this; }
        public Builder setShortLabel(CharSequence text) { brief = text; return this; }
        public Builder setLongLabel(CharSequence text) { full = text; return this; }
        public Builder setDisabledMessage(CharSequence text) { disabled = text; return this; }
        public Builder setCategories(Set<String> categories) { this.categories = categories; return this; }
        public Builder setIntent(Intent intent) { return setIntents(new Intent[] {intent}); }

        public Builder setIntents(Intent[] intents) {
            if (intents.length == 0) throw new IllegalArgumentException("intents cannot be empty");
            for (Intent one : intents) if (one.getAction() == null) throw new NullPointerException("intent's action must be set");
            this.intents = intents;
            return this;
        }

        public Builder setPerson(Person person) { return this; }
        public Builder setPersons(Person[] persons) { return this; }
        public Builder setLongLived(boolean on) { return this; }
        public Builder setRank(int rank) { this.rank = rank; return this; }
        public Builder setExtras(PersistableBundle extras) { this.extras = extras; return this; }
        public Builder setExcludedFromSurfaces(int surfaces) { return this; }
        public ShortcutInfo build() { return new ShortcutInfo(this); }
    }

    private final Builder from;

    private ShortcutInfo(Builder from) {
        this.from = from;
    }

    public String getId() { return from.id; }
    public LocusId getLocusId() { return from.locus; }
    public String getPackage() { return from.context.getPackageName(); }
    public ComponentName getActivity() { return from.activity; }
    public CharSequence getShortLabel() { return from.brief; }
    public CharSequence getLongLabel() { return from.full; }
    public CharSequence getDisabledMessage() { return from.disabled; }
    public int getDisabledReason() { return DISABLED_REASON_NOT_DISABLED; }
    public Set<String> getCategories() { return from.categories == null ? null : new HashSet<>(from.categories); }
    public Intent getIntent() { return from.intents == null ? null : from.intents[from.intents.length - 1]; }
    public Intent[] getIntents() { return from.intents; }
    public int getRank() { return from.rank == Integer.MAX_VALUE ? 0 : from.rank; }
    public PersistableBundle getExtras() { return from.extras; }
    public UserHandle getUserHandle() { return UserHandle.getUserHandleForUid(android.os.Process.myUid()); }
    public long getLastChangedTimestamp() { return 0; }
    public boolean isCached() { return false; }
    public boolean isDynamic() { return true; }
    public boolean isPinned() { return false; }
    public boolean isDeclaredInManifest() { return false; }
    public boolean isImmutable() { return false; }
    public boolean isEnabled() { return true; }
    public boolean hasKeyFieldsOnly() { return false; }
    public boolean isExcludedFromSurfaces(int surface) { return false; }
    Icon icon() { return from.icon; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }
    public String toString() { return "ShortcutInfo {id=" + from.id + "}"; }
}
