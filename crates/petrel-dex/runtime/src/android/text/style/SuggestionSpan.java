// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.content.Context;
import android.os.Parcel;
import android.text.ParcelableSpan;
import android.text.TextPaint;
import java.util.Arrays;
import java.util.Locale;

public class SuggestionSpan extends CharacterStyle implements ParcelableSpan {
    public static final int FLAG_EASY_CORRECT = 1, FLAG_MISSPELLED = 2, FLAG_AUTO_CORRECTION = 4, FLAG_GRAMMAR_ERROR = 8, SUGGESTIONS_MAX_SIZE = 5;
    public static final String ACTION_SUGGESTION_PICKED = "android.text.style.SUGGESTION_PICKED", SUGGESTION_SPAN_PICKED_AFTER = "after",
        SUGGESTION_SPAN_PICKED_BEFORE = "before", SUGGESTION_SPAN_PICKED_HASHCODE = "hashcode";

    private final String[] suggestions;
    private final Locale locale;
    private int flags;

    public SuggestionSpan(Context context, String[] suggestions, int flags) {
        this(context, null, suggestions, flags, null);
    }

    public SuggestionSpan(Locale locale, String[] suggestions, int flags) {
        this(null, locale, suggestions, flags, null);
    }

    public SuggestionSpan(Context context, Locale locale, String[] suggestions, int flags, Class<?> target) {
        this.suggestions = Arrays.copyOf(suggestions, Math.min(SUGGESTIONS_MAX_SIZE, suggestions.length));
        this.locale = locale == null ? Locale.getDefault() : locale;
        this.flags = flags;
    }

    public SuggestionSpan(Parcel in) {
        suggestions = in.createStringArray();
        flags = in.readInt();
        locale = Locale.forLanguageTag(in.readString());
    }

    public int getSpanTypeId() { return 19; }
    public int describeContents() { return 0; }

    public void writeToParcel(Parcel out, int flags) {
        out.writeStringArray(suggestions);
        out.writeInt(this.flags);
        out.writeString(locale.toLanguageTag());
    }

    public String[] getSuggestions() { return suggestions; }
    @Deprecated
    public String getLocale() { return locale.toString(); }
    public Locale getLocaleObject() { return locale; }
    @Deprecated
    public String getNotificationTargetClassName() { return ""; }
    public int getFlags() { return flags; }
    public void setFlags(int flags) { this.flags = flags; }
    @Deprecated
    public void notifySelection(Context context, String original, int index) {}
    public boolean equals(Object other) { return other == this || other instanceof SuggestionSpan && other.hashCode() == hashCode(); }
    public int hashCode() { return Arrays.hashCode(suggestions) * 31 + locale.hashCode(); }

    public int getUnderlineColor() {
        if ((flags & (FLAG_MISSPELLED | FLAG_GRAMMAR_ERROR)) != 0) return (flags & FLAG_EASY_CORRECT) != 0 ? 0x88c0392b : 0xffc0392b;
        return (flags & FLAG_AUTO_CORRECTION) != 0 ? 0xff2f7f86 : (flags & FLAG_EASY_CORRECT) != 0 ? 0x882f7f86 : 0;
    }

    public void updateDrawState(TextPaint paint) {
        int color = getUnderlineColor();
        if (color != 0) paint.setUnderlineText(color, 2 * paint.density);
    }
}
