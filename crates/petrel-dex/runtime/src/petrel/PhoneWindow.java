// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.R.attr;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.TypedArray;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Parcelable;
import android.util.SparseArray;
import android.view.ActionMode;
import android.view.InputQueue;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Toolbar;

/** The window of an activity or a dialog: its background, its title bar with the menu, and the content. */
public final class PhoneWindow extends Window implements Menus.Callback {
    public static final int[] LOOK = {attr.windowBackground, attr.windowNoTitle, attr.windowActionBar, attr.windowFullscreen, attr.windowIsFloating, attr.windowIsTranslucent, attr.windowActionBarOverlay,
        attr.windowActionModeOverlay, attr.windowSoftInputMode, attr.windowCloseOnTouchOutside, attr.backgroundDimEnabled, attr.backgroundDimAmount, attr.windowMinWidthMinor, attr.windowMinWidthMajor,
        attr.windowAnimationStyle, attr.statusBarColor, attr.navigationBarColor, attr.windowShowWallpaper};

    private final LayoutInflater inflater;
    private Decor decor;
    private ViewGroup content, screen;
    private Toolbar bar;
    private CharSequence title = "";
    private Drawable background;
    private boolean backgroundSet, floating, barWanted;
    private Menus menu;
    private boolean menuMade, menuQueued;
    private ProgressBar progress;
    private int statusColor = 0xff000000, navigationColor = 0xff000000, minWidth;

    public PhoneWindow(Context context) {
        super(context);
        inflater = LayoutInflater.from(context).cloneInContext(context);
    }

    /** The view at the top of the window. It asks the owner first, and then its children. */
    private final class Decor extends FrameLayout {
        Decor(Context context) { super(context); }
        private Callback owner() { return isDestroyed() ? null : getCallback(); }
        public boolean dispatchTouchEvent(MotionEvent event) { return owner() != null ? owner().dispatchTouchEvent(event) : super.dispatchTouchEvent(event); }
        public boolean dispatchTrackballEvent(MotionEvent event) { return owner() != null ? owner().dispatchTrackballEvent(event) : super.dispatchTrackballEvent(event); }
        public boolean dispatchGenericMotionEvent(MotionEvent event) { return owner() != null ? owner().dispatchGenericMotionEvent(event) : super.dispatchGenericMotionEvent(event); }
        boolean touch(MotionEvent event) { return super.dispatchTouchEvent(event); }
        boolean trackball(MotionEvent event) { return super.dispatchTrackballEvent(event); }
        boolean generic(MotionEvent event) { return super.dispatchGenericMotionEvent(event); }

        boolean key(KeyEvent event) {
            if (event.getKeyCode() == KeyEvent.KEYCODE_BACK && mode != null) {
                if (event.getAction() == KeyEvent.ACTION_UP) mode.finish();
                return true;
            }
            if (super.dispatchKeyEvent(event)) return true;
            if (event.getKeyCode() == KeyEvent.KEYCODE_BACK && bar != null && bar.hasExpandedActionView()) {
                if (event.getAction() == KeyEvent.ACTION_UP) bar.collapseActionView();
                return true;
            }
            return false;
        }

        public boolean dispatchKeyEvent(KeyEvent event) {
            if (owner() != null ? owner().dispatchKeyEvent(event) : key(event)) return true;
            if (event.getKeyCode() == KeyEvent.KEYCODE_MENU && event.getAction() == KeyEvent.ACTION_UP && bar != null) return bar.showOverflowMenu();
            return false;
        }

        public boolean dispatchKeyShortcutEvent(KeyEvent event) { return owner() != null && owner().dispatchKeyShortcutEvent(event); }

        public boolean onTouchEvent(MotionEvent event) { return super.onTouchEvent(event); }

