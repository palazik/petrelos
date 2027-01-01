// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import java.util.ArrayList;
import petrel.Glyph;
import petrel.Host;
import petrel.Looks;
import petrel.Menus;

public class PopupMenu {
    public interface OnDismissListener {
        void onDismiss(PopupMenu menu);
    }

    public interface OnMenuItemClickListener {
        boolean onMenuItemClick(MenuItem item);
    }

    private final Context context;
    private final View anchor;
    private final Menus menu;
    private int gravity;
    private boolean icons;
    private OnMenuItemClickListener click;
    private OnDismissListener gone;
    private ListPopupWindow popup;
    private Rows rows;
    private View.OnTouchListener drag;

    public PopupMenu(Context context, View anchor) { this(context, anchor, Gravity.NO_GRAVITY); }
    public PopupMenu(Context context, View anchor, int gravity) { this(context, anchor, gravity, android.R.attr.popupMenuStyle, 0); }

    public PopupMenu(Context context, View anchor, int gravity, int popupStyleAttr, int popupStyleRes) {
        this.context = context;
        this.anchor = anchor;
        this.gravity = gravity;
        menu = new Menus(context);
        menu.callback = (from, item) -> click != null && click.onMenuItemClick(item);
    }

    public void setGravity(int gravity) { this.gravity = gravity; }
    public int getGravity() { return gravity; }
    public Menu getMenu() { return menu; }
    public MenuInflater getMenuInflater() { return new MenuInflater(context); }
    public void inflate(int menuRes) { getMenuInflater().inflate(menuRes, menu); }
    public void setOnMenuItemClickListener(OnMenuItemClickListener listener) { click = listener; }
    public void setOnDismissListener(OnDismissListener listener) { gone = listener; }
    public void setForceShowIcon(boolean forceShowIcon) { icons = forceShowIcon; }

    public View.OnTouchListener getDragToOpenListener() {
        if (drag == null) {
            drag = new ListPopupWindow.Forward(anchor) {
                @Override ListPopupWindow popup() { return popup; }

                @Override boolean start() {
                    PopupMenu.this.show();
                    return popup != null;
                }

                @Override void stop() { dismiss(); }
            };
        }
        return drag;
    }

    private static ArrayList<Menus.Item> visible(Menus of) {
        ArrayList<Menus.Item> out = new ArrayList<>();
        for (int i = 0; i < of.size(); i++) if (of.item(i).isVisible()) out.add(of.item(i));
        return out;
    }

    public void show() { petrelShow(visible(menu), menu); }

    /** Shows some things of a menu, which may be one of somebody else. */
    public void petrelShow(ArrayList<Menus.Item> items, Menus of) {
        if (popup != null || items.isEmpty()) return;
        ListPopupWindow made = new ListPopupWindow(context, null, android.R.attr.popupMenuStyle);
        rows = new Rows();
        rows.fill(items, null);
        popup = made;
        made.setAnchorView(anchor);
        made.setDropDownGravity(gravity);
        made.atBottom = (gravity & Gravity.VERTICAL_GRAVITY_MASK) == Gravity.BOTTOM && anchor.getRootView() == anchor;
        made.setModal(true);
        made.setInputMethodMode(ListPopupWindow.INPUT_METHOD_NOT_NEEDED);
        made.setContentWidth(rows.width());
        made.setAdapter(rows);
        made.setOnItemClickListener((parent, view, position, id) -> choose(rows.getItem(position)));
        made.setOnDismissListener(() -> {
            if (popup != made) return;
            popup = null;
            rows = null;
            of.root().changed = before;
            if (gone != null) gone.onDismiss(this);
        });
        // What changes while it is open can be seen, at least of a menu of its own.
        before = of.root().changed;
        if (of == menu) of.root().changed = () -> {
            if (before != null) before.run();
            if (popup == made && rows.title == null) renew(visible(menu), null);
        };
        made.show();
        if (popup == made && made.getListView() != null) made.getListView().setVerticalScrollBarEnabled(true);
    }

    private Runnable before;

    private void renew(ArrayList<Menus.Item> items, CharSequence title) {
        rows.fill(items, title);
        popup.setContentWidth(rows.width());
        rows.notifyDataSetChanged();
    }

    private void choose(Menus.Item item) {
        if (item == null || !item.isEnabled()) return;
        if (item.hasSubMenu() && ((Menus) item.getSubMenu()).hasVisibleItems()) {
            Menus sub = (Menus) item.getSubMenu();
            renew(visible(sub), sub.header != null ? sub.header : item.getTitle());
            return;
        }
        item.choose();
        dismiss();
    }

