// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.Resources;
import android.database.Cursor;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

public abstract class ResourceCursorAdapter extends CursorAdapter {
    private final LayoutInflater inflater;
    private LayoutInflater dropDownInflater;
    private int layout, dropDown;

    @Deprecated
    public ResourceCursorAdapter(Context context, int layout, Cursor c) {
        super(context, c);
        this.layout = dropDown = layout;
        inflater = dropDownInflater = LayoutInflater.from(context);
    }

    public ResourceCursorAdapter(Context context, int layout, Cursor c, boolean autoRequery) {
        super(context, c, autoRequery);
        this.layout = dropDown = layout;
        inflater = dropDownInflater = LayoutInflater.from(context);
    }

    public ResourceCursorAdapter(Context context, int layout, Cursor c, int flags) {
        super(context, c, flags);
        this.layout = dropDown = layout;
        inflater = dropDownInflater = LayoutInflater.from(context);
    }

    @Override public void setDropDownViewTheme(Resources.Theme theme) {
        super.setDropDownViewTheme(theme);
        if (theme == null) dropDownInflater = null;
        else if (theme == inflater.getContext().getTheme()) dropDownInflater = inflater;
        else dropDownInflater = LayoutInflater.from(new ContextThemeWrapper(mContext, theme));
    }

    @Override public View newView(Context context, Cursor cursor, ViewGroup parent) { return inflater.inflate(layout, parent, false); }

    @Override public View newDropDownView(Context context, Cursor cursor, ViewGroup parent) {
        return (dropDownInflater == null ? inflater : dropDownInflater).inflate(dropDown, parent, false);
    }

    public void setViewResource(int layout) { this.layout = layout; }
    public void setDropDownViewResource(int dropDownLayout) { dropDown = dropDownLayout; }
}
