// SPDX-License-Identifier: GPL-3.0-or-later
package android.accounts;

import android.os.Parcel;
import android.os.Parcelable;

public class Account implements Parcelable {
    public static final Parcelable.Creator<Account> CREATOR = new Parcelable.Creator<Account>() {
        public Account createFromParcel(Parcel in) { return new Account(in); }
        public Account[] newArray(int size) { return new Account[size]; }
    };

    public final String name, type;

    public Account(String name, String type) {
        if (name == null || name.isEmpty()) throw new IllegalArgumentException("the name must not be empty: " + name);
        if (type == null || type.isEmpty()) throw new IllegalArgumentException("the type must not be empty: " + type);
        this.name = name;
        this.type = type;
    }

    public Account(Parcel in) {
        this(in.readString(), in.readString());
    }

    public boolean equals(Object other) { return other instanceof Account && ((Account) other).name.equals(name) && ((Account) other).type.equals(type); }
    public int hashCode() { return 31 * name.hashCode() + type.hashCode(); }
    public int describeContents() { return 0; }
    public String toString() { return "Account {name=" + name + ", type=" + type + "}"; }

    public void writeToParcel(Parcel out, int flags) {
        out.writeString(name);
        out.writeString(type);
    }
}
