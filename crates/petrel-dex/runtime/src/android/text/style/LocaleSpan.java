// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.os.LocaleList;
import android.os.Parcel;
import android.text.ParcelableSpan;
import android.text.TextPaint;
import java.util.Locale;

public class LocaleSpan extends MetricAffectingSpan implements ParcelableSpan {
    private final LocaleList locales;

    public LocaleSpan(Locale locale) {
        locales = locale == null ? LocaleList.getEmptyLocaleList() : new LocaleList(locale);
    }

    public LocaleSpan(LocaleList locales) {
        if (locales == null) throw new NullPointerException("locales cannot be null");
        this.locales = locales;
    }

    public LocaleSpan(Parcel in) {
        this(in.<LocaleList>readParcelable(null));
    }

    public int getSpanTypeId() { return 23; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeParcelable(locales, flags); }
    public Locale getLocale() { return locales.get(0); }
    public LocaleList getLocales() { return locales; }
    public void updateDrawState(TextPaint paint) { if (getLocale() != null) paint.setTextLocales(locales); }
    public void updateMeasureState(TextPaint paint) { updateDrawState(paint); }
    public String toString() { return "LocaleSpan{locales=" + locales + "}"; }
}
