// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.app.ActionBar;
import android.app.Activity;
import android.app.FragmentTransaction;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.AdapterView;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.SpinnerAdapter;
import android.widget.TextView;
import android.widget.Toolbar;
import java.util.ArrayList;

/** An action bar that is a toolbar. */
public final class ToolbarActionBar extends ActionBar {
    private final Toolbar bar;
    private final Window.Callback callback;
    private final ArrayList<OnMenuVisibilityListener> listeners = new ArrayList<>();
    private final ArrayList<OwnTab> tabs = new ArrayList<>();
    private CharSequence title, upText;
    private boolean titleSet, given, showing = true;
    private int options, mode;
    private Drawable icon, logo, up;
    private View custom;
    private Spinner spinner;
    private HorizontalScrollView tabScroll;
    private LinearLayout tabRow;
    private OwnTab selected;
    private Menus menu;

    public ToolbarActionBar(Toolbar bar, Window.Callback callback) {
        this.bar = bar;
        this.callback = callback;
        title = bar.getTitle();
        titleSet = title != null;
        options = DISPLAY_SHOW_TITLE | (bar.getNavigationIcon() != null ? DISPLAY_HOME_AS_UP : 0);
        up = bar.getNavigationIcon();
        bar.setNavigationOnClickListener(view -> {
            Menus menu = new Menus(bar.getContext());
            callback.onMenuItemSelected(Window.FEATURE_OPTIONS_PANEL, menu.add(0, android.R.id.home, 0, title));
        });
    }

    /** The app brought this toolbar itself, so the menu is for this class to show. */
    public ToolbarActionBar petrelGive(CharSequence title) {
        given = true;
        setWindowTitle(title);
        bar.setOnMenuItemClickListener(item -> callback.onMenuItemSelected(Window.FEATURE_OPTIONS_PANEL, item));
        return this;
    }

    public boolean petrelGiven() { return given; }

    private final Runnable fill = this::fill;

    private void fill() {
        Menu menu = bar.getMenu();
        menu.clear();
        if (!callback.onCreatePanelMenu(Window.FEATURE_OPTIONS_PANEL, menu) || !callback.onPreparePanel(Window.FEATURE_OPTIONS_PANEL, null, menu)) menu.clear();
    }

    public boolean invalidateOptionsMenu() {
        if (!given) return false;
        bar.removeCallbacks(fill);
        bar.post(fill);
        return true;
    }

    public void onDestroy() { bar.removeCallbacks(fill); }
    public boolean openOptionsMenu() { return bar.showOverflowMenu(); }
    public boolean closeOptionsMenu() { return bar.hideOverflowMenu(); }

    public boolean collapseActionView() {
        if (!bar.hasExpandedActionView()) return false;
        bar.collapseActionView();
        return true;
    }

