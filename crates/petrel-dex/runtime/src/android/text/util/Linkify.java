// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.util;

import android.text.Spannable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.method.LinkMovementMethod;
import android.text.method.MovementMethod;
import android.text.style.URLSpan;
import android.util.Patterns;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Locale;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds addresses in a text and makes links of them. */
public class Linkify {
    public static final int WEB_URLS = 1, EMAIL_ADDRESSES = 2, PHONE_NUMBERS = 4;
    @Deprecated
    public static final int MAP_ADDRESSES = 8;
    @Deprecated
    public static final int ALL = 15;

    public interface MatchFilter {
        boolean acceptMatch(CharSequence text, int start, int end);
    }

    public interface TransformFilter {
        String transformUrl(Matcher match, String url);
    }

    /** What stands after an @ is a part of a mail address. */
    public static final MatchFilter sUrlMatchFilter = (text, start, end) -> start == 0 || text.charAt(start - 1) != '@';
    /** Enough digits, so that it is not just a number. */
    public static final MatchFilter sPhoneNumberMatchFilter = (text, start, end) -> {
        int digits = 0;
        for (int i = start; i < end; i++) if (Character.isDigit(text.charAt(i)) && ++digits >= 5) return true;
        return false;
    };
    public static final TransformFilter sPhoneNumberTransformFilter = (match, url) -> {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < url.length(); i++) if (url.charAt(i) == '+' || Character.isDigit(url.charAt(i))) out.append(url.charAt(i));
        return out.toString();
    };

    private static final class Found {
        final String url;
        final int start, end;

        Found(String url, int start, int end) {
            this.url = url;
            this.start = start;
            this.end = end;
        }
    }

    public static final boolean addLinks(Spannable text, int mask) { return addLinks(text, mask, null); }

    public static final boolean addLinks(Spannable text, int mask, Function<String, URLSpan> maker) {
        if (mask == 0 || text == null || containsUnsupportedCharacters(text.toString())) return false;
        for (URLSpan old : text.getSpans(0, text.length(), URLSpan.class)) text.removeSpan(old);
        ArrayList<Found> all = new ArrayList<>();
        if ((mask & WEB_URLS) != 0) gather(all, text, Patterns.WEB_URL, "http://", new String[] {"http://", "https://", "rtsp://", "ftp://"}, sUrlMatchFilter, null);
        if ((mask & EMAIL_ADDRESSES) != 0) gather(all, text, Patterns.EMAIL_ADDRESS, "mailto:", new String[] {"mailto:"}, null, null);
        if ((mask & PHONE_NUMBERS) != 0) gather(all, text, Patterns.PHONE, "tel:", new String[] {"tel:"}, sPhoneNumberMatchFilter, sPhoneNumberTransformFilter);
        // Of two that lie over each other the longer one stays.
        ArrayList<Found> kept = new ArrayList<>();
        for (Found one : all) {
            boolean free = true;
            for (int i = kept.size() - 1; i >= 0 && free; i--) {
                Found other = kept.get(i);
                if (one.start >= other.end || other.start >= one.end) continue;
                if (one.end - one.start > other.end - other.start) kept.remove(i);
                else free = false;
            }
            if (free) kept.add(one);
        }
        for (Found one : kept) apply(text, one.url, one.start, one.end, maker);
        return !kept.isEmpty();
    }

    /** Signs that turn the direction could show another address than the one that is opened. */
    public static boolean containsUnsupportedCharacters(String text) { return text.indexOf('\u202c') >= 0 || text.indexOf('\u202d') >= 0 || text.indexOf('\u202e') >= 0; }

    public static final boolean addLinks(TextView view, int mask) {
        if (mask == 0) return false;
        CharSequence text = view.getText();
        Spannable into = text instanceof Spannable ? (Spannable) text : SpannableString.valueOf(text);
        if (!addLinks(into, mask)) return false;
        follow(view);
        if (into != text) view.setText(into);
        return true;
    }

    private static void follow(TextView view) {
        MovementMethod now = view.getMovementMethod();
        if (!(now instanceof LinkMovementMethod) && view.getLinksClickable()) view.setMovementMethod(LinkMovementMethod.getInstance());
    }

    public static final void addLinks(TextView view, Pattern pattern, String scheme) { addLinks(view, pattern, scheme, null, null, null); }
    public static final void addLinks(TextView view, Pattern pattern, String scheme, MatchFilter filter, TransformFilter change) { addLinks(view, pattern, scheme, null, filter, change); }

    public static final void addLinks(TextView view, Pattern pattern, String scheme, String[] schemes, MatchFilter filter, TransformFilter change) {
        SpannableString text = SpannableString.valueOf(view.getText());
        if (!addLinks(text, pattern, scheme, schemes, filter, change)) return;
        view.setText(text);
        follow(view);
    }

    public static final boolean addLinks(Spannable text, Pattern pattern, String scheme) { return addLinks(text, pattern, scheme, null, null, null); }
    public static final boolean addLinks(Spannable text, Pattern pattern, String scheme, MatchFilter filter, TransformFilter change) { return addLinks(text, pattern, scheme, null, filter, change); }
    public static final boolean addLinks(Spannable text, Pattern pattern, String scheme, String[] schemes, MatchFilter filter, TransformFilter change) { return addLinks(text, pattern, scheme, schemes, filter, change, null); }

    public static final boolean addLinks(Spannable text, Pattern pattern, String scheme, String[] schemes, MatchFilter filter, TransformFilter change, Function<String, URLSpan> maker) {
        if (text == null || containsUnsupportedCharacters(text.toString())) return false;
        String first = scheme == null ? "" : scheme;
        String[] all = new String[1 + (schemes == null ? 0 : schemes.length)];
        all[0] = first.toLowerCase(Locale.ROOT);
        for (int i = 1; i < all.length; i++) all[i] = schemes[i - 1] == null ? "" : schemes[i - 1].toLowerCase(Locale.ROOT);
        ArrayList<Found> found = new ArrayList<>();
        gather(found, text, pattern, first, all, filter, change);
        for (Found one : found) apply(text, one.url, one.start, one.end, maker);
        return !found.isEmpty();
    }

    private static void apply(Spannable text, String url, int start, int end, Function<String, URLSpan> maker) {
        text.setSpan(maker == null ? new URLSpan(url) : maker.apply(url), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private static void gather(ArrayList<Found> out, Spannable text, Pattern pattern, String first, String[] schemes, MatchFilter filter, TransformFilter change) {
        Matcher match = pattern.matcher(text);
        while (match.find()) {
            int start = match.start(), end = match.end();
            if (start == end || filter != null && !filter.acceptMatch(text, start, end)) continue;
            out.add(new Found(url(match.group(0), first, schemes, match, change), start, end));
        }
    }

    private static String url(String url, String first, String[] schemes, Matcher match, TransformFilter change) {
        if (change != null) url = change.transformUrl(match, url);
        for (String scheme : schemes) {
            if (!url.regionMatches(true, 0, scheme, 0, scheme.length())) continue;
            return scheme + url.substring(scheme.length());
        }
        return first + url;
    }
}
