// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import java.util.ArrayList;
import petrel.Menus;

/** The part of a menu that is seen all the time, and a button for the rest. */
public class ActionMenuView extends LinearLayout {
    public interface OnMenuItemClickListener { boolean onMenuItemClick(MenuItem item); }

    public static class LayoutParams extends LinearLayout.LayoutParams {
        public boolean isOverflowButton;
        public LayoutParams(Context context, AttributeSet attrs) { super(context, attrs); }
        public LayoutParams(ViewGroup.LayoutParams from) { super(from); }
        public LayoutParams(LayoutParams from) { super((LinearLayout.LayoutParams) from); isOverflowButton = from.isOverflowButton; }
        public LayoutParams(int width, int height) { super(width, height); }
    }

    private Menus menu;
    private OnMenuItemClickListener listener;
    private Drawable more;
    private PopupMenu popup;
    private final ArrayList<Menus.Item> hidden = new ArrayList<>();
    private int room = -1, theme;
    private boolean stale = true;
    private View button;
    /** Who hears it when nobody here wants a click. */
    Menus.Callback above;

    public ActionMenuView(Context context) { this(context, null); }

    public ActionMenuView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setBaselineAligned(false);
        setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
    }

    public void setPopupTheme(int theme) { this.theme = theme; }
    public int getPopupTheme() { return theme; }
    public void setOnMenuItemClickListener(OnMenuItemClickListener one) { listener = one; }
    public void setOverflowIcon(Drawable icon) { more = icon; refresh(); }
    public Drawable getOverflowIcon() { return more; }

    public Menu getMenu() {
        if (menu == null) setMenu(new Menus(getContext()));
        return menu;
    }

    /** Shows a menu that somebody else has made. */
    void setMenu(Menus one) {
        if (menu == one) return;
        if (menu != null) menu.changed = null;
        menu = one;
        if (one != null) {
            one.changed = this::refresh;
            if (one.callback == null) one.callback = (menu, item) -> chosen(item);
        }
        refresh();
    }

    private boolean chosen(MenuItem item) { return listener != null && listener.onMenuItemClick(item) || above != null && above.onMenuItemSelected(menu, item); }

    void refresh() {
        stale = true;
        requestLayout();
        invalidate();
    }

    private int dp(float points) { return Math.round(points * getResources().getDisplayMetrics().density); }

    private View make(Menus.Item item) {
        View own = item.getActionView();
        if (own != null && (!item.collapses() || item.isActionViewExpanded())) {
            if (own.getParent() instanceof ViewGroup) ((ViewGroup) own.getParent()).removeView(own);
            return own;
        }
        View view;
        Drawable icon = item.getIcon();
        boolean words = icon == null || (item.how() & MenuItem.SHOW_AS_ACTION_WITH_TEXT) != 0 && getResources().getConfiguration().screenWidthDp >= 480;
        if (words) {
            TextView text = new TextView(getContext());
            text.setText(item.getTitleCondensed());
            text.setTextSize(15);
            text.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
            text.setGravity(Gravity.CENTER);
            text.setPadding(dp(12), 0, dp(12), 0);
            int color = petrel.Looks.color(getContext(), android.R.attr.actionMenuTextColor, 0);
            text.setTextColor(color != 0 ? color : petrel.Looks.color(getContext(), android.R.attr.textColorPrimary, 0xff20262a));
            if (icon != null) text.setCompoundDrawablesWithIntrinsicBounds(icon, null, null, null);
            view = text;
        } else {
            ImageView image = new ImageView(getContext());
            image.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            image.setPadding(dp(12), dp(12), dp(12), dp(12));
            image.setImageDrawable(icon);
            view = image;
        }
        view.setBackground(petrel.Looks.drawable(getContext(), android.R.attr.selectableItemBackgroundBorderless));
        view.setMinimumWidth(dp(48));
        view.setContentDescription(item.getContentDescription() != null ? item.getContentDescription() : item.getTitle());
        view.setEnabled(item.isEnabled());
        if (!item.isEnabled()) view.setAlpha(0.4f);
        if (item.getItemId() != 0) view.setId(item.getItemId());
        view.setOnClickListener(one -> {
            if (item.hasSubMenu() && ((Menus) item.getSubMenu()).size() > 0) open(one, (Menus) item.getSubMenu());
            else item.choose();
        });
        return view;
    }

    private void open(View from, Menus what) {
        hideOverflowMenu();
        popup = new PopupMenu(getContext(), from, Gravity.END);
        popup.petrelShow(what.root() == what ? hidden : items(what), what);
    }

    private static ArrayList<Menus.Item> items(Menus menu) {
        ArrayList<Menus.Item> out = new ArrayList<>();
        for (int i = 0; i < menu.size(); i++) if (menu.item(i).isVisible()) out.add(menu.item(i));
        return out;
    }

    /** Decides who has room. */
    private void fill(int width) {
        stale = false;
        room = width;
        removeAllViews();
        hidden.clear();
        button = null;
        if (menu == null) return;
        ArrayList<Menus.Item> all = items(menu);
        int per = dp(48), used = 0, most = Math.max(2, Math.min(5, width / per / 2));
        boolean rest = false;
        for (Menus.Item item : all) rest |= (item.how() & 3) == 0;
        ArrayList<Menus.Item> seen = new ArrayList<>();
        for (int pass = 0; pass < 2; pass++) for (Menus.Item item : all) {
            int how = item.how() & 3;
            boolean always = how == MenuItem.SHOW_AS_ACTION_ALWAYS;
            if (pass == 0 ? !always : how != MenuItem.SHOW_AS_ACTION_IF_ROOM) continue;
            if (pass == 1 && (seen.size() >= most || used + per > width - (rest ? per : 0))) continue;
            seen.add(item);
            used += per;
        }
        for (Menus.Item item : all) {
            if (!seen.contains(item)) {
                hidden.add(item);
                continue;
            }
            View view = make(item);
            LayoutParams lp = view.getLayoutParams() == null ? new LayoutParams(-2, view instanceof ImageView || view instanceof TextView ? dp(48) : -2) : new LayoutParams(view.getLayoutParams());
            if (item.isActionViewExpanded()) lp.width = -1;
            lp.gravity = Gravity.CENTER_VERTICAL;
            addView(view, lp);
        }
        if (hidden.isEmpty()) return;
        ImageView image = new ImageView(getContext());
        image.setScaleType(ImageView.ScaleType.CENTER);
        image.setImageDrawable(more != null ? more : petrel.Looks.picture(getContext(), "more"));
        image.setBackground(petrel.Looks.drawable(getContext(), android.R.attr.selectableItemBackgroundBorderless));
        image.setContentDescription("More options");
        image.setOnClickListener(one -> showOverflowMenu());
        button = image;
        LayoutParams lp = new LayoutParams(dp(44), dp(48));
        lp.isOverflowButton = true;
        addView(image, lp);
    }

    protected void onMeasure(int width, int height) {
        int now = MeasureSpec.getMode(width) == MeasureSpec.UNSPECIFIED ? getResources().getDisplayMetrics().widthPixels : MeasureSpec.getSize(width);
        if (stale || now != room) fill(now);
        super.onMeasure(width, height);
    }

    public boolean isOverflowReserved() { return !hidden.isEmpty(); }
    public void setOverflowReserved(boolean on) {}

    public boolean showOverflowMenu() {
        if (menu == null) return false;
        if (stale) fill(Math.max(getWidth(), dp(200)));
        if (hidden.isEmpty()) return false;
        open(button != null && button.isAttachedToWindow() ? button : this, menu);
        return true;
    }

    public boolean hideOverflowMenu() {
        if (popup == null) return false;
        popup.dismiss();
        popup = null;
        return true;
    }

    public boolean isOverflowMenuShowing() { return popup != null && popup.petrelShowing(); }
    public void dismissPopupMenus() { hideOverflowMenu(); }

    protected void onDetachedFromWindow() {
        hideOverflowMenu();
        super.onDetachedFromWindow();
    }

    protected LayoutParams generateDefaultLayoutParams() { return new LayoutParams(-2, -2); }
    public LayoutParams generateLayoutParams(AttributeSet attrs) { return new LayoutParams(getContext(), attrs); }
    protected LayoutParams generateLayoutParams(ViewGroup.LayoutParams from) { return from instanceof LayoutParams ? new LayoutParams((LayoutParams) from) : new LayoutParams(from); }
    protected boolean checkLayoutParams(ViewGroup.LayoutParams params) { return params instanceof LayoutParams; }
}
