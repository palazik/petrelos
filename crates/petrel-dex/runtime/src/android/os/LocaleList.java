// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

import java.util.Arrays;
import java.util.Locale;

public final class LocaleList implements Parcelable {
    private final Locale[] all;

    public LocaleList(Locale... all) {
        this.all = all.clone();
    }

    public static LocaleList getEmptyLocaleList() { return new LocaleList(); }
    public static LocaleList getDefault() { return new LocaleList(Locale.getDefault()); }
    public static LocaleList getAdjustedDefault() { return getDefault(); }
    public static void setDefault(LocaleList list) { Locale.setDefault(list.get(0)); }

    public static LocaleList forLanguageTags(String tags) {
        if (tags == null || tags.isEmpty()) return new LocaleList();
        String[] parts = tags.split(",");
        Locale[] all = new Locale[parts.length];
        for (int i = 0; i < parts.length; i++) all[i] = Locale.forLanguageTag(parts[i]);
        return new LocaleList(all);
    }

    public Locale get(int index) { return index < all.length ? all[index] : null; }
    public int size() { return all.length; }
    public boolean isEmpty() { return all.length == 0; }
    public int indexOf(Locale locale) { return Arrays.asList(all).indexOf(locale); }
    public Locale getFirstMatch(String[] known) { return get(0); }
    public boolean equals(Object other) { return other instanceof LocaleList && Arrays.equals(((LocaleList) other).all, all); }
    public int hashCode() { return Arrays.hashCode(all); }
    public String toString() { return Arrays.toString(all); }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeString(toLanguageTags()); }

    public String toLanguageTags() {
        StringBuilder out = new StringBuilder();
        for (Locale locale : all) out.append(out.length() > 0 ? "," : "").append(locale.toLanguageTag());
        return out.toString();
    }
}
