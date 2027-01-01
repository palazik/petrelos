// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.view.ActionProvider;
import android.view.ContextMenu;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.SubMenu;
import android.view.View;
import java.util.ArrayList;

/** A menu: what is in it. Whoever shows it is told when that changes. */
public final class Menus implements SubMenu, ContextMenu {
    public interface Callback {
        boolean onMenuItemSelected(Menus menu, MenuItem item);
    }

    public final Context context;
    public Callback callback;
    /** Called when it has to be shown anew. */
    public Runnable changed;
    public ContextMenuInfo info;
    public CharSequence header;
    public Drawable headerIcon;
    public View headerView;
    private final Item above;
    private final Menus root;
    private final ArrayList<Item> all = new ArrayList<>();
    private ArrayList<Integer> exclusive;
    private boolean quiet, late;

    public Menus(Context context) { this(context, null, null); }

    private Menus(Context context, Menus root, Item above) {
        this.context = context;
        this.root = root == null ? this : root;
        this.above = above;
    }

    void tell() {
        if (root.quiet) root.late = true;
        else if (root.changed != null) root.changed.run();
    }

    /** Many changes at once. */
    public void hold(boolean on) {
        quiet = on;
        if (!on && late) {
            late = false;
            tell();
        }
    }

    public Menus root() { return root; }

    /** One thing in a menu. */
    public final class Item implements MenuItem {
        private final int group, id, order;
        private CharSequence title, shortTitle, description, tooltip;
        private Drawable icon;
        private int iconId;
        private Intent intent;
        private char number, letter;
        private boolean checkable, checked, visible = true, enabled = true, expanded, tinted;
        private Menus sub;
        private OnMenuItemClickListener click;
        private OnActionExpandListener expand;
        private int how;
        private View view;
        private ActionProvider provider;
        private ColorStateList tint;
        private PorterDuff.Mode mode;
        private final ContextMenuInfo about = info;
        /** Called when its view is opened or closed. */
        public Runnable viewed;

        Item(int group, int id, int order, CharSequence title) {
            this.group = group;
            this.id = id;
            this.order = order;
            this.title = title;
        }

        private Item changed() {
            tell();
            return this;
        }

        public int getItemId() { return id; }
        public int getGroupId() { return group; }
        public int getOrder() { return order; }
        public MenuItem setTitle(CharSequence title) { this.title = title; return changed(); }
        public MenuItem setTitle(int title) { return setTitle(context.getText(title)); }
        public CharSequence getTitle() { return title; }
        public MenuItem setTitleCondensed(CharSequence title) { shortTitle = title; return this; }
        public CharSequence getTitleCondensed() { return shortTitle == null ? title : shortTitle; }
        public MenuItem setIcon(Drawable icon) { this.icon = icon; iconId = 0; tinted = false; return changed(); }
        public MenuItem setIcon(int id) { icon = null; iconId = id; tinted = false; return changed(); }

        public Drawable getIcon() {
            if (icon == null && iconId != 0) icon = context.getDrawable(iconId);
            if (icon != null && !tinted && (tint != null || mode != null)) {
                icon = icon.mutate();
                if (tint != null) icon.setTintList(tint);
                if (mode != null) icon.setTintMode(mode);
                tinted = true;
            }
            return icon;
        }

        public MenuItem setIconTintList(ColorStateList tint) { this.tint = tint; tinted = false; return changed(); }
        public ColorStateList getIconTintList() { return tint; }
        public MenuItem setIconTintMode(PorterDuff.Mode mode) { this.mode = mode; tinted = false; return changed(); }
        public PorterDuff.Mode getIconTintMode() { return mode; }
        public MenuItem setIntent(Intent intent) { this.intent = intent; return this; }
        public Intent getIntent() { return intent; }
        public MenuItem setShortcut(char number, char letter) { this.number = number; this.letter = Character.toLowerCase(letter); return this; }
        public MenuItem setNumericShortcut(char c) { number = c; return this; }
        public char getNumericShortcut() { return number; }
        public MenuItem setAlphabeticShortcut(char c) { letter = Character.toLowerCase(c); return this; }
        public char getAlphabeticShortcut() { return letter; }
        public MenuItem setCheckable(boolean on) { if (checkable == on) return this; checkable = on; return changed(); }
        public boolean isCheckable() { return checkable; }
        public boolean isChecked() { return checked; }
        public boolean isExclusive() { return exclusive != null && exclusive.contains(group); }

