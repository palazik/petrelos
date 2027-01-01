// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.graphics.drawable.Icon;
import android.os.Parcel;
import android.os.Parcelable;

public final class Person implements Parcelable {
    public static final Parcelable.Creator<Person> CREATOR = new Parcelable.Creator<Person>() {
        public Person createFromParcel(Parcel in) { return (Person) in.readValue(null); }
        public Person[] newArray(int size) { return new Person[size]; }
    };

    private final Builder from;

    private Person(Builder from) {
        this.from = new Builder(from);
    }

    public CharSequence getName() { return from.name; }
    public Icon getIcon() { return from.icon; }
    public String getUri() { return from.uri; }
    public String getKey() { return from.key; }
    public boolean isBot() { return from.bot; }
    public boolean isImportant() { return from.important; }
    public Builder toBuilder() { return new Builder(from); }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }

    public static class Builder {
        private CharSequence name;
        private Icon icon;
        private String uri, key;
        private boolean bot, important;

        public Builder() {}

        private Builder(Builder other) {
            name = other.name;
            icon = other.icon;
            uri = other.uri;
            key = other.key;
            bot = other.bot;
            important = other.important;
        }

        public Builder setName(CharSequence name) { this.name = name; return this; }
        public Builder setIcon(Icon icon) { this.icon = icon; return this; }
        public Builder setUri(String uri) { this.uri = uri; return this; }
        public Builder setKey(String key) { this.key = key; return this; }
        public Builder setBot(boolean on) { bot = on; return this; }
        public Builder setImportant(boolean on) { important = on; return this; }
        public Person build() { return new Person(this); }
    }
}
