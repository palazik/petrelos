// SPDX-License-Identifier: GPL-3.0-or-later
package android.preference;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;

@Deprecated
public class PreferenceCategory extends PreferenceGroup {
    public PreferenceCategory(Context context, AttributeSet attrs, int style, int otherStyle) { super(context, attrs, style, otherStyle); }
    public PreferenceCategory(Context context, AttributeSet attrs, int style) { this(context, attrs, style, 0); }
    public PreferenceCategory(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.preferenceCategoryStyle); }
    public PreferenceCategory(Context context) { this(context, null); }

    View petrelRow() { return Rows.category(getContext()); }

    protected boolean onPrepareAddPreference(Preference one) {
        if (one instanceof PreferenceCategory) throw new IllegalArgumentException("Cannot add a PreferenceCategory directly to a PreferenceCategory");
        return super.onPrepareAddPreference(one);
    }

    /** It is only a headline. */
    public boolean isEnabled() { return false; }
    public boolean shouldDisableDependents() { return !super.isEnabled(); }
}