        public MenuItem setChecked(boolean on) {
            if (isExclusive()) {
                // One of a group: the others are not any more.
                if (on) for (Item one : all) if (one.group == group && one.checkable) one.checked = one == this;
            } else {
                checked = on;
            }
            return changed();
        }

        public MenuItem setVisible(boolean on) { if (visible == on) return this; visible = on; return changed(); }
        public boolean isVisible() { return visible && (provider == null || !provider.overridesItemVisibility() || provider.isVisible()); }
        public MenuItem setEnabled(boolean on) { if (enabled == on) return this; enabled = on; return changed(); }
        public boolean isEnabled() { return enabled; }
        public boolean hasSubMenu() { return sub != null; }
        public SubMenu getSubMenu() { return sub; }
        public MenuItem setOnMenuItemClickListener(OnMenuItemClickListener one) { click = one; return this; }
        public ContextMenuInfo getMenuInfo() { return about; }
        public void setShowAsAction(int how) { this.how = how; changed(); }
        public MenuItem setShowAsActionFlags(int how) { setShowAsAction(how); return this; }
        public int how() { return how; }

        public MenuItem setActionView(View view) {
            this.view = view;
            provider = null;
            if (view != null && view.getId() == View.NO_ID && id > 0) view.setId(id);
            return changed();
        }

        public MenuItem setActionView(int layout) { return setActionView(android.view.LayoutInflater.from(context).inflate(layout, new android.widget.LinearLayout(context), false)); }

        public View getActionView() {
            if (view == null && provider != null) view = provider.onCreateActionView(this);
            return view;
        }

        public MenuItem setActionProvider(ActionProvider provider) {
            this.provider = provider;
            view = null;
            if (provider != null) provider.setVisibilityListener(on -> changed());
            return changed();
        }

        public ActionProvider getActionProvider() { return provider; }
        public boolean collapses() { return (how & SHOW_AS_ACTION_COLLAPSE_ACTION_VIEW) != 0 && getActionView() != null; }

        public boolean expandActionView() {
            if (!collapses() || expanded || expand != null && !expand.onMenuItemActionExpand(this)) return false;
            for (Item one : all) if (one.expanded) one.collapseActionView();
            expanded = true;
            if (view instanceof android.view.CollapsibleActionView) ((android.view.CollapsibleActionView) view).onActionViewExpanded();
            changed();
            return true;
        }

        public boolean collapseActionView() {
            if (!expanded || expand != null && !expand.onMenuItemActionCollapse(this)) return false;
            expanded = false;
            if (view instanceof android.view.CollapsibleActionView) ((android.view.CollapsibleActionView) view).onActionViewCollapsed();
            changed();
            return true;
        }

        public boolean isActionViewExpanded() { return expanded; }
        public MenuItem setOnActionExpandListener(OnActionExpandListener one) { expand = one; return this; }
        public MenuItem setContentDescription(CharSequence text) { description = text; return this; }
        public CharSequence getContentDescription() { return description; }
        public MenuItem setTooltipText(CharSequence text) { tooltip = text; return this; }
        public CharSequence getTooltipText() { return tooltip; }
        public String toString() { return title == null ? "" : title.toString(); }

        /** Somebody has chosen this. */
        public boolean choose() {
            if (!enabled) return false;
            if (click != null && click.onMenuItemClick(this)) return true;
            if (root.callback != null && root.callback.onMenuItemSelected(root, this)) return true;
            if (intent != null) {
                try {
                    context.startActivity(intent);
                    return true;
                } catch (android.content.ActivityNotFoundException e) {
                    Host.problem("no activity for " + intent);
                }
            }
            return provider != null && provider.onPerformDefaultAction() || collapses() && expandActionView();
        }
    }