    public boolean onMenuKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_UP) openOptionsMenu();
        return true;
    }

    public boolean onKeyShortcut(int code, KeyEvent event) { return given && bar.getMenu().performShortcut(code, event, 0); }

    // ---- What it shows

    private void show(int changed) {
        boolean titled = (options & DISPLAY_SHOW_TITLE) != 0;
        if ((changed & DISPLAY_SHOW_TITLE) != 0) {
            bar.setTitle(titled ? title : null);
            bar.setSubtitle(titled ? subtitle : null);
        }
        if ((changed & DISPLAY_HOME_AS_UP) != 0) {
            boolean back = (options & DISPLAY_HOME_AS_UP) != 0;
            bar.setNavigationIcon(!back ? null : up != null ? up : Looks.drawable(bar.getContext(), android.R.attr.homeAsUpIndicator));
            bar.setNavigationContentDescription(!back ? null : upText != null ? upText : "Navigate up");
        }
        if ((changed & (DISPLAY_SHOW_HOME | DISPLAY_USE_LOGO)) != 0) {
            bar.setLogo((options & DISPLAY_SHOW_HOME) == 0 ? null : (options & DISPLAY_USE_LOGO) != 0 && logo != null ? logo : icon);
        }
        if ((changed & DISPLAY_SHOW_CUSTOM) != 0 && custom != null) {
            if (custom.getParent() == bar) bar.removeView(custom);
            if ((options & DISPLAY_SHOW_CUSTOM) != 0) bar.addView(custom);
        }
    }

    private CharSequence subtitle;

    private CharSequence text(int id) { return id == 0 ? null : bar.getContext().getText(id); }

    public void setCustomView(View view) { setCustomView(view, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)); }

    public void setCustomView(View view, LayoutParams params) {
        if (custom != null && custom.getParent() == bar) bar.removeView(custom);
        custom = view;
        if (view != null) {
            Toolbar.LayoutParams own = new Toolbar.LayoutParams(params.width, params.height, params.gravity);
            own.setMargins(params.leftMargin, params.topMargin, params.rightMargin, params.bottomMargin);
            view.setLayoutParams(own);
        }
        show(DISPLAY_SHOW_CUSTOM);
    }

    public void setCustomView(int layout) { setCustomView(LayoutInflater.from(bar.getContext()).inflate(layout, bar, false)); }
    public View getCustomView() { return custom; }
    public void setIcon(int id) { setIcon(id == 0 ? null : bar.getContext().getDrawable(id)); }

    public void setIcon(Drawable icon) {
        this.icon = icon;
        show(DISPLAY_SHOW_HOME);
    }

    public void setLogo(int id) { setLogo(id == 0 ? null : bar.getContext().getDrawable(id)); }

    public void setLogo(Drawable logo) {
        this.logo = logo;
        show(DISPLAY_USE_LOGO);
    }

    public void setTitle(CharSequence title) {
        titleSet = true;
        this.title = title;
        show(DISPLAY_SHOW_TITLE);
    }

    public void setTitle(int id) { setTitle(text(id)); }

    /** The title of the window, which shows until somebody sets another one. */
    public void setWindowTitle(CharSequence title) {
        if (titleSet) return;
        this.title = title;
        show(DISPLAY_SHOW_TITLE);
    }

    public void setSubtitle(CharSequence subtitle) {
        this.subtitle = subtitle;
        show(DISPLAY_SHOW_TITLE);
    }

    public void setSubtitle(int id) { setSubtitle(text(id)); }
    public CharSequence getTitle() { return title; }
    public CharSequence getSubtitle() { return subtitle; }
    public int getDisplayOptions() { return options; }
    public void setDisplayOptions(int options) { setDisplayOptions(options, 0xffffffff); }

    public void setDisplayOptions(int options, int mask) {
        int now = options & mask | this.options & ~mask, changed = now ^ this.options;
        this.options = now;
        show(changed);
    }

    private void option(int which, boolean on) { setDisplayOptions(on ? which : 0, which); }
    public void setDisplayUseLogoEnabled(boolean on) { option(DISPLAY_USE_LOGO, on); }
    public void setDisplayShowHomeEnabled(boolean on) { option(DISPLAY_SHOW_HOME, on); }
    public void setDisplayHomeAsUpEnabled(boolean on) { option(DISPLAY_HOME_AS_UP, on); }
    public void setDisplayShowTitleEnabled(boolean on) { option(DISPLAY_SHOW_TITLE, on); }
    public void setDisplayShowCustomEnabled(boolean on) { option(DISPLAY_SHOW_CUSTOM, on); }

    public void setHomeAsUpIndicator(Drawable indicator) {
        up = indicator;
        show(DISPLAY_HOME_AS_UP);
    }

    public void setHomeAsUpIndicator(int id) { setHomeAsUpIndicator(id == 0 ? null : bar.getContext().getDrawable(id)); }

    public void setHomeActionContentDescription(CharSequence text) {
        upText = text;
        show(DISPLAY_HOME_AS_UP);
    }

    public void setHomeActionContentDescription(int id) { setHomeActionContentDescription(text(id)); }
    public void setBackgroundDrawable(Drawable drawable) { bar.setBackground(drawable); }
    public void setElevation(float elevation) { bar.setElevation(elevation); }
    public float getElevation() { return bar.getElevation(); }
    public Context getThemedContext() { return bar.getContext(); }
    public int getHeight() { return bar.getHeight(); }

    private void visible(boolean on) {
        showing = on;
        bar.setVisibility(on ? View.VISIBLE : View.GONE);
        if (tabScroll != null) tabScroll.setVisibility(on && mode == NAVIGATION_MODE_TABS ? View.VISIBLE : View.GONE);
    }

    public void show() { visible(true); }
    public void hide() { visible(false); }
    public boolean isShowing() { return showing && bar.getVisibility() == View.VISIBLE; }
    public void addOnMenuVisibilityListener(OnMenuVisibilityListener listener) { listeners.add(listener); }
    public void removeOnMenuVisibilityListener(OnMenuVisibilityListener listener) { listeners.remove(listener); }
    public void dispatchMenuVisibilityChanged(boolean visible) { for (OnMenuVisibilityListener one : new ArrayList<>(listeners)) one.onMenuVisibilityChanged(visible); }

    // ---- Lists and tabs in it

    public void setListNavigationCallbacks(SpinnerAdapter adapter, OnNavigationListener listener) {
        if (spinner == null) spinner = new Spinner(bar.getContext());
        spinner.setAdapter(adapter);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) { if (listener != null) listener.onNavigationItemSelected(position, id); }
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        setNavigationMode(mode);
    }

    public int getNavigationMode() { return mode; }

    public void setNavigationMode(int mode) {
        this.mode = mode;
        if (spinner != null && spinner.getParent() == bar) bar.removeView(spinner);
        if (mode == NAVIGATION_MODE_LIST && spinner != null) bar.addView(spinner, 0);
        if (mode == NAVIGATION_MODE_TABS && tabScroll == null && bar.getParent() instanceof LinearLayout) {
            ViewGroup parent = (ViewGroup) bar.getParent();
            tabRow = new LinearLayout(bar.getContext());
            tabScroll = new HorizontalScrollView(bar.getContext());
            tabScroll.setHorizontalScrollBarEnabled(false);
            tabScroll.setFillViewport(true);
            tabScroll.addView(tabRow);
            parent.addView(tabScroll, parent.indexOfChild(bar) + 1, new LinearLayout.LayoutParams(-1, Looks.dp(48)));
            for (OwnTab one : tabs) tabRow.addView(one.view(), new LinearLayout.LayoutParams(0, -1, 1));
        }
        if (tabScroll != null) tabScroll.setVisibility(mode == NAVIGATION_MODE_TABS && showing ? View.VISIBLE : View.GONE);
        if (mode == NAVIGATION_MODE_TABS && selected == null && !tabs.isEmpty()) selectTab(tabs.get(0));
    }

    public void setSelectedNavigationItem(int position) {
        if (mode == NAVIGATION_MODE_TABS) selectTab(tabs.get(position));
        else if (mode == NAVIGATION_MODE_LIST && spinner != null) spinner.setSelection(position);
        else throw new IllegalStateException("setSelectedNavigationIndex not valid for current navigation mode");
    }

    public int getSelectedNavigationIndex() { return mode == NAVIGATION_MODE_LIST && spinner != null ? spinner.getSelectedItemPosition() : selected == null ? -1 : tabs.indexOf(selected); }
    public int getNavigationItemCount() { return mode == NAVIGATION_MODE_LIST && spinner != null ? spinner.getCount() : tabs.size(); }

    private final class OwnTab extends Tab {
        private TabListener listener;
        private CharSequence text, description;
        private Drawable icon;
        private Object tag;
        private View custom, view;

        View view() {
            if (custom != null) {
                view = custom;
            } else {
                TextView label = new TextView(bar.getContext());
                label.setGravity(android.view.Gravity.CENTER);
                label.setPadding(Looks.dp(16), 0, Looks.dp(16), 0);
                label.setText(text);
                label.setCompoundDrawablesWithIntrinsicBounds(icon, null, null, null);
                label.setTextColor(this == selected ? Looks.accent(bar.getContext()) : Looks.color(bar.getContext(), android.R.attr.textColorPrimary, 0xff1d2024));
                view = label;
            }
            view.setSelected(this == selected);
            view.setContentDescription(description);
            view.setOnClickListener(one -> select());
            return view;
        }

        private Tab changed() {
            int at = tabs.indexOf(this);
            if (tabRow == null || at < 0) return this;
            tabRow.removeViewAt(at);
            tabRow.addView(view(), at, new LinearLayout.LayoutParams(0, -1, 1));
            return this;
        }

        public int getPosition() { return tabs.indexOf(this); }
        public Drawable getIcon() { return icon; }
        public CharSequence getText() { return text; }
        public Tab setIcon(Drawable icon) { this.icon = icon; return changed(); }
        public Tab setIcon(int id) { return setIcon(bar.getContext().getDrawable(id)); }
        public Tab setText(CharSequence text) { this.text = text; return changed(); }
        public Tab setText(int id) { return setText(bar.getContext().getText(id)); }
        public Tab setCustomView(View view) { custom = view; return changed(); }
        public Tab setCustomView(int layout) { return setCustomView(LayoutInflater.from(bar.getContext()).inflate(layout, null)); }
        public View getCustomView() { return custom; }
        public Tab setTag(Object tag) { this.tag = tag; return this; }
        public Object getTag() { return tag; }
        public Tab setTabListener(TabListener listener) { this.listener = listener; return this; }
        public void select() { selectTab(this); }
        public Tab setContentDescription(int id) { return setContentDescription(bar.getContext().getText(id)); }
        public Tab setContentDescription(CharSequence text) { description = text; return changed(); }
        public CharSequence getContentDescription() { return description; }
    }

    public Tab newTab() { return new OwnTab(); }
    public void addTab(Tab tab) { addTab(tab, tabs.isEmpty()); }
    public void addTab(Tab tab, boolean selected) { addTab(tab, tabs.size(), selected); }
    public void addTab(Tab tab, int position) { addTab(tab, position, tabs.isEmpty()); }

    public void addTab(Tab tab, int position, boolean selected) {
        OwnTab own = (OwnTab) tab;
        if (own.listener == null) throw new IllegalStateException("Action Bar Tab must have a Callback");
        tabs.add(position, own);
        if (tabRow != null) tabRow.addView(own.view(), position, new LinearLayout.LayoutParams(0, -1, 1));
        if (selected) selectTab(tab);
    }

    public void removeTab(Tab tab) { removeTabAt(tabs.indexOf(tab)); }

    public void removeTabAt(int position) {
        OwnTab gone = tabs.remove(position);
        if (tabRow != null) tabRow.removeViewAt(position);
        if (gone != selected) return;
        selectTab(null);
        if (!tabs.isEmpty()) selectTab(tabs.get(Math.max(0, position - 1)));
    }

    public void removeAllTabs() {
        if (selected != null) selectTab(null);
        tabs.clear();
        if (tabRow != null) tabRow.removeAllViews();
    }

    public void selectTab(Tab tab) {
        Activity activity = callback instanceof Activity ? (Activity) callback : null;
        FragmentTransaction change = activity == null || activity.isDestroyed() ? null : activity.getFragmentManager().beginTransaction().disallowAddToBackStack();
        OwnTab old = selected;
        if (old == tab) {
            if (old != null) old.listener.onTabReselected(old, change);
        } else {
            selected = (OwnTab) tab;
            if (old != null) {
                old.listener.onTabUnselected(old, change);
                old.changed();
            }
            if (selected != null) {
                selected.listener.onTabSelected(selected, change);
                selected.changed();
            }
        }
        if (change != null && !change.isEmpty()) change.commit();
    }

    public Tab getSelectedTab() { return selected; }
    public Tab getTabAt(int index) { return tabs.get(index); }
    public int getTabCount() { return tabs.size(); }
}
