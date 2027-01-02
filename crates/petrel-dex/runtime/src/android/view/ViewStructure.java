// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.graphics.Matrix;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.LocaleList;
import android.view.autofill.AutofillId;
import android.view.autofill.AutofillValue;

/** What a view tells a helper about itself. Nobody asks for that here. */
public abstract class ViewStructure {
    public abstract void setId(int id, String packageName, String typeName, String entryName);
    public abstract void setDimens(int left, int top, int scrollX, int scrollY, int width, int height);
    public abstract void setTransformation(Matrix matrix);
    public abstract void setElevation(float elevation);
    public abstract void setAlpha(float alpha);
    public abstract void setVisibility(int visibility);
    public abstract void setEnabled(boolean state);
    public abstract void setClickable(boolean state);
    public abstract void setLongClickable(boolean state);
    public abstract void setContextClickable(boolean state);
    public abstract void setFocusable(boolean state);
    public abstract void setFocused(boolean state);
    public abstract void setAccessibilityFocused(boolean state);
    public abstract void setCheckable(boolean state);
    public abstract void setChecked(boolean state);
    public abstract void setSelected(boolean state);
    public abstract void setActivated(boolean state);
    public abstract void setOpaque(boolean opaque);
    public abstract void setClassName(String name);
    public abstract void setContentDescription(CharSequence text);
    public abstract void setText(CharSequence text);
    public abstract void setText(CharSequence text, int from, int to);
    public abstract void setTextStyle(float size, int ink, int paper, int style);
    public abstract void setTextLines(int[] starts, int[] baselines);
    public void setTextIdEntry(String name) {}
    public abstract void setHint(CharSequence hint);
    public void setHintIdEntry(String name) {}
    public abstract CharSequence getText();
    public abstract int getTextSelectionStart();
    public abstract int getTextSelectionEnd();
    public abstract CharSequence getHint();
    public abstract Bundle getExtras();
    public abstract boolean hasExtras();
    public abstract void setChildCount(int count);
    public abstract int addChildCount(int count);
    public abstract int getChildCount();
    public abstract ViewStructure newChild(int index);
    public abstract ViewStructure asyncNewChild(int index);
    public abstract AutofillId getAutofillId();
    public abstract void setAutofillId(AutofillId id);
    public abstract void setAutofillId(AutofillId parent, int id);
    public abstract void setAutofillType(int type);
    public abstract void setAutofillHints(String[] hints);
    public abstract void setAutofillValue(AutofillValue value);
    public abstract void setAutofillOptions(CharSequence[] options);
    public void setImportantForAutofill(int mode) {}
    public void setReceiveContentMimeTypes(String[] types) {}
    public abstract void setInputType(int type);
    public abstract void setDataIsSensitive(boolean sensitive);
    public void setMinTextEms(int count) {}
    public void setMaxTextEms(int count) {}
    public void setMaxTextLength(int count) {}
    public abstract void asyncCommit();
    public abstract Rect getTempRect();
    public abstract void setWebDomain(String domain);
    public abstract void setLocaleList(LocaleList list);
    public abstract HtmlInfo.Builder newHtmlInfoBuilder(String tag);
    public abstract void setHtmlInfo(HtmlInfo info);

    public abstract static class HtmlInfo {
        public abstract String getTag();
        public abstract java.util.List<android.util.Pair<String, String>> getAttributes();

        public abstract static class Builder {
            public abstract Builder addAttribute(String name, String value);
            public abstract HtmlInfo build();
        }
    }
}