    private Item add(Item item) {
        int at = all.size();
        while (at > 0 && all.get(at - 1).order > item.order) at--;
        all.add(at, item);
        tell();
        return item;
    }

    public MenuItem add(CharSequence title) { return add(0, 0, 0, title); }
    public MenuItem add(int title) { return add(0, 0, 0, title); }
    public MenuItem add(int group, int id, int order, int title) { return add(group, id, order, context.getText(title)); }
    public MenuItem add(int group, int id, int order, CharSequence title) { return add(new Item(group, id, order, title)); }
    public SubMenu addSubMenu(CharSequence title) { return addSubMenu(0, 0, 0, title); }
    public SubMenu addSubMenu(int title) { return addSubMenu(0, 0, 0, title); }
    public SubMenu addSubMenu(int group, int id, int order, int title) { return addSubMenu(group, id, order, context.getText(title)); }

    public SubMenu addSubMenu(int group, int id, int order, CharSequence title) {
        Item item = new Item(group, id, order, title);
        item.sub = new Menus(context, root, item);
        item.sub.header = title;
        add(item);
        return item.sub;
    }

    public int addIntentOptions(int group, int id, int order, ComponentName caller, Intent[] specifics, Intent intent, int flags, MenuItem[] out) { return 0; }

    private Item find(int id) {
        for (Item one : all) {
            if (one.id == id) return one;
            Item found = one.sub == null ? null : one.sub.find(id);
            if (found != null) return found;
        }
        return null;
    }

    public MenuItem findItem(int id) { return find(id); }
    public void removeItem(int id) { if (all.removeIf(one -> one.id == id)) tell(); }
    public void removeGroup(int group) { if (all.removeIf(one -> one.group == group)) tell(); }
    public void clear() { all.clear(); tell(); }
    public void close() {}
    public int size() { return all.size(); }
    public Item item(int index) { return all.get(index); }
    public MenuItem getItem(int index) { return all.get(index); }

    public void setGroupCheckable(int group, boolean on, boolean alone) {
        if (exclusive == null) exclusive = new ArrayList<>();
        exclusive.remove((Integer) group);
        if (alone) exclusive.add(group);
        for (Item one : all) if (one.group == group) one.checkable = on;
        tell();
    }

    public void setGroupVisible(int group, boolean on) { for (Item one : all) if (one.group == group) one.visible = on; tell(); }
    public void setGroupEnabled(int group, boolean on) { for (Item one : all) if (one.group == group) one.enabled = on; tell(); }

    public boolean hasVisibleItems() {
        for (Item one : all) if (one.isVisible()) return true;
        return false;
    }

    public boolean performShortcut(int code, KeyEvent event, int flags) {
        for (Item one : all) if (one.letter != 0 && KeyEvent.petrelCode(one.letter) == code && one.enabled) return one.choose();
        return false;
    }

    public boolean isShortcutKey(int code, KeyEvent event) {
        for (Item one : all) if (one.letter != 0 && KeyEvent.petrelCode(one.letter) == code) return true;
        return false;
    }

    public boolean performIdentifierAction(int id, int flags) { Item one = find(id); return one != null && one.choose(); }
    public void setQwertyMode(boolean on) {}
    public Menus setHeaderTitle(int title) { return setHeaderTitle(context.getText(title)); }
    public Menus setHeaderTitle(CharSequence title) { header = title; return this; }
    public Menus setHeaderIcon(int icon) { return setHeaderIcon(context.getDrawable(icon)); }
    public Menus setHeaderIcon(Drawable icon) { headerIcon = icon; return this; }
    public Menus setHeaderView(View view) { headerView = view; return this; }
    public void clearHeader() { header = null; headerIcon = null; headerView = null; }
    public SubMenu setIcon(int icon) { above.setIcon(icon); return this; }
    public SubMenu setIcon(Drawable icon) { above.setIcon(icon); return this; }
    public MenuItem getItem() { return above; }
}
