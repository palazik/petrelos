// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.textclassifier;

import android.app.RemoteAction;
import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.LocaleList;
import android.view.View;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;

/** What a part of a text is, and what can be done with it. */
public final class TextClassification {
    public static final TextClassification EMPTY = new Builder().build();
    private final Builder from;

    private TextClassification(Builder from) { this.from = from; }

    public String getText() { return from.text; }
    public int getEntityCount() { return from.kinds.size(); }
    public String getEntity(int index) { return TextSelection.sorted(from.kinds).get(index); }
    public float getConfidenceScore(String kind) { return from.kinds.containsKey(kind) ? from.kinds.get(kind) : 0; }
    public List<RemoteAction> getActions() { return from.actions; }
    public Drawable getIcon() { return from.icon; }
    public CharSequence getLabel() { return from.label; }
    public Intent getIntent() { return from.intent; }
    public View.OnClickListener getOnClickListener() { return from.listener; }
    public String getId() { return from.id; }
    public Bundle getExtras() { return from.extras; }

    public static final class Builder {
        private final LinkedHashMap<String, Float> kinds = new LinkedHashMap<>();
        private final ArrayList<RemoteAction> actions = new ArrayList<>();
        private String text, label, id;
        private Drawable icon;
        private Intent intent;
        private View.OnClickListener listener;
        private Bundle extras = Bundle.EMPTY;

        public Builder setText(String text) { this.text = text; return this; }
        public Builder setEntityType(String kind, float sure) { kinds.put(kind, sure); return this; }
        public Builder addAction(RemoteAction action) { actions.add(action); return this; }
        public Builder addActions(Collection<RemoteAction> all) { actions.addAll(all); return this; }
        public Builder setIcon(Drawable icon) { this.icon = icon; return this; }
        public Builder setLabel(String label) { this.label = label; return this; }
        public Builder setIntent(Intent intent) { this.intent = intent; return this; }
        public Builder setOnClickListener(View.OnClickListener listener) { this.listener = listener; return this; }
        public Builder setId(String id) { this.id = id; return this; }
        public Builder setExtras(Bundle extras) { this.extras = extras; return this; }
        public TextClassification build() { return new TextClassification(this); }
    }

    public static final class Request {
        private final Builder from;

        private Request(Builder from) { this.from = from; }

        public CharSequence getText() { return from.text; }
        public int getStartIndex() { return from.start; }
        public int getEndIndex() { return from.end; }
        public LocaleList getDefaultLocales() { return from.languages; }
        public ZonedDateTime getReferenceTime() { return from.time; }
        public String getCallingPackageName() { return null; }
        public Bundle getExtras() { return from.extras; }

        public static final class Builder {
            private final CharSequence text;
            private final int start, end;
            private LocaleList languages;
            private ZonedDateTime time;
            private Bundle extras = Bundle.EMPTY;

            public Builder(CharSequence text, int start, int end) { TextSelection.part(text, start, end); this.text = text; this.start = start; this.end = end; }
            public Builder setDefaultLocales(LocaleList languages) { this.languages = languages; return this; }
            public Builder setReferenceTime(ZonedDateTime time) { this.time = time; return this; }
            public Builder setExtras(Bundle extras) { this.extras = extras; return this; }
            public Request build() { return new Request(this); }
        }
    }
}
