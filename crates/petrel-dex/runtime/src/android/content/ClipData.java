// SPDX-License-Identifier: GPL-3.0-or-later
package android.content;

import android.net.Uri;
import android.os.Parcel;
import android.os.Parcelable;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;

/** What was copied. */
public class ClipData implements Parcelable {
    public static final Parcelable.Creator<ClipData> CREATOR = new Parcelable.Creator<ClipData>() {
        public ClipData createFromParcel(Parcel in) { return (ClipData) in.readValue(null); }
        public ClipData[] newArray(int size) { return new ClipData[size]; }
    };

    public static class Item {
        private final CharSequence text;
        private final String html;
        private final Intent intent;
        private final Uri uri;

        public Item(CharSequence text) {
            this(text, null, null, null);
        }

        public Item(CharSequence text, String html) {
            this(text, html, null, null);
        }

        public Item(Intent intent) {
            this(null, null, intent, null);
        }

        public Item(Uri uri) {
            this(null, null, null, uri);
        }

        public Item(CharSequence text, Intent intent, Uri uri) {
            this(text, null, intent, uri);
        }

        public Item(CharSequence text, String html, Intent intent, Uri uri) {
            if (html != null && text == null) throw new IllegalArgumentException("Plain text must be supplied if HTML text is supplied");
            this.text = text;
            this.html = html;
            this.intent = intent;
            this.uri = uri;
        }

        public CharSequence getText() { return text; }
        public String getHtmlText() { return html; }
        public Intent getIntent() { return intent; }
        public Uri getUri() { return uri; }

        public CharSequence coerceToText(Context context) {
            if (text != null) return text;
            if (uri != null) {
                if ("content".equals(uri.getScheme())) {
                    try (InputStream in = context.getContentResolver().openTypedAssetFileDescriptor(uri, "text/*", null).createInputStream()) {
                        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                        byte[] part = new byte[4096];
                        for (int n; (n = in.read(part)) >= 0; ) out.write(part, 0, n);
                        return out.toString("UTF-8");
                    } catch (IOException | RuntimeException e) {
                        // Then its address is all that there is.
                    }
                }
                return uri.toString();
            }
            return intent != null ? intent.toUri(Intent.URI_INTENT_SCHEME) : "";
        }

        public CharSequence coerceToStyledText(Context context) {
            if (html != null) {
                CharSequence styled = android.text.Html.fromHtml(html);
                if (styled != null) return styled;
            }
            return coerceToText(context);
        }

        public String coerceToHtmlText(Context context) {
            if (html != null) return html;
            CharSequence plain = coerceToText(context);
            return plain == null ? null : android.text.Html.escapeHtml(plain);
        }

        public String toString() { return "ClipData.Item { " + (text != null ? "T:" + text : uri != null ? "U:" + uri : intent != null ? "I:" + intent : "NULL") + " }"; }
    }

    private final ClipDescription description;
    private final ArrayList<Item> items = new ArrayList<>();

    public ClipData(CharSequence label, String[] types, Item item) {
        this(new ClipDescription(label, types), item);
    }

    public ClipData(ClipDescription description, Item item) {
        if (item == null) throw new NullPointerException("item is null");
        this.description = description;
        items.add(item);
    }

    public ClipData(ClipData other) {
        description = new ClipDescription(other.description);
        items.addAll(other.items);
    }

    public static ClipData newPlainText(CharSequence label, CharSequence text) { return new ClipData(label, new String[] {ClipDescription.MIMETYPE_TEXT_PLAIN}, new Item(text)); }
    public static ClipData newHtmlText(CharSequence label, CharSequence text, String html) { return new ClipData(label, new String[] {ClipDescription.MIMETYPE_TEXT_HTML}, new Item(text, html)); }
    public static ClipData newIntent(CharSequence label, Intent intent) { return new ClipData(label, new String[] {ClipDescription.MIMETYPE_TEXT_INTENT}, new Item(intent)); }
    public static ClipData newRawUri(CharSequence label, Uri uri) { return new ClipData(label, new String[] {ClipDescription.MIMETYPE_TEXT_URILIST}, new Item(uri)); }
    public static ClipData newUri(ContentResolver resolver, CharSequence label, Uri uri) { return new ClipData(label, types(resolver, uri), new Item(uri)); }

    private static String[] types(ContentResolver resolver, Uri uri) {
        String type = "content".equals(uri.getScheme()) ? resolver.getType(uri) : null;
        return type == null ? new String[] {ClipDescription.MIMETYPE_TEXT_URILIST} : new String[] {type, ClipDescription.MIMETYPE_TEXT_URILIST};
    }

    public ClipDescription getDescription() { return description; }
    public void addItem(Item item) { items.add(item); }

    public void addItem(ContentResolver resolver, Item item) {
        addItem(item);
        String[] types = item.html != null ? new String[] {ClipDescription.MIMETYPE_TEXT_HTML} : item.text != null ? new String[] {ClipDescription.MIMETYPE_TEXT_PLAIN}
            : item.intent != null ? new String[] {ClipDescription.MIMETYPE_TEXT_INTENT} : item.uri != null ? types(resolver, item.uri) : new String[0];
        for (String type : types) if (!description.types.contains(type)) description.types.add(type);
    }

    public int getItemCount() { return items.size(); }
    public Item getItemAt(int index) { return items.get(index); }
    public String toString() { return "ClipData { " + description + " " + items + " }"; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }
}
