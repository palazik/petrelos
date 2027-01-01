// SPDX-License-Identifier: GPL-3.0-or-later
package android.content;

import android.os.Parcel;
import android.os.Parcelable;
import android.os.PersistableBundle;
import java.util.ArrayList;

public class ClipDescription implements Parcelable {
    public static final String MIMETYPE_TEXT_PLAIN = "text/plain", MIMETYPE_TEXT_HTML = "text/html", MIMETYPE_TEXT_URILIST = "text/uri-list",
        MIMETYPE_TEXT_INTENT = "text/vnd.android.intent", MIMETYPE_UNKNOWN = "application/octet-stream", EXTRA_IS_SENSITIVE = "android.content.extra.IS_SENSITIVE",
        EXTRA_IS_REMOTE_DEVICE = "android.content.extra.IS_REMOTE_DEVICE";
    public static final int CLASSIFICATION_NOT_COMPLETE = 1, CLASSIFICATION_NOT_PERFORMED = 2, CLASSIFICATION_COMPLETE = 3;
    public static final Parcelable.Creator<ClipDescription> CREATOR = new Parcelable.Creator<ClipDescription>() {
        public ClipDescription createFromParcel(Parcel in) { return (ClipDescription) in.readValue(null); }
        public ClipDescription[] newArray(int size) { return new ClipDescription[size]; }
    };

    private final CharSequence label;
    final ArrayList<String> types = new ArrayList<>();
    private PersistableBundle extras;
    long time;

    public ClipDescription(CharSequence label, String[] types) {
        if (types == null) throw new NullPointerException("mimeTypes is null");
        this.label = label;
        for (String type : types) this.types.add(type);
    }

    public ClipDescription(ClipDescription other) {
        label = other.label;
        types.addAll(other.types);
        extras = other.extras;
        time = other.time;
    }

    public static boolean compareMimeTypes(String own, String wanted) {
        if (wanted.equals("*/*") || own.equals(wanted)) return true;
        return wanted.endsWith("/*") && own.startsWith(wanted.substring(0, wanted.length() - 1));
    }

    public CharSequence getLabel() { return label; }
    public long getTimestamp() { return time; }
    public int getMimeTypeCount() { return types.size(); }
    public String getMimeType(int index) { return types.get(index); }
    public PersistableBundle getExtras() { return extras; }
    public void setExtras(PersistableBundle extras) { this.extras = extras; }
    public boolean isStyledText() { return false; }
    public int getClassificationStatus() { return CLASSIFICATION_NOT_PERFORMED; }

    public boolean hasMimeType(String wanted) {
        for (String type : types) if (compareMimeTypes(type, wanted)) return true;
        return false;
    }

    public String[] filterMimeTypes(String wanted) {
        ArrayList<String> out = new ArrayList<>();
        for (String type : types) if (compareMimeTypes(type, wanted)) out.add(type);
        return out.isEmpty() ? null : out.toArray(new String[0]);
    }

    public String toString() { return "ClipDescription { " + types + (label == null ? "" : " \"" + label + "\"") + " }"; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }
}