    public boolean petrelShowing() { return popup != null && popup.isShowing(); }

    public void dismiss() {
        if (popup != null) popup.dismiss();
    }

    public ListView getMenuListView() { return petrelShowing() ? popup.getListView() : null; }

    private final class Rows extends BaseAdapter {
        private ArrayList<Menus.Item> items = new ArrayList<>();
        CharSequence title;

        void fill(ArrayList<Menus.Item> items, CharSequence title) {
            this.items = new ArrayList<>(items);
            this.title = title;
        }

        /** As wide as the widest thing, but never as wide as the screen. */
        int width() {
            int most = Looks.dp(136), limit = Math.min(Host.width() - Looks.dp(32), Looks.dp(320));
            int free = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
            View[] old = new View[2];
            for (int i = 0; i < getCount() && most < limit; i++) {
                int type = getItemViewType(i);
                old[type] = getView(i, old[type], null);
                old[type].measure(free, free);
                most = Math.max(most, old[type].getMeasuredWidth());
            }
            return Math.min(most, limit);
        }

        @Override public int getCount() { return items.size() + (title == null ? 0 : 1); }
        @Override public Menus.Item getItem(int position) { return title == null ? items.get(position) : position == 0 ? null : items.get(position - 1); }
        @Override public long getItemId(int position) { return position; }
        @Override public int getViewTypeCount() { return 2; }
        @Override public int getItemViewType(int position) { return title != null && position == 0 ? 1 : 0; }
        @Override public boolean areAllItemsEnabled() { return false; }

        @Override public boolean isEnabled(int position) {
            Menus.Item item = getItem(position);
            return item != null && item.isEnabled();
        }

        @Override public View getView(int position, View old, ViewGroup parent) {
            Menus.Item item = getItem(position);
            if (item == null) {
                TextView head = old != null ? (TextView) old : label(13, android.R.attr.textColorSecondary);
                head.setPadding(Looks.dp(16), Looks.dp(12), Looks.dp(16), Looks.dp(4));
                head.setText(title);
                return head;
            }
            Row row = old != null ? (Row) old : new Row();
            row.show(item);
            return row;
        }
    }

    private TextView label(float size, int color) {
        TextView out = new TextView(context);
        out.setTextSize(size);
        out.setTextColor(Looks.color(context, color, Host.dark() ? 0xffe8eaee : 0xff1d2024));
        out.setMaxLines(2);
        out.setEllipsize(TextUtils.TruncateAt.END);
        return out;
    }

    /** A thing of the menu: perhaps a picture, its name, and a mark or an arrow. */
    private final class Row extends LinearLayout {
        private final ImageView icon = new ImageView(PopupMenu.this.context), arrow = new ImageView(PopupMenu.this.context);
        private final TextView name = label(16, android.R.attr.textColorPrimary);
        private CompoundButton mark;
        private boolean alone;

        Row() {
            super(PopupMenu.this.context);
            setGravity(Gravity.CENTER_VERTICAL);
            setMinimumHeight(Looks.dp(48));
            setPadding(Looks.dp(16), Looks.dp(6), Looks.dp(16), Looks.dp(6));
            LinearLayout.LayoutParams place = new LinearLayout.LayoutParams(Looks.dp(24), Looks.dp(24));
            place.rightMargin = Looks.dp(14);
            addView(icon, place);
            addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            arrow.setImageDrawable(new Glyph(Glyph.RIGHT, 20, Looks.color(getContext(), android.R.attr.textColorSecondary, 0xff808080)));
            addView(arrow, new LinearLayout.LayoutParams(Looks.dp(20), Looks.dp(20)));
        }

        void show(Menus.Item item) {
            Drawable picture = icons ? item.getIcon() : null;
            icon.setVisibility(picture == null ? GONE : VISIBLE);
            icon.setImageDrawable(picture);
            name.setText(item.getTitle());
            setContentDescription(item.getContentDescription());
            arrow.setVisibility(item.hasSubMenu() ? VISIBLE : GONE);
            setAlpha(item.isEnabled() ? 1 : 0.4f);
            if (item.isCheckable() && (mark == null || alone != item.isExclusive())) {
                if (mark != null) removeView(mark);
                alone = item.isExclusive();
                mark = alone ? new RadioButton(getContext()) : new CheckBox(getContext());
                mark.setClickable(false);
                mark.setFocusable(false);
                mark.setBackground(null);
                addView(mark, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            if (mark != null) {
                mark.setVisibility(item.isCheckable() ? VISIBLE : GONE);
                mark.setChecked(item.isChecked());
            }
        }
    }
}
