// SPDX-License-Identifier: GPL-3.0-or-later
package android.preference;

import android.content.Context;
import android.content.res.TypedArray;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.AttributeSet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Deprecated
public abstract class PreferenceGroup extends Preference {
    private static final int[] LOOK = {android.R.attr.orderingFromXml};
    private final List<Preference> all = new ArrayList<>();
    private boolean asAdded = true, attached;
    private int next;

    public PreferenceGroup(Context context, AttributeSet attrs, int style, int otherStyle) {
        super(context, attrs, style, otherStyle);
        TypedArray look = context.obtainStyledAttributes(attrs, LOOK, style, otherStyle);
        asAdded = look.getBoolean(0, true);
        look.recycle();
    }

    public PreferenceGroup(Context context, AttributeSet attrs, int style) { this(context, attrs, style, 0); }
    public PreferenceGroup(Context context, AttributeSet attrs) { this(context, attrs, 0); }

    public void setOrderingAsAdded(boolean asAdded) { this.asAdded = asAdded; }
    public boolean isOrderingAsAdded() { return asAdded; }
    public void addItemFromInflater(Preference preference) { addPreference(preference); }
    public int getPreferenceCount() { return all.size(); }
    public Preference getPreference(int index) { return all.get(index); }

    public boolean addPreference(Preference one) {
        if (all.contains(one)) return true;
        if (one.getOrder() == DEFAULT_ORDER) {
            if (asAdded) one.place(next++);
            if (one instanceof PreferenceGroup) ((PreferenceGroup) one).setOrderingAsAdded(asAdded);
        }
        if (!onPrepareAddPreference(one)) return false;
        synchronized (this) {
            int at = Collections.binarySearch(all, one);
            // Behind those that count the same.
            if (at < 0) at = -at - 1;
            else while (at < all.size() && all.get(at).compareTo(one) == 0) at++;
            all.add(at, one);
        }
        one.parent(this);
        one.onAttachedToHierarchy(getPreferenceManager());
        if (attached) one.onAttachedToActivity();
        notifyHierarchyChanged();
        return true;
    }

    private boolean remove(Preference one) {
        synchronized (this) {
            one.onPrepareForRemoval();
            if (one.getParent() == this) one.parent(null);
            return all.remove(one);
        }
    }

    public boolean removePreference(Preference one) {
        boolean out = remove(one);
        notifyHierarchyChanged();
        return out;
    }

    public void removeAll() {
        synchronized (this) {
            for (int i = all.size() - 1; i >= 0; i--) remove(all.get(0));
        }
        notifyHierarchyChanged();
    }

    protected boolean onPrepareAddPreference(Preference one) {
        one.onParentChanged(this, shouldDisableDependents());
        return true;
    }

    public Preference findPreference(CharSequence key) {
        if (TextUtils.equals(getKey(), key)) return this;
        for (int i = 0; i < all.size(); i++) {
            Preference one = all.get(i);
            if (one.getKey() != null && one.getKey().contentEquals(key)) return one;
            Preference out = one instanceof PreferenceGroup ? ((PreferenceGroup) one).findPreference(key) : null;
            if (out != null) return out;
        }
        return null;
    }

    protected boolean isOnSameScreenAsChildren() { return true; }

    protected void onAttachedToActivity() {
        super.onAttachedToActivity();
        attached = true;
        for (int i = 0; i < all.size(); i++) all.get(i).onAttachedToActivity();
    }

    protected void onPrepareForRemoval() {
        super.onPrepareForRemoval();
        attached = false;
    }

    public void notifyDependencyChange(boolean disable) {
        super.notifyDependencyChange(disable);
        for (int i = 0; i < all.size(); i++) all.get(i).onParentChanged(this, disable);
    }

    void sort() {
        synchronized (this) {
            Collections.sort(all);
        }
    }

    protected void dispatchSaveInstanceState(Bundle out) {
        super.dispatchSaveInstanceState(out);
        for (int i = 0; i < all.size(); i++) all.get(i).dispatchSaveInstanceState(out);
    }

    protected void dispatchRestoreInstanceState(Bundle in) {
        super.dispatchRestoreInstanceState(in);
        for (int i = 0; i < all.size(); i++) all.get(i).dispatchRestoreInstanceState(in);
    }
}
