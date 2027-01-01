// SPDX-License-Identifier: GPL-3.0-or-later
package android.preference;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Parcel;
import android.os.Parcelable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.AbsSavedState;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Set;

@Deprecated
public class Preference implements Comparable<Preference> {
    public interface OnPreferenceChangeListener { boolean onPreferenceChange(Preference preference, Object value); }
    public interface OnPreferenceClickListener { boolean onPreferenceClick(Preference preference); }

    /** The group that it is in, or the list, wants to know. */
    interface Watcher {
        void changed(Preference preference);
        void moved(Preference preference);
    }

    public static final int DEFAULT_ORDER = Integer.MAX_VALUE;
    private static final int[] LOOK = {android.R.attr.icon, android.R.attr.key, android.R.attr.title, android.R.attr.summary, android.R.attr.order, android.R.attr.fragment, android.R.attr.layout,
        android.R.attr.widgetLayout, android.R.attr.enabled, android.R.attr.selectable, android.R.attr.persistent, android.R.attr.dependency, android.R.attr.defaultValue, android.R.attr.shouldDisableView,
        android.R.attr.recycleEnabled, android.R.attr.singleLineTitle, android.R.attr.iconSpaceReserved};

    private final Context context;
    private PreferenceManager manager;
    private PreferenceDataStore store;
    private OnPreferenceChangeListener change;
    private OnPreferenceClickListener click;
    private int order = DEFAULT_ORDER, titleRes, iconRes, layout, widgetLayout;
    private CharSequence title, summary;
    private Drawable icon;
    private String key, fragment, dependency;
    private Intent intent;
    private Bundle extras;
    private boolean enabled = true, selectable = true, persistent = true, shouldDisable = true, recycle = true, singleLine = true, singleLineSet, space;
    private boolean dependencyMet = true, parentMet = true, called;
    private Object defaultValue;
    private ArrayList<Preference> dependents;
    private PreferenceGroup parent;
    Watcher watcher;

    public Preference(Context context, AttributeSet attrs, int style, int otherStyle) {
        this.context = context;
        TypedArray look = context.obtainStyledAttributes(attrs, LOOK, style, otherStyle);
        iconRes = look.getResourceId(0, 0);
        key = look.getString(1);
        titleRes = look.getResourceId(2, 0);
        title = look.getText(2);
        summary = look.getText(3);
        order = look.getInt(4, order);
        fragment = look.getString(5);
        layout = look.getResourceId(6, 0);
        widgetLayout = look.getResourceId(7, 0);
        enabled = look.getBoolean(8, true);
        selectable = look.getBoolean(9, true);
        persistent = look.getBoolean(10, true);
        dependency = look.getString(11);
        if (look.hasValue(12)) defaultValue = onGetDefaultValue(look, 12);
        shouldDisable = look.getBoolean(13, true);
        recycle = look.getBoolean(14, true);
        singleLineSet = look.hasValue(15);
        singleLine = look.getBoolean(15, true);
        space = look.getBoolean(16, false);
        look.recycle();
    }

