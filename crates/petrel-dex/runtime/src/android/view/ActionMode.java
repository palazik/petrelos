// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.graphics.Rect;

public abstract class ActionMode {
    public static final int TYPE_PRIMARY = 0, TYPE_FLOATING = 1, DEFAULT_HIDE_DURATION = -1;

    public interface Callback {
        boolean onCreateActionMode(ActionMode mode, Menu menu);
        boolean onPrepareActionMode(ActionMode mode, Menu menu);
        boolean onActionItemClicked(ActionMode mode, MenuItem item);
        void onDestroyActionMode(ActionMode mode);
    }

    public abstract static class Callback2 implements Callback {
        public void onGetContentRect(ActionMode mode, View view, Rect out) { if (view != null) out.set(0, 0, view.getWidth(), view.getHeight()); }
    }

    private Object tag;
    private boolean optional;
    private int type;

    public ActionMode() {}
    public void setTag(Object tag) { this.tag = tag; }
    public Object getTag() { return tag; }
    public abstract void setTitle(CharSequence title);
    public abstract void setTitle(int title);
    public abstract void setSubtitle(CharSequence subtitle);
    public abstract void setSubtitle(int subtitle);
    public void setTitleOptionalHint(boolean on) { optional = on; }
    public boolean getTitleOptionalHint() { return optional; }
    public boolean isTitleOptional() { return optional; }
    public abstract void setCustomView(View view);
    public void setType(int type) { this.type = type; }
    public int getType() { return type; }
    public abstract void invalidate();
    public void invalidateContentRect() {}
    public void hide(long time) {}
    public abstract void finish();
    public abstract Menu getMenu();
    public abstract CharSequence getTitle();
    public abstract CharSequence getSubtitle();
    public abstract View getCustomView();
    public abstract MenuInflater getMenuInflater();
    public void onWindowFocusChanged(boolean has) {}
}
