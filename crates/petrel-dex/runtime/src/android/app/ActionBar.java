// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.ActionMode;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.SpinnerAdapter;

public abstract class ActionBar {
    public static final int DISPLAY_USE_LOGO = 1, DISPLAY_SHOW_HOME = 2, DISPLAY_HOME_AS_UP = 4, DISPLAY_SHOW_TITLE = 8, DISPLAY_SHOW_CUSTOM = 16,
        DISPLAY_TITLE_MULTIPLE_LINES = 32, NAVIGATION_MODE_STANDARD = 0, NAVIGATION_MODE_LIST = 1, NAVIGATION_MODE_TABS = 2;

    public interface OnNavigationListener {
        boolean onNavigationItemSelected(int position, long id);
    }

    public interface OnMenuVisibilityListener {
        void onMenuVisibilityChanged(boolean visible);
    }

    public interface TabListener {
        void onTabSelected(Tab tab, FragmentTransaction transaction);
        void onTabUnselected(Tab tab, FragmentTransaction transaction);
        void onTabReselected(Tab tab, FragmentTransaction transaction);
    }

    public abstract static class Tab {
        public static final int INVALID_POSITION = -1;

        public abstract int getPosition();
        public abstract Drawable getIcon();
        public abstract CharSequence getText();
        public abstract Tab setIcon(Drawable icon);
        public abstract Tab setIcon(int id);
        public abstract Tab setText(CharSequence text);
        public abstract Tab setText(int id);
        public abstract Tab setCustomView(View view);
        public abstract Tab setCustomView(int layout);
        public abstract View getCustomView();
        public abstract Tab setTag(Object tag);
        public abstract Object getTag();
        public abstract Tab setTabListener(TabListener listener);
        public abstract void select();
        public abstract Tab setContentDescription(int id);
        public abstract Tab setContentDescription(CharSequence text);
        public abstract CharSequence getContentDescription();
    }

    public static class LayoutParams extends ViewGroup.MarginLayoutParams {
        private static final int[] LOOK = {android.R.attr.layout_gravity};
        public int gravity = Gravity.NO_GRAVITY;

        public LayoutParams(Context context, AttributeSet attrs) {
            super(context, attrs);
            TypedArray look = context.obtainStyledAttributes(attrs, LOOK);
            gravity = look.getInt(0, Gravity.NO_GRAVITY);
            look.recycle();
        }

        public LayoutParams(int width, int height) {
            super(width, height);
            gravity = Gravity.CENTER_VERTICAL | Gravity.START;
        }

        public LayoutParams(int width, int height, int gravity) {
            super(width, height);
            this.gravity = gravity;
        }

        public LayoutParams(int gravity) {
            this(WRAP_CONTENT, MATCH_PARENT, gravity);
        }

        public LayoutParams(LayoutParams from) {
            super(from);
            gravity = from.gravity;
        }

        public LayoutParams(ViewGroup.LayoutParams from) {
            super(from);
        }
    }

    public abstract void setCustomView(View view);
    public abstract void setCustomView(View view, LayoutParams params);
    public abstract void setCustomView(int layout);
    public abstract void setIcon(int id);
    public abstract void setIcon(Drawable icon);
    public abstract void setLogo(int id);
    public abstract void setLogo(Drawable logo);
    public abstract void setListNavigationCallbacks(SpinnerAdapter adapter, OnNavigationListener listener);
    public abstract void setSelectedNavigationItem(int position);
    public abstract int getSelectedNavigationIndex();
    public abstract int getNavigationItemCount();
    public abstract void setTitle(CharSequence title);
    public abstract void setTitle(int id);
    public abstract void setSubtitle(CharSequence subtitle);
    public abstract void setSubtitle(int id);
    public abstract void setDisplayOptions(int options);
    public abstract void setDisplayOptions(int options, int mask);
    public abstract void setDisplayUseLogoEnabled(boolean on);
    public abstract void setDisplayShowHomeEnabled(boolean on);
    public abstract void setDisplayHomeAsUpEnabled(boolean on);
    public abstract void setDisplayShowTitleEnabled(boolean on);
    public abstract void setDisplayShowCustomEnabled(boolean on);
    public abstract void setBackgroundDrawable(Drawable drawable);
    public void setStackedBackgroundDrawable(Drawable drawable) {}
    public void setSplitBackgroundDrawable(Drawable drawable) {}
    public abstract View getCustomView();
    public abstract CharSequence getTitle();
    public abstract CharSequence getSubtitle();
    public abstract int getNavigationMode();
    public abstract void setNavigationMode(int mode);
    public abstract int getDisplayOptions();
    public abstract Tab newTab();
    public abstract void addTab(Tab tab);
    public abstract void addTab(Tab tab, boolean selected);
    public abstract void addTab(Tab tab, int position);
    public abstract void addTab(Tab tab, int position, boolean selected);
    public abstract void removeTab(Tab tab);
    public abstract void removeTabAt(int position);
    public abstract void removeAllTabs();
    public abstract void selectTab(Tab tab);
    public abstract Tab getSelectedTab();
    public abstract Tab getTabAt(int index);
    public abstract int getTabCount();
    public abstract int getHeight();
    public abstract void show();
    public abstract void hide();
    public abstract boolean isShowing();
    public abstract void addOnMenuVisibilityListener(OnMenuVisibilityListener listener);
    public abstract void removeOnMenuVisibilityListener(OnMenuVisibilityListener listener);
    public void setHomeButtonEnabled(boolean on) {}
    public Context getThemedContext() { return null; }
    public void setHomeAsUpIndicator(Drawable indicator) {}
    public void setHomeAsUpIndicator(int id) {}
    public void setHomeActionContentDescription(CharSequence text) {}
    public void setHomeActionContentDescription(int id) {}
    public void setHideOnContentScrollEnabled(boolean on) { if (on) throw new UnsupportedOperationException("Hide on content scroll is not supported in this action bar configuration."); }
    public boolean isHideOnContentScrollEnabled() { return false; }
    public int getHideOffset() { return 0; }
    public void setHideOffset(int offset) { if (offset != 0) throw new UnsupportedOperationException("Setting an explicit action bar hide offset is not supported in this action bar configuration."); }
    public void setElevation(float elevation) { if (elevation != 0) throw new UnsupportedOperationException("Setting a non-zero elevation is not supported in this action bar configuration."); }
    public float getElevation() { return 0; }
    public void setDefaultDisplayHomeAsUpEnabled(boolean on) {}
    public void setShowHideAnimationEnabled(boolean on) {}
    public void onConfigurationChanged(Configuration now) {}
    public void dispatchMenuVisibilityChanged(boolean visible) {}
    public ActionMode startActionMode(ActionMode.Callback callback) { return null; }
    public boolean openOptionsMenu() { return false; }
    public boolean closeOptionsMenu() { return false; }
    public boolean invalidateOptionsMenu() { return false; }
    public boolean onMenuKeyEvent(KeyEvent event) { return false; }
    public boolean onKeyShortcut(int code, KeyEvent event) { return false; }
    public boolean collapseActionView() { return false; }
    public void setWindowTitle(CharSequence title) {}
    public void onDestroy() {}
}
