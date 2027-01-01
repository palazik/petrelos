// SPDX-License-Identifier: GPL-3.0-or-later
package android.content;

import android.os.Parcel;
import android.os.Parcelable;

/** An activity, a service or the like, by its package and its class. */
public final class ComponentName implements Parcelable, Cloneable, Comparable<ComponentName> {
    public static final Parcelable.Creator<ComponentName> CREATOR = new Parcelable.Creator<ComponentName>() {
        public ComponentName createFromParcel(Parcel in) { return new ComponentName(in); }
        public ComponentName[] newArray(int size) { return new ComponentName[size]; }
    };

    private final String pack, name;

    public ComponentName(String pack, String name) {
        if (pack == null) throw new NullPointerException("package name is null");
        if (name == null) throw new NullPointerException("class name is null");
        this.pack = pack;
        this.name = name;
    }

    public ComponentName(Context context, String name) {
        this(context.getPackageName(), name);
    }

    public ComponentName(Context context, Class<?> type) {
        this(context.getPackageName(), type.getName());
    }

    public ComponentName(Parcel in) {
        this(in.readString(), in.readString());
    }

    /** With a name that may leave out the package. */
    public static ComponentName createRelative(String pack, String name) {
        if (name == null || name.isEmpty()) throw new IllegalArgumentException("class name cannot be empty");
        return new ComponentName(pack, name.charAt(0) == '.' ? pack + name : name);
    }

    public static ComponentName createRelative(Context context, String name) { return createRelative(context.getPackageName(), name); }

    public ComponentName clone() { return new ComponentName(pack, name); }
    public String getPackageName() { return pack; }
    public String getClassName() { return name; }

    public String getShortClassName() {
        return name.startsWith(pack) && name.length() > pack.length() && name.charAt(pack.length()) == '.' ? name.substring(pack.length()) : name;
    }

    public String flattenToString() { return pack + "/" + name; }
    public String flattenToShortString() { return pack + "/" + getShortClassName(); }
    public String toShortString() { return "{" + pack + "/" + name + "}"; }
    public String toString() { return "ComponentInfo{" + pack + "/" + name + "}"; }

    public static ComponentName unflattenFromString(String text) {
        int slash = text.indexOf('/');
        if (slash < 0 || slash + 1 >= text.length()) return null;
        return createRelative(text.substring(0, slash), text.substring(slash + 1));
    }

    public boolean equals(Object other) { return other instanceof ComponentName && ((ComponentName) other).pack.equals(pack) && ((ComponentName) other).name.equals(name); }
    public int hashCode() { return pack.hashCode() + name.hashCode(); }
    public int describeContents() { return 0; }

    public int compareTo(ComponentName other) {
        int order = pack.compareTo(other.pack);
        return order != 0 ? order : name.compareTo(other.name);
    }

    public void writeToParcel(Parcel out, int flags) {
        out.writeString(pack);
        out.writeString(name);
    }

    public static void writeToParcel(ComponentName name, Parcel out) {
        if (name == null) out.writeString(null);
        else name.writeToParcel(out, 0);
    }

    public static ComponentName readFromParcel(Parcel in) {
        String pack = in.readString();
        return pack == null ? null : new ComponentName(pack, in.readString());
    }
}
