// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.BlendMode;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;

public interface MenuItem {
    public static final int SHOW_AS_ACTION_NEVER = 0, SHOW_AS_ACTION_IF_ROOM = 1, SHOW_AS_ACTION_ALWAYS = 2,
        SHOW_AS_ACTION_WITH_TEXT = 4, SHOW_AS_ACTION_COLLAPSE_ACTION_VIEW = 8;
    interface OnMenuItemClickListener { boolean onMenuItemClick(MenuItem item); }
    interface OnActionExpandListener {
        boolean onMenuItemActionExpand(MenuItem item);
        boolean onMenuItemActionCollapse(MenuItem item);
    }

    int getItemId();
    int getGroupId();
    int getOrder();
    MenuItem setTitle(CharSequence title);
    MenuItem setTitle(int title);
    CharSequence getTitle();
    MenuItem setTitleCondensed(CharSequence title);
    CharSequence getTitleCondensed();
    MenuItem setIcon(Drawable icon);
    MenuItem setIcon(int id);
    Drawable getIcon();
    MenuItem setIntent(Intent intent);
    Intent getIntent();
    MenuItem setShortcut(char number, char letter);
    MenuItem setNumericShortcut(char c);
    char getNumericShortcut();
    MenuItem setAlphabeticShortcut(char c);
    char getAlphabeticShortcut();
    MenuItem setCheckable(boolean on);
    boolean isCheckable();
    MenuItem setChecked(boolean on);
    boolean isChecked();
    MenuItem setVisible(boolean on);
    boolean isVisible();
    MenuItem setEnabled(boolean on);
    boolean isEnabled();
    boolean hasSubMenu();
    SubMenu getSubMenu();
    MenuItem setOnMenuItemClickListener(OnMenuItemClickListener one);
    ContextMenu.ContextMenuInfo getMenuInfo();
    void setShowAsAction(int how);
    MenuItem setShowAsActionFlags(int how);
    MenuItem setActionView(View view);
    MenuItem setActionView(int layout);
    View getActionView();
    MenuItem setActionProvider(ActionProvider provider);
    ActionProvider getActionProvider();
    boolean expandActionView();
    boolean collapseActionView();
    boolean isActionViewExpanded();
    MenuItem setOnActionExpandListener(OnActionExpandListener one);
    default MenuItem setIconTintList(ColorStateList tint) { return this; }
    default ColorStateList getIconTintList() { return null; }
    default MenuItem setIconTintMode(PorterDuff.Mode mode) { return this; }
    default PorterDuff.Mode getIconTintMode() { return null; }
    default MenuItem setIconTintBlendMode(BlendMode mode) { return this; }
    default BlendMode getIconTintBlendMode() { return null; }
    default MenuItem setShortcut(char number, char letter, int modifiers, int others) { return setShortcut(number, letter); }
    default MenuItem setNumericShortcut(char c, int modifiers) { return setNumericShortcut(c); }
    default int getNumericModifiers() { return KeyEvent.META_CTRL_ON; }
    default MenuItem setAlphabeticShortcut(char c, int modifiers) { return setAlphabeticShortcut(c); }
    default int getAlphabeticModifiers() { return KeyEvent.META_CTRL_ON; }
    default MenuItem setContentDescription(CharSequence text) { return this; }
    default CharSequence getContentDescription() { return null; }
    default MenuItem setTooltipText(CharSequence text) { return this; }
    default CharSequence getTooltipText() { return null; }
}
