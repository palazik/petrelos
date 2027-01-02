// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.textclassifier;

import android.os.Bundle;
import android.os.LocaleList;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

/** Which part of a text belongs together, and what it may be. */
public final class TextSelection {
    private final Builder from;

    private TextSelection(Builder from) { this.from = from; }

    public int getSelectionStartIndex() { return from.start; }
    public int getSelectionEndIndex() { return from.end; }
    public int getEntityCount() { return from.kinds.size(); }
    public String getEntity(int index) { return sorted(from.kinds).get(index); }
    public float getConfidenceScore(String kind) { return from.kinds.containsKey(kind) ? from.kinds.get(kind) : 0; }
    public String getId() { return from.id; }
    public TextClassification getTextClassification() { return from.about; }
    public Bundle getExtras() { return from.extras; }

    /** The surest first. */
    static ArrayList<String> sorted(Map<String, Float> kinds) {
        ArrayList<String> all = new ArrayList<>(kinds.keySet());
        all.sort((a, b) -> Float.compare(kinds.get(b), kinds.get(a)));
        return all;
    }

    static void part(CharSequence text, int start, int end) {
        java.util.Objects.requireNonNull(text);
        if (start < 0 || end > text.length() || end <= start) throw new IllegalArgumentException("from " + start + " to " + end + " of " + text.length());
    }

    public static final class Builder {
        final int start, end;
        final LinkedHashMap<String, Float> kinds = new LinkedHashMap<>();
        String id;
        TextClassification about;
        Bundle extras = Bundle.EMPTY;

        public Builder(int start, int end) {
            if (start < 0 || end <= start) throw new IllegalArgumentException("from " + start + " to " + end);
            this.start = start;
            this.end = end;
        }

        public Builder setEntityType(String kind, float sure) { kinds.put(kind, sure); return this; }
        public Builder setId(String id) { this.id = id; return this; }
        public Builder setTextClassification(TextClassification about) { this.about = about; return this; }
        public Builder setExtras(Bundle extras) { this.extras = extras; return this; }
        public TextSelection build() { return new TextSelection(this); }
    }

    public static final class Request {
        private final Builder from;

        private Request(Builder from) { this.from = from; }

        public CharSequence getText() { return from.text; }
        public int getStartIndex() { return from.start; }
        public int getEndIndex() { return from.end; }
        public LocaleList getDefaultLocales() { return from.languages; }
        public String getCallingPackageName() { return null; }
        public boolean shouldIncludeTextClassification() { return from.both; }
        public Bundle getExtras() { return from.extras; }

        public static final class Builder {
            private final CharSequence text;
            private final int start, end;
            private LocaleList languages;
            private boolean both;
            private Bundle extras = Bundle.EMPTY;

            public Builder(CharSequence text, int start, int end) { part(text, start, end); this.text = text; this.start = start; this.end = end; }
            public Builder setDefaultLocales(LocaleList languages) { this.languages = languages; return this; }
            public Builder setIncludeTextClassification(boolean both) { this.both = both; return this; }
            public Builder setExtras(Bundle extras) { this.extras = extras; return this; }
            public Request build() { return new Request(this); }
        }
    }
}