    public Preference(Context context, AttributeSet attrs, int style) { this(context, attrs, style, 0); }
    public Preference(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.preferenceStyle); }
    public Preference(Context context) { this(context, null); }

    protected Object onGetDefaultValue(TypedArray look, int index) { return null; }

    // ---- What it is

    public void setIntent(Intent intent) { this.intent = intent; }
    public Intent getIntent() { return intent; }
    public void setFragment(String fragment) { this.fragment = fragment; }
    public String getFragment() { return fragment; }
    public void setPreferenceDataStore(PreferenceDataStore store) { this.store = store; }
    public PreferenceDataStore getPreferenceDataStore() { return store != null ? store : manager != null ? manager.getPreferenceDataStore() : null; }

    public Bundle getExtras() {
        if (extras == null) extras = new Bundle();
        return extras;
    }

    public Bundle peekExtras() { return extras; }

    public void setLayoutResource(int layout) {
        // Rows of another look cannot be used again.
        if (layout != this.layout) recycle = false;
        this.layout = layout;
    }

    public int getLayoutResource() { return layout; }

    public void setWidgetLayoutResource(int layout) {
        if (layout != widgetLayout) recycle = false;
        widgetLayout = layout;
    }

    public int getWidgetLayoutResource() { return widgetLayout; }

    public void setOrder(int order) {
        if (order == this.order) return;
        this.order = order;
        notifyHierarchyChanged();
    }

    /** As the group counts them, without telling anybody. */
    void place(int order) { this.order = order; }
    public int getOrder() { return order; }

    public void setTitle(CharSequence title) {
        if (title == null ? this.title == null : title.equals(this.title)) return;
        titleRes = 0;
        this.title = title;
        notifyChanged();
    }

    public void setTitle(int title) {
        setTitle(context.getString(title));
        titleRes = title;
    }

    public int getTitleRes() { return titleRes; }
    public CharSequence getTitle() { return title; }

    public void setIcon(Drawable icon) {
        if (icon == this.icon && (icon != null || iconRes == 0)) return;
        this.icon = icon;
        iconRes = 0;
        notifyChanged();
    }

    public void setIcon(int icon) {
        if (icon == iconRes) return;
        setIcon(icon == 0 ? null : context.getDrawable(icon));
        iconRes = icon;
    }

    public Drawable getIcon() {
        if (icon == null && iconRes != 0) icon = context.getDrawable(iconRes);
        return icon;
    }

    public CharSequence getSummary() { return summary; }

    public void setSummary(CharSequence summary) {
        if (summary == null ? this.summary == null : summary.equals(this.summary)) return;
        this.summary = summary;
        notifyChanged();
    }

    public void setSummary(int summary) { setSummary(context.getString(summary)); }

    public void setEnabled(boolean enabled) {
        if (enabled == this.enabled) return;
        this.enabled = enabled;
        notifyDependencyChange(shouldDisableDependents());
        notifyChanged();
    }

    public boolean isEnabled() { return enabled && dependencyMet && parentMet; }

    public void setSelectable(boolean selectable) {
        if (selectable == this.selectable) return;
        this.selectable = selectable;
        notifyChanged();
    }

    public boolean isSelectable() { return selectable; }

    public void setShouldDisableView(boolean should) {
        shouldDisable = should;
        notifyChanged();
    }

    public boolean getShouldDisableView() { return shouldDisable; }

    public void setRecycleEnabled(boolean recycle) {
        this.recycle = recycle;
        notifyChanged();
    }

    public boolean isRecycleEnabled() { return recycle; }

    public void setSingleLineTitle(boolean single) {
        singleLineSet = true;
        singleLine = single;
        notifyChanged();
    }

    public boolean isSingleLineTitle() { return singleLine; }

    public void setIconSpaceReserved(boolean space) {
        this.space = space;
        notifyChanged();
    }

    public boolean isIconSpaceReserved() { return space; }

    public void setKey(String key) { this.key = key; }
    public String getKey() { return key; }
    public boolean hasKey() { return !TextUtils.isEmpty(key); }
    public boolean isPersistent() { return persistent; }
    protected boolean shouldPersist() { return manager != null && persistent && hasKey(); }
    public void setPersistent(boolean persistent) { this.persistent = persistent; }
    public Context getContext() { return context; }

    // ---- The row

    public View getView(View old, ViewGroup parent) {
        if (old == null) old = onCreateView(parent);
        onBindView(old);
        return old;
    }

    /** Our own row, for those that have no layout. */
    View petrelRow() { return Rows.row(context); }
    /** Puts a control at the end of the row. */
    void petrelWidget(ViewGroup frame) {}

    protected View onCreateView(ViewGroup parent) {
        LayoutInflater inflater = LayoutInflater.from(context);
        View out = layout == 0 ? petrelRow() : inflater.inflate(layout, parent, false);
        View frame = out.findViewById(android.R.id.widget_frame);
        if (!(frame instanceof ViewGroup)) return out;
        if (widgetLayout != 0) inflater.inflate(widgetLayout, (ViewGroup) frame);
        else petrelWidget((ViewGroup) frame);
        frame.setVisibility(((ViewGroup) frame).getChildCount() == 0 ? View.GONE : View.VISIBLE);
        return out;
    }

    private static void show(View view, CharSequence text) {
        if (!(view instanceof TextView)) return;
        boolean empty = TextUtils.isEmpty(text);
        if (!empty) ((TextView) view).setText(text);
        view.setVisibility(empty ? View.GONE : View.VISIBLE);
    }

    protected void onBindView(View view) {
        View title = view.findViewById(android.R.id.title);
        show(title, getTitle());
        if (singleLineSet && title instanceof TextView) ((TextView) title).setSingleLine(singleLine);
        show(view.findViewById(android.R.id.summary), getSummary());
        ImageView image = (ImageView) view.findViewById(android.R.id.icon);
        Drawable icon = getIcon();
        int gone = space ? View.INVISIBLE : View.GONE;
        if (image != null) {
            if (icon != null) image.setImageDrawable(icon);
            image.setVisibility(icon != null ? View.VISIBLE : gone);
        }
        View frame = view.findViewById(android.R.id.icon_frame);
        if (frame != null) frame.setVisibility(icon != null ? View.VISIBLE : gone);
        if (shouldDisable) enable(view, isEnabled());
    }

    private static void enable(View view, boolean enabled) {
        view.setEnabled(enabled);
        if (!(view instanceof ViewGroup)) return;
        ViewGroup group = (ViewGroup) view;
        for (int i = group.getChildCount() - 1; i >= 0; i--) enable(group.getChildAt(i), enabled);
    }

    // ---- Clicks and changes

    protected void onClick() {}

    public void performClick(PreferenceScreen screen) {
        if (!isEnabled()) return;
        onClick();
        if (click != null && click.onPreferenceClick(this)) return;
        if (manager != null && screen != null && manager.treeClick != null && manager.treeClick.onPreferenceTreeClick(screen, this)) return;
        if (intent != null) context.startActivity(intent);
    }

    public boolean onKey(View view, int code, KeyEvent event) { return false; }
    protected boolean callChangeListener(Object value) { return change == null || change.onPreferenceChange(this, value); }
    public void setOnPreferenceChangeListener(OnPreferenceChangeListener listener) { change = listener; }
    public OnPreferenceChangeListener getOnPreferenceChangeListener() { return change; }
    public void setOnPreferenceClickListener(OnPreferenceClickListener listener) { click = listener; }
    public OnPreferenceClickListener getOnPreferenceClickListener() { return click; }
    protected void notifyChanged() { if (watcher != null) watcher.changed(this); }
    protected void notifyHierarchyChanged() { if (watcher != null) watcher.moved(this); }

    public int compareTo(Preference other) {
        if (order != other.order) return order < other.order ? -1 : 1;
        if (title == other.title) return 0;
        return title == null ? 1 : other.title == null ? -1 : title.toString().compareToIgnoreCase(other.title.toString());
    }

    // ---- Its place among the others

    public PreferenceManager getPreferenceManager() { return manager; }
    public PreferenceGroup getParent() { return parent; }
    void parent(PreferenceGroup parent) { this.parent = parent; }

    protected void onAttachedToHierarchy(PreferenceManager manager) {
        this.manager = manager;
        initial();
    }

    private void initial() {
        if (getPreferenceDataStore() != null) onSetInitialValue(true, defaultValue);
        else if (shouldPersist() && getSharedPreferences().contains(key)) onSetInitialValue(true, null);
        else if (defaultValue != null) onSetInitialValue(false, defaultValue);
    }

    protected void onAttachedToActivity() { depend(); }

    private void depend() {
        if (TextUtils.isEmpty(dependency)) return;
        Preference other = findPreferenceInHierarchy(dependency);
        if (other == null) throw new IllegalStateException("Dependency \"" + dependency + "\" not found for preference \"" + key + "\" (title: \"" + title + "\"");
        if (other.dependents == null) other.dependents = new ArrayList<>();
        other.dependents.add(this);
        onDependencyChanged(other, other.shouldDisableDependents());
    }

    private void independ() {
        Preference other = dependency == null ? null : findPreferenceInHierarchy(dependency);
        if (other != null && other.dependents != null) other.dependents.remove(this);
    }

    protected Preference findPreferenceInHierarchy(String key) { return TextUtils.isEmpty(key) || manager == null ? null : manager.findPreference(key); }

    public void notifyDependencyChange(boolean disable) {
        if (dependents != null) for (int i = 0; i < dependents.size(); i++) dependents.get(i).onDependencyChanged(this, disable);
    }

    public void onDependencyChanged(Preference other, boolean disable) {
        if (dependencyMet != disable) return;
        dependencyMet = !disable;
        notifyDependencyChange(shouldDisableDependents());
        notifyChanged();
    }

    public void onParentChanged(Preference parent, boolean disable) {
        if (parentMet != disable) return;
        parentMet = !disable;
        notifyDependencyChange(shouldDisableDependents());
        notifyChanged();
    }

    public boolean shouldDisableDependents() { return !isEnabled(); }

    public void setDependency(String dependency) {
        independ();
        this.dependency = dependency;
        if (manager != null) depend();
    }

    public String getDependency() { return dependency; }
    protected void onPrepareForRemoval() { independ(); }

    // ---- The value

    public void setDefaultValue(Object value) { defaultValue = value; }
    protected void onSetInitialValue(boolean restore, Object value) {}
    public SharedPreferences getSharedPreferences() { return manager == null || getPreferenceDataStore() != null ? null : manager.getSharedPreferences(); }
    public SharedPreferences.Editor getEditor() { return manager == null || getPreferenceDataStore() != null ? null : manager.getEditor(); }
    public boolean shouldCommit() { return manager != null && manager.shouldCommit(); }
    private void keep(SharedPreferences.Editor editor) { if (manager.shouldCommit()) editor.apply(); }

    protected boolean persistString(String value) {
        if (!shouldPersist()) return false;
        if (TextUtils.equals(value, getPersistedString(null))) return true;
        PreferenceDataStore store = getPreferenceDataStore();
        if (store != null) store.putString(key, value);
        else keep(manager.getEditor().putString(key, value));
        return true;
    }

    protected String getPersistedString(String otherwise) {
        if (!shouldPersist()) return otherwise;
        PreferenceDataStore store = getPreferenceDataStore();
        return store != null ? store.getString(key, otherwise) : manager.getSharedPreferences().getString(key, otherwise);
    }

    public boolean persistStringSet(Set<String> value) {
        if (!shouldPersist()) return false;
        if (value.equals(getPersistedStringSet(null))) return true;
        PreferenceDataStore store = getPreferenceDataStore();
        if (store != null) store.putStringSet(key, value);
        else keep(manager.getEditor().putStringSet(key, value));
        return true;
    }

    public Set<String> getPersistedStringSet(Set<String> otherwise) {
        if (!shouldPersist()) return otherwise;
        PreferenceDataStore store = getPreferenceDataStore();
        return store != null ? store.getStringSet(key, otherwise) : manager.getSharedPreferences().getStringSet(key, otherwise);
    }

    protected boolean persistInt(int value) {
        if (!shouldPersist()) return false;
        if (value == getPersistedInt(~value)) return true;
        PreferenceDataStore store = getPreferenceDataStore();
        if (store != null) store.putInt(key, value);
        else keep(manager.getEditor().putInt(key, value));
        return true;
    }

    protected int getPersistedInt(int otherwise) {
        if (!shouldPersist()) return otherwise;
        PreferenceDataStore store = getPreferenceDataStore();
        return store != null ? store.getInt(key, otherwise) : manager.getSharedPreferences().getInt(key, otherwise);
    }

    protected boolean persistFloat(float value) {
        if (!shouldPersist()) return false;
        if (value == getPersistedFloat(Float.NaN)) return true;
        PreferenceDataStore store = getPreferenceDataStore();
        if (store != null) store.putFloat(key, value);
        else keep(manager.getEditor().putFloat(key, value));
        return true;
    }

    protected float getPersistedFloat(float otherwise) {
        if (!shouldPersist()) return otherwise;
        PreferenceDataStore store = getPreferenceDataStore();
        return store != null ? store.getFloat(key, otherwise) : manager.getSharedPreferences().getFloat(key, otherwise);
    }

    protected boolean persistLong(long value) {
        if (!shouldPersist()) return false;
        if (value == getPersistedLong(~value)) return true;
        PreferenceDataStore store = getPreferenceDataStore();
        if (store != null) store.putLong(key, value);
        else keep(manager.getEditor().putLong(key, value));
        return true;
    }

    protected long getPersistedLong(long otherwise) {
        if (!shouldPersist()) return otherwise;
        PreferenceDataStore store = getPreferenceDataStore();
        return store != null ? store.getLong(key, otherwise) : manager.getSharedPreferences().getLong(key, otherwise);
    }

    protected boolean persistBoolean(boolean value) {
        if (!shouldPersist()) return false;
        if (value == getPersistedBoolean(!value)) return true;
        PreferenceDataStore store = getPreferenceDataStore();
        if (store != null) store.putBoolean(key, value);
        else keep(manager.getEditor().putBoolean(key, value));
        return true;
    }

    protected boolean getPersistedBoolean(boolean otherwise) {
        if (!shouldPersist()) return otherwise;
        PreferenceDataStore store = getPreferenceDataStore();
        return store != null ? store.getBoolean(key, otherwise) : manager.getSharedPreferences().getBoolean(key, otherwise);
    }

    public String toString() {
        StringBuilder out = new StringBuilder();
        if (!TextUtils.isEmpty(title)) out.append(title).append(' ');
        CharSequence summary = getSummary();
        if (!TextUtils.isEmpty(summary)) out.append(summary).append(' ');
        if (out.length() > 0) out.setLength(out.length() - 1);
        return out.toString();
    }

    // ---- State

    public static class BaseSavedState extends AbsSavedState {
        public static final Parcelable.Creator<BaseSavedState> CREATOR = new Parcelable.Creator<BaseSavedState>() {
            public BaseSavedState createFromParcel(Parcel in) { return new BaseSavedState(in); }
            public BaseSavedState[] newArray(int size) { return new BaseSavedState[size]; }
        };

        public BaseSavedState(Parcel in) { super(in); }
        public BaseSavedState(Parcelable state) { super(state); }
    }

    /** One value beside the state of the class above. */
    static final class Kept extends BaseSavedState {
        final Object value;

        Kept(Parcelable state, Object value) {
            super(state);
            this.value = value;
        }
    }

    public void saveHierarchyState(Bundle out) { dispatchSaveInstanceState(out); }

    void dispatchSaveInstanceState(Bundle out) {
        if (!hasKey()) return;
        called = false;
        Parcelable state = onSaveInstanceState();
        if (!called) throw new IllegalStateException("Derived class did not call super.onSaveInstanceState()");
        if (state != null) out.putParcelable(key, state);
    }

    protected Parcelable onSaveInstanceState() {
        called = true;
        return BaseSavedState.EMPTY_STATE;
    }

    public void restoreHierarchyState(Bundle in) { dispatchRestoreInstanceState(in); }

    void dispatchRestoreInstanceState(Bundle in) {
        Parcelable state = hasKey() ? in.getParcelable(key) : null;
        if (state == null) return;
        called = false;
        onRestoreInstanceState(state);
        if (!called) throw new IllegalStateException("Derived class did not call super.onRestoreInstanceState()");
    }

    protected void onRestoreInstanceState(Parcelable state) {
        called = true;
        if (state != BaseSavedState.EMPTY_STATE && state != null) throw new IllegalArgumentException("Wrong state class -- expecting Preference State");
    }
}