        protected void onMeasure(int width, int height) {
            if (!floating) {
                super.onMeasure(width, height);
                return;
            }
            super.onMeasure(width, height);
            int least = Math.min(minWidth > 0 ? minWidth : 0, MeasureSpec.getSize(width));
            if (MeasureSpec.getMode(width) == MeasureSpec.AT_MOST && getMeasuredWidth() < least) super.onMeasure(MeasureSpec.makeMeasureSpec(least, MeasureSpec.EXACTLY), height);
        }

        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (owner() != null) owner().onAttachedToWindow();
            if (bar != null) invalidatePanelMenu(FEATURE_OPTIONS_PANEL);
        }

        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            if (owner() != null) owner().onDetachedFromWindow();
        }

        public void onWindowFocusChanged(boolean has) {
            super.onWindowFocusChanged(has);
            if (owner() != null) owner().onWindowFocusChanged(has);
        }

        public ActionMode startActionMode(ActionMode.Callback callback, int type) {
            ActionMode made = owner() == null ? null : owner().onWindowStartingActionMode(callback, type);
            return made != null ? made : start(callback);
        }

        public ActionMode startActionMode(ActionMode.Callback callback) { return startActionMode(callback, ActionMode.TYPE_PRIMARY); }
        public ActionMode startActionModeForChild(View child, ActionMode.Callback callback) { return startActionMode(callback); }
        public ActionMode startActionModeForChild(View child, ActionMode.Callback callback, int type) { return startActionMode(callback, type); }
        public boolean isOpaque() { return !floating && super.isOpaque(); }
    }

    private void build() {
        if (decor != null) return;
        TypedArray a = getWindowStyle();
        floating = a.getBoolean(4, false);
        boolean noTitle = a.getBoolean(1, false) || hasFeature(FEATURE_NO_TITLE), full = a.getBoolean(3, false);
        barWanted = !floating && !noTitle && (a.getBoolean(2, false) || hasFeature(FEATURE_ACTION_BAR));
        WindowManager.LayoutParams params = getAttributes();
        if (full) params.flags |= WindowManager.LayoutParams.FLAG_FULLSCREEN;
        if (floating) {
            params.width = params.height = -2;
            if (a.getBoolean(10, true)) {
                params.flags |= WindowManager.LayoutParams.FLAG_DIM_BEHIND;
                params.dimAmount = a.getFloat(11, 0.5f);
            }
            minWidth = Math.round(Host.width() * 0.8f);
        } else if (a.getBoolean(10, false)) {
            params.flags |= WindowManager.LayoutParams.FLAG_DIM_BEHIND;
            params.dimAmount = a.getFloat(11, 0.5f);
        }
        if (!hasSoftInputMode()) params.softInputMode = a.getInt(8, 0);
        if (a.hasValue(9)) setCloseOnTouchOutsideIfNotSet(a.getBoolean(9, false));
        statusColor = a.getColor(15, statusColor);
        navigationColor = a.getColor(16, navigationColor);
        decor = new Decor(getContext());
        decor.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        decor.setFocusable(false);
        if (!backgroundSet) {
            background = a.getDrawable(0);
            if (background == null && !floating) background = new ColorDrawable(Looks.color(getContext(), attr.colorBackground, Host.dark() ? 0xff101416 : 0xfff5f7f7));
        }
        decor.setBackground(background);
        content = new FrameLayout(getContext());
        content.setId(android.R.id.content);
        if (barWanted && !a.getBoolean(6, false) && !hasFeature(FEATURE_ACTION_BAR_OVERLAY)) {
            LinearLayout column = new LinearLayout(getContext());
            column.setOrientation(LinearLayout.VERTICAL);
            makeBar(column, new LinearLayout.LayoutParams(-1, -2));
            column.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
            screen = column;
        } else {
            FrameLayout frame = new FrameLayout(getContext());
            frame.addView(content, new FrameLayout.LayoutParams(-1, floating ? -2 : -1));
            if (barWanted) makeBar(frame, new FrameLayout.LayoutParams(-1, -2));
            screen = frame;
        }
        decor.addView(screen, new FrameLayout.LayoutParams(-1, floating ? -2 : -1));
    }

    private void makeBar(ViewGroup into, ViewGroup.LayoutParams params) {
        int style = Looks.style(getContext(), attr.actionBarStyle), theme = Looks.style(getContext(), attr.actionBarTheme);
        Context context = theme == 0 ? getContext() : new android.view.ContextThemeWrapper(getContext(), theme);
        bar = new Toolbar(context);
        bar.setId(Host.resourceId("android:id/action_bar"));
        bar.setTitle(title);
        TypedArray a = context.obtainStyledAttributes(null, new int[] {attr.background, attr.titleTextStyle, attr.height, attr.subtitleTextStyle}, attr.actionBarStyle, style);
        Drawable back = a.getDrawable(0);
        bar.setBackground(back != null ? back : new android.graphics.drawable.ColorDrawable(Looks.color(getContext(), attr.colorPrimary, 0)));
        int popup = Looks.style(getContext(), attr.actionBarPopupTheme);
        if (popup != 0) bar.setPopupTheme(popup);
        if (a.getResourceId(1, 0) != 0) bar.setTitleTextAppearance(context, a.getResourceId(1, 0));
        if (a.getResourceId(3, 0) != 0) bar.setSubtitleTextAppearance(context, a.getResourceId(3, 0));
        int height = a.getLayoutDimension(2, 0);
        if (height > 0) bar.setMinimumHeight(height);
        bar.petrelMost = bar.getMinimumHeight();
        a.recycle();
        into.addView(bar, params);
    }

    /** The title bar, or null if this window has none. */
    public Toolbar petrelBar() {
        build();
        return bar;
    }

    /** A bar of the app itself is now the one for the menu. */
    public void petrelBar(Toolbar own) {
        build();
        if (bar != null && bar != own && bar.getParent() == screen) screen.removeView(bar);
        bar = own;
        menu = null;
        menuMade = false;
        if (own != null) {
            own.setTitle(title);
            invalidatePanelMenu(FEATURE_OPTIONS_PANEL);
        }
    }

    // ---- The content

    public void setContentView(int layout) {
        build();
        content.removeAllViews();
        inflater.inflate(layout, content);
        if (getCallback() != null && !isDestroyed()) getCallback().onContentChanged();
    }

    public void setContentView(View view) { setContentView(view, new ViewGroup.LayoutParams(-1, -1)); }

    public void setContentView(View view, ViewGroup.LayoutParams params) {
        build();
        content.removeAllViews();
        content.addView(view, params);
        if (getCallback() != null && !isDestroyed()) getCallback().onContentChanged();
    }

    public void addContentView(View view, ViewGroup.LayoutParams params) {
        build();
        content.addView(view, params);
        if (getCallback() != null && !isDestroyed()) getCallback().onContentChanged();
    }

    public void clearContentView() { if (content != null) content.removeAllViews(); }
    public View getDecorView() { build(); return decor; }
    public View peekDecorView() { return decor; }
    public View getCurrentFocus() { return decor == null ? null : decor.findFocus(); }
    public LayoutInflater getLayoutInflater() { return inflater; }

    public boolean requestFeature(int feature) {
        if (decor != null) throw new android.util.AndroidRuntimeException("requestFeature() must be called before adding content");
        return super.requestFeature(feature);
    }

    public void setTitle(CharSequence title) {
        this.title = title == null ? "" : title;
        if (bar != null) bar.setTitle(this.title);
        getAttributes().setTitle(this.title);
    }

    public void setTitleColor(int color) { if (bar != null) bar.setTitleTextColor(color); }

    public void setBackgroundDrawable(Drawable drawable) {
        background = drawable;
        backgroundSet = true;
        if (decor != null) decor.setBackground(drawable);
    }

    // ---- The menu

    private void fill() {
        Callback owner = getCallback();
        if (owner == null || isDestroyed()) return;
        if (menu == null) {
            menu = new Menus(bar == null ? getContext() : bar.getContext());
            menu.callback = this;
        }
        menu.hold(true);
        if (!menuMade) {
            menu.clear();
            menuMade = owner.onCreatePanelMenu(FEATURE_OPTIONS_PANEL, menu);
        }
        if (menuMade) owner.onPreparePanel(FEATURE_OPTIONS_PANEL, null, menu);
        menu.hold(false);
        if (bar != null) bar.petrelMenu(menu);
    }

    private final Runnable refill = () -> {
        menuQueued = false;
        fill();
    };

    public void invalidatePanelMenu(int feature) {
        if (feature != FEATURE_OPTIONS_PANEL && feature != FEATURE_ACTION_BAR) return;
        menuMade = false;
        if (menuQueued || decor == null) return;
        menuQueued = true;
        decor.postOnAnimation(refill);
    }

    public boolean onMenuItemSelected(Menus menu, MenuItem item) { return getCallback() != null && !isDestroyed() && getCallback().onMenuItemSelected(FEATURE_OPTIONS_PANEL, item); }

    public void openPanel(int feature, KeyEvent event) {
        if (feature != FEATURE_OPTIONS_PANEL) return;
        fill();
        if (bar != null) {
            bar.showOverflowMenu();
        } else if (menu != null && menu.hasVisibleItems()) {
            android.widget.PopupMenu popup = new android.widget.PopupMenu(getContext(), decor, android.view.Gravity.BOTTOM);
            java.util.ArrayList<Menus.Item> all = new java.util.ArrayList<>();
            for (int i = 0; i < menu.size(); i++) if (menu.item(i).isVisible()) all.add(menu.item(i));
            popup.petrelShow(all, menu);
        }
        if (getCallback() != null) getCallback().onMenuOpened(feature, menu);
    }

    public void closePanel(int feature) { if (bar != null) bar.hideOverflowMenu(); }
    public void togglePanel(int feature, KeyEvent event) { if (bar != null && bar.isOverflowMenuShowing()) closePanel(feature); else openPanel(feature, event); }
    public boolean performPanelShortcut(int feature, int code, KeyEvent event, int flags) { return menu != null && menu.performShortcut(code, event, flags); }
    public boolean performPanelIdentifierAction(int feature, int id, int flags) { return menu != null && menu.performIdentifierAction(id, flags); }
    public void closeAllPanels() { closePanel(FEATURE_OPTIONS_PANEL); }
    public boolean performContextMenuIdentifierAction(int id, int flags) { return false; }
    public boolean isShortcutKey(int code, KeyEvent event) { return menu != null && menu.isShortcutKey(code, event); }

    // ---- Things that are chosen, and what can be done with them

    private Mode mode;

    ActionMode start(ActionMode.Callback callback) {
        if (mode != null) mode.finish();
        Mode made = new Mode(callback);
        if (!callback.onCreateActionMode(made, made.menu)) return null;
        mode = made;
        made.show();
        if (getCallback() != null && !isDestroyed()) getCallback().onActionModeStarted(made);
        return made;
    }

    /** Also for those who have no window of the app at hand. */
    public ActionMode petrelStart(ActionMode.Callback callback) { build(); return start(callback); }

    private final class Mode extends ActionMode implements Menus.Callback {
        final Menus menu = new Menus(getContext());
        private final ActionMode.Callback owner;
        private final Toolbar over = new Toolbar(getContext());
        private View custom;

        Mode(ActionMode.Callback owner) {
            this.owner = owner;
            menu.callback = this;
        }

        void show() {
            int back = Looks.color(getContext(), attr.colorBackground, Host.dark() ? 0xff101416 : 0xfff5f7f7);
            over.setBackgroundColor(Looks.mix(back, Looks.accent(getContext()), 0.18f));
            over.setNavigationIcon(Looks.picture(getContext(), "close"));
            over.setNavigationOnClickListener(one -> finish());
            over.setClickable(true);
            invalidate();
            over.petrelMenu(menu);
            decor.addView(over, new FrameLayout.LayoutParams(-1, bar != null && bar.getHeight() > 0 && bar.getParent() == screen ? bar.getHeight() : -2));
            over.setAlpha(0);
            over.animate().alpha(1).setDuration(160);
        }

        public boolean onMenuItemSelected(Menus menu, MenuItem item) { return owner.onActionItemClicked(this, item); }
        public void setTitle(CharSequence title) { over.setTitle(title); }
        public void setTitle(int title) { over.setTitle(title); }
        public void setSubtitle(CharSequence title) { over.setSubtitle(title); }
        public void setSubtitle(int title) { over.setSubtitle(title); }

        public void setCustomView(View view) {
            if (custom != null) over.removeView(custom);
            custom = view;
            if (view != null) over.addView(view);
        }

        public void invalidate() {
            menu.hold(true);
            owner.onPrepareActionMode(this, menu);
            menu.hold(false);
        }

        public void finish() {
            if (mode != this) return;
            mode = null;
            owner.onDestroyActionMode(this);
            over.animate().alpha(0).setDuration(120).withEndAction(() -> decor.removeView(over));
            if (getCallback() != null && !isDestroyed()) getCallback().onActionModeFinished(this);
        }

        public Menu getMenu() { return menu; }
        public CharSequence getTitle() { return over.getTitle(); }
        public CharSequence getSubtitle() { return over.getSubtitle(); }
        public View getCustomView() { return custom; }
        public android.view.MenuInflater getMenuInflater() { return new android.view.MenuInflater(getContext()); }
    }

    // ---- The rest

    protected void onActive() {}

    protected void dispatchWindowAttributesChanged(WindowManager.LayoutParams params) {
        super.dispatchWindowAttributesChanged(params);
        if (decor != null && decor.isAttachedToWindow() && Screen.find(decor) != null) getWindowManager().updateViewLayout(decor, params);
    }

    public void onConfigurationChanged(Configuration now) { if (bar != null) invalidatePanelMenu(FEATURE_OPTIONS_PANEL); }
    public void takeSurface(SurfaceHolder.Callback2 callback) {}
    public void takeInputQueue(InputQueue.Callback callback) {}
    public void setFeatureDrawableResource(int feature, int id) { setFeatureDrawable(feature, getContext().getDrawable(id)); }
    public void setFeatureDrawableUri(int feature, Uri uri) {}
    public void setFeatureDrawable(int feature, Drawable drawable) { if (feature == FEATURE_LEFT_ICON && petrelBar() != null) bar.setLogo(drawable); }
    public void setFeatureDrawableAlpha(int feature, int alpha) {}

    /** The thin line under the title that says how far something is. */
    public void setFeatureInt(int feature, int value) {
        if (feature != FEATURE_PROGRESS && feature != FEATURE_INDETERMINATE_PROGRESS && feature != FEATURE_CUSTOM_TITLE) return;
        build();
        if (feature == FEATURE_CUSTOM_TITLE) {
            if (value != 0 && screen != null) {
                View own = inflater.inflate(value, screen, false);
                screen.addView(own, 0);
            }
            return;
        }
        if (value == PROGRESS_VISIBILITY_ON || value >= PROGRESS_START && value < PROGRESS_END) {
            if (progress == null) {
                progress = new ProgressBar(getContext(), null, attr.progressBarStyleHorizontal);
                progress.setMax(PROGRESS_END);
                progress.setIndeterminate(feature == FEATURE_INDETERMINATE_PROGRESS);
                decor.addView(progress, new FrameLayout.LayoutParams(-1, -2));
            }
            progress.setVisibility(View.VISIBLE);
            if (value >= 0) progress.setProgress(value);
        } else if (progress != null && (value == PROGRESS_VISIBILITY_OFF || value == PROGRESS_END)) {
            progress.setVisibility(View.GONE);
        } else if (progress != null && (value == PROGRESS_INDETERMINATE_ON || value == PROGRESS_INDETERMINATE_OFF)) {
            progress.setIndeterminate(value == PROGRESS_INDETERMINATE_ON);
        }
    }

    public void takeKeyEvents(boolean on) { getDecorView().setFocusable(on); }
    public boolean superDispatchKeyEvent(KeyEvent event) { build(); return decor.key(event); }
    public boolean superDispatchKeyShortcutEvent(KeyEvent event) { return false; }
    public boolean superDispatchTouchEvent(MotionEvent event) { build(); return decor.touch(event); }
    public boolean superDispatchTrackballEvent(MotionEvent event) { build(); return decor.trackball(event); }
    public boolean superDispatchGenericMotionEvent(MotionEvent event) { build(); return decor.generic(event); }

    public Bundle saveHierarchyState() {
        Bundle out = new Bundle();
        if (content == null) return out;
        SparseArray<Parcelable> states = new SparseArray<>();
        content.saveHierarchyState(states);
        out.putSparseParcelableArray("views", states);
        View focus = content.findFocus();
        if (focus != null && focus.getId() != View.NO_ID) out.putInt("focus", focus.getId());
        return out;
    }

    public void restoreHierarchyState(Bundle state) {
        if (content == null || state == null) return;
        SparseArray<Parcelable> states = state.getSparseParcelableArray("views");
        if (states != null) content.restoreHierarchyState(states);
        View focus = state.containsKey("focus") ? content.findViewById(state.getInt("focus")) : null;
        if (focus != null) focus.requestFocus();
    }

    public void setChildDrawable(int feature, Drawable drawable) {}
    public void setChildInt(int feature, int value) {}
    public void setVolumeControlStream(int stream) {}
    public int getVolumeControlStream() { return -1; }
    public int getStatusBarColor() { return statusColor; }
    public void setStatusBarColor(int color) { statusColor = color; }
    public int getNavigationBarColor() { return navigationColor; }
    public void setNavigationBarColor(int color) { navigationColor = color; }
    public void setDecorCaptionShade(int shade) {}
    public void setResizingCaptionDrawable(Drawable drawable) {}
}
