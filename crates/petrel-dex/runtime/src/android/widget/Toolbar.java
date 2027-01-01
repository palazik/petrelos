// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.R.attr;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import petrel.Menus;

/** The bar at the top of an app: a way back, a title, and its most important actions. */
public class Toolbar extends ViewGroup {
    public interface OnMenuItemClickListener { boolean onMenuItemClick(MenuItem item); }

    public static class LayoutParams extends MarginLayoutParams {
        public int gravity = Gravity.CENTER_VERTICAL | Gravity.START;
        /** One of our own parts, and not one that the app has put into the bar. */
        boolean own;

        public LayoutParams(Context context, AttributeSet attrs) {
            super(context, attrs);
            TypedArray a = context.obtainStyledAttributes(attrs, new int[] {attr.layout_gravity});
            gravity = a.getInt(0, 0);
            a.recycle();
        }

        public LayoutParams(int width, int height) { super(width, height); }
        public LayoutParams(int width, int height, int gravity) { super(width, height); this.gravity = gravity; }
        public LayoutParams(int gravity) { this(-2, -1, gravity); }
        public LayoutParams(ViewGroup.LayoutParams from) { super(from); }
        public LayoutParams(MarginLayoutParams from) { super(from); }
        public LayoutParams(LayoutParams from) { super(from); gravity = from.gravity; }
    }

    private static final int[] LOOK = {attr.titleTextAppearance, attr.subtitleTextAppearance, attr.title, attr.subtitle, attr.titleTextColor, attr.subtitleTextColor, attr.navigationIcon,
        attr.navigationContentDescription, attr.logo, attr.logoDescription, attr.popupTheme, attr.minHeight, attr.contentInsetStart, attr.contentInsetEnd, attr.contentInsetLeft, attr.contentInsetRight,
        attr.titleMargin, attr.titleMarginStart, attr.titleMarginEnd, attr.titleMarginTop, attr.titleMarginBottom, attr.collapseIcon, attr.collapseContentDescription, attr.gravity,
        attr.contentInsetStartWithNavigation, attr.contentInsetEndWithActions, attr.buttonGravity, attr.maxButtonHeight};

    private CharSequence title, subtitle, navigationText, logoText, collapseText;
    private TextView titleView, subtitleView;
    private ImageButton navigation;
    private ImageView logo;
    private Drawable collapseIcon;
    private ActionMenuView actions;
    private OnClickListener back;
    private OnMenuItemClickListener listener;
    private int titleLook, subtitleLook, theme, start, end, startWith = -1, endWith = -1, left, top, right, bottom;
    private ColorStateList titleColor, subtitleColor;

    public Toolbar(Context context) { this(context, null); }
    public Toolbar(Context context, AttributeSet attrs) { this(context, attrs, attr.toolbarStyle); }
    public Toolbar(Context context, AttributeSet attrs, int style) { this(context, attrs, style, 0); }

    public Toolbar(Context context, AttributeSet attrs, int style, int otherwise) {
        super(context, attrs, style, otherwise);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, style, otherwise);
        titleLook = a.getResourceId(0, 0);
        subtitleLook = a.getResourceId(1, 0);
        titleColor = a.getColorStateList(4);
        subtitleColor = a.getColorStateList(5);
        theme = a.getResourceId(10, 0);
        start = a.getDimensionPixelOffset(12, a.getDimensionPixelOffset(14, dp(16)));
        end = a.getDimensionPixelOffset(13, a.getDimensionPixelOffset(15, dp(4)));
        startWith = a.getDimensionPixelOffset(24, -1);
        endWith = a.getDimensionPixelOffset(25, -1);
        left = right = top = bottom = Math.max(0, a.getDimensionPixelOffset(16, 0));
        left = a.getDimensionPixelOffset(17, left);
        right = a.getDimensionPixelOffset(18, right);
        top = a.getDimensionPixelOffset(19, top);
        bottom = a.getDimensionPixelOffset(20, bottom);
        collapseIcon = a.getDrawable(21);
        collapseText = a.getText(22);
        if (getMinimumHeight() == 0) setMinimumHeight(dp(56));
        setTitle(a.getText(2));
        setSubtitle(a.getText(3));
        setNavigationIcon(a.getDrawable(6));
        setNavigationContentDescription(a.getText(7));
        setLogo(a.getDrawable(8));
        setLogoDescription(a.getText(9));
        a.recycle();
    }

    private int dp(float points) { return Math.round(points * getResources().getDisplayMetrics().density); }

    private <T extends View> T own(T view, int width, int height) {
        LayoutParams lp = new LayoutParams(width, height);
        lp.own = true;
        addView(view, lp);
        return view;
    }

    private TextView line(boolean big) {
        TextView view = new TextView(getContext());
        int look = big ? titleLook : subtitleLook;
        view.setTextColor(petrel.Looks.color(getContext(), big ? attr.textColorPrimary : attr.textColorSecondary, 0xff20262a));
        view.setTextSize(big ? 20 : 14);
        if (big) view.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        if (look != 0) view.setTextAppearance(getContext(), look);
        ColorStateList color = big ? titleColor : subtitleColor;
        if (color != null) view.setTextColor(color);
        view.setSingleLine();
        view.setEllipsize(TextUtils.TruncateAt.END);
        return own(view, -2, -2);
    }

    public CharSequence getTitle() { return title; }
    public void setTitle(int id) { setTitle(getContext().getText(id)); }

    public void setTitle(CharSequence title) {
        this.title = title;
        if (TextUtils.isEmpty(title) && titleView == null) return;
        if (titleView == null) titleView = line(true);
        titleView.setText(title);
        titleView.setVisibility(TextUtils.isEmpty(title) ? GONE : VISIBLE);
    }

    public CharSequence getSubtitle() { return subtitle; }
    public void setSubtitle(int id) { setSubtitle(getContext().getText(id)); }

    public void setSubtitle(CharSequence title) {
        subtitle = title;
        if (TextUtils.isEmpty(title) && subtitleView == null) return;
        if (subtitleView == null) subtitleView = line(false);
        subtitleView.setText(title);
        subtitleView.setVisibility(TextUtils.isEmpty(title) ? GONE : VISIBLE);
    }

    public void setTitleTextAppearance(Context context, int id) { titleLook = id; if (titleView != null) titleView.setTextAppearance(context, id); }
    public void setSubtitleTextAppearance(Context context, int id) { subtitleLook = id; if (subtitleView != null) subtitleView.setTextAppearance(context, id); }
    public void setTitleTextColor(int color) { setTitleTextColor(ColorStateList.valueOf(color)); }
    public void setTitleTextColor(ColorStateList color) { titleColor = color; if (titleView != null) titleView.setTextColor(color); }
    public void setSubtitleTextColor(int color) { setSubtitleTextColor(ColorStateList.valueOf(color)); }
    public void setSubtitleTextColor(ColorStateList color) { subtitleColor = color; if (subtitleView != null) subtitleView.setTextColor(color); }
    public void setTitleMargin(int left, int top, int right, int bottom) { this.left = left; this.top = top; this.right = right; this.bottom = bottom; requestLayout(); }
    public int getTitleMarginStart() { return left; }
    public void setTitleMarginStart(int margin) { left = margin; requestLayout(); }
    public int getTitleMarginTop() { return top; }
    public void setTitleMarginTop(int margin) { top = margin; requestLayout(); }
    public int getTitleMarginEnd() { return right; }
    public void setTitleMarginEnd(int margin) { right = margin; requestLayout(); }
    public int getTitleMarginBottom() { return bottom; }
    public void setTitleMarginBottom(int margin) { bottom = margin; requestLayout(); }
    public void setPopupTheme(int theme) { this.theme = theme; if (actions != null) actions.setPopupTheme(theme); }
    public int getPopupTheme() { return theme; }

    public void setLogo(int id) { setLogo(getContext().getDrawable(id)); }
    public Drawable getLogo() { return logo == null ? null : logo.getDrawable(); }

    public void setLogo(Drawable picture) {
        if (picture == null && logo == null) return;
        if (logo == null) logo = own(new ImageView(getContext()), -2, -2);
        logo.setImageDrawable(picture);
        logo.setVisibility(picture == null ? GONE : VISIBLE);
    }

    public void setLogoDescription(int id) { setLogoDescription(getContext().getText(id)); }
    public void setLogoDescription(CharSequence text) { logoText = text; if (logo != null) logo.setContentDescription(text); }
    public CharSequence getLogoDescription() { return logoText; }

    public void setNavigationIcon(int id) { setNavigationIcon(id == 0 ? null : getContext().getDrawable(id)); }
    public Drawable getNavigationIcon() { return navigation == null ? null : navigation.getDrawable(); }
    public View getNavigationView() { return navigation; }

    public void setNavigationIcon(Drawable icon) {
        if (icon == null && navigation == null) return;
        if (navigation == null) {
            navigation = new ImageButton(getContext());
            navigation.setBackground(petrel.Looks.drawable(getContext(), attr.selectableItemBackgroundBorderless));
            navigation.setPadding(0, 0, 0, 0);
            navigation.setScaleType(ImageView.ScaleType.CENTER);
            navigation.setContentDescription(navigationText);
            navigation.setOnClickListener(one -> { if (hasExpandedActionView()) collapseActionView(); else if (back != null) back.onClick(one); });
            own(navigation, dp(56), dp(56));
        }
        navigation.setImageDrawable(icon);
        navigation.setVisibility(icon == null ? GONE : VISIBLE);
    }

    public void setNavigationOnClickListener(OnClickListener one) { back = one; }
    public void setNavigationContentDescription(int id) { setNavigationContentDescription(id == 0 ? null : getContext().getText(id)); }
    public void setNavigationContentDescription(CharSequence text) { navigationText = text; if (navigation != null) navigation.setContentDescription(text); }
    public CharSequence getNavigationContentDescription() { return navigationText; }
    public CharSequence getCollapseContentDescription() { return collapseText; }
    public void setCollapseContentDescription(int id) { collapseText = getContext().getText(id); }
    public void setCollapseContentDescription(CharSequence text) { collapseText = text; }
    public Drawable getCollapseIcon() { return collapseIcon; }
    public void setCollapseIcon(int id) { collapseIcon = getContext().getDrawable(id); }
    public void setCollapseIcon(Drawable icon) { collapseIcon = icon; }

    // ---- Its menu

    private ActionMenuView actions() {
        if (actions == null) {
            actions = new ActionMenuView(getContext());
            actions.setPopupTheme(theme);
            actions.setOnMenuItemClickListener(item -> listener != null && listener.onMenuItemClick(item));
            own(actions, -2, -1);
        }
        return actions;
    }

    public Menu getMenu() { return actions().getMenu(); }
    /** The menu of the window, which its owner fills. */
    public void petrelMenu(Menus menu) { actions().setMenu(menu); }
    public void inflateMenu(int id) { new android.view.MenuInflater(getContext()).inflate(id, getMenu()); }
    public void setOnMenuItemClickListener(OnMenuItemClickListener one) { listener = one; }
    public void setOverflowIcon(Drawable icon) { actions().setOverflowIcon(icon); }
    public Drawable getOverflowIcon() { return actions == null ? null : actions.getOverflowIcon(); }
    public boolean isOverflowMenuShowing() { return actions != null && actions.isOverflowMenuShowing(); }
    public boolean showOverflowMenu() { return actions != null && actions.showOverflowMenu(); }
    public boolean hideOverflowMenu() { return actions != null && actions.hideOverflowMenu(); }
    public void dismissPopupMenus() { hideOverflowMenu(); }

    private MenuItem expanded() {
        if (actions == null) return null;
        Menu menu = actions.getMenu();
        for (int i = 0; i < menu.size(); i++) if (menu.getItem(i).isActionViewExpanded()) return menu.getItem(i);
        return null;
    }

    public boolean hasExpandedActionView() { return expanded() != null; }
    public void collapseActionView() { MenuItem item = expanded(); if (item != null) item.collapseActionView(); }

    public void setContentInsetsRelative(int start, int end) { this.start = start; this.end = end; requestLayout(); }
    public void setContentInsetsAbsolute(int left, int right) { setContentInsetsRelative(left, right); }
    public int getContentInsetStart() { return start; }
    public int getContentInsetEnd() { return end; }
    public int getContentInsetLeft() { return start; }
    public int getContentInsetRight() { return end; }
    public int getContentInsetStartWithNavigation() { return startWith < 0 ? start : startWith; }
    public void setContentInsetStartWithNavigation(int inset) { startWith = inset; requestLayout(); }
    public int getContentInsetEndWithActions() { return endWith < 0 ? end : endWith; }
    public void setContentInsetEndWithActions(int inset) { endWith = inset; requestLayout(); }
    public int getCurrentContentInsetStart() { return seen(navigation) ? Math.max(start, getContentInsetStartWithNavigation()) : start; }
    public int getCurrentContentInsetEnd() { return seen(actions) ? Math.max(end, getContentInsetEndWithActions()) : end; }
    public int getCurrentContentInsetLeft() { return getCurrentContentInsetStart(); }
    public int getCurrentContentInsetRight() { return getCurrentContentInsetEnd(); }

    // ---- Where everything is

    private static boolean seen(View view) { return view != null && view.getVisibility() != GONE; }

    private int measure(View child, int width, int used, int height) {
        MarginLayoutParams lp = (MarginLayoutParams) child.getLayoutParams();
        measureChildWithMargins(child, width, used, height, 0);
        return child.getMeasuredWidth() + Math.max(0, lp.leftMargin) + Math.max(0, lp.rightMargin);
    }

    /** How high the bar of a window may become at most, or 0: what an app puts there has to fit. */
    public int petrelMost;

    protected void onMeasure(int width, int height) {
        if (petrelMost > 0 && MeasureSpec.getMode(height) != MeasureSpec.EXACTLY) height = MeasureSpec.makeMeasureSpec(MeasureSpec.getMode(height) == MeasureSpec.AT_MOST ? Math.min(petrelMost, MeasureSpec.getSize(height)) : petrelMost, MeasureSpec.AT_MOST);
        int used = 0, high = 0;
        boolean search = hasExpandedActionView();
        if (titleView != null) titleView.setVisibility(search || TextUtils.isEmpty(title) ? GONE : VISIBLE);
        if (subtitleView != null) subtitleView.setVisibility(search || TextUtils.isEmpty(subtitle) ? GONE : VISIBLE);
        if (seen(navigation)) {
            used += measure(navigation, width, 0, height);
            high = navigation.getMeasuredHeight();
        }
        used = Math.max(used, seen(navigation) ? 0 : start);
        if (seen(logo)) used += measure(logo, width, used, height) + dp(12);
        if (seen(actions)) {
            actions.getLayoutParams().width = search ? -1 : -2;
            used += Math.max(measure(actions, width, used, height), 0);
            high = Math.max(high, actions.getMeasuredHeight());
        }
        used += end;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE || ((LayoutParams) child.getLayoutParams()).own) continue;
            used += measure(child, width, used, height);
            MarginLayoutParams lp = (MarginLayoutParams) child.getLayoutParams();
            if (lp.height != -1) high = Math.max(high, child.getMeasuredHeight() + lp.topMargin + lp.bottomMargin);
        }
        int words = 0, lines = 0;
        for (TextView line : new TextView[] {titleView, subtitleView}) {
            if (!seen(line)) continue;
            measureChildWithMargins(line, width, used + left + right, height, top + bottom);
            words = Math.max(words, line.getMeasuredWidth() + left + right);
            lines += line.getMeasuredHeight();
        }
        high = Math.max(high, lines == 0 ? 0 : lines + top + bottom);
        setMeasuredDimension(resolveSizeAndState(Math.max(used + words + getPaddingLeft() + getPaddingRight(), getSuggestedMinimumWidth()), width, 0),
            resolveSizeAndState(Math.max(high + getPaddingTop() + getPaddingBottom(), getSuggestedMinimumHeight()), height, 0));
    }

    private int middle(View child, int gravity) {
        int h = child.getMeasuredHeight(), from = getPaddingTop(), to = getHeight() - getPaddingBottom(), along = gravity & Gravity.VERTICAL_GRAVITY_MASK;
        MarginLayoutParams lp = (MarginLayoutParams) child.getLayoutParams();
        return along == Gravity.TOP ? from + lp.topMargin : along == Gravity.BOTTOM ? to - h - lp.bottomMargin : from + (to - from - h) / 2 + (lp.topMargin - lp.bottomMargin) / 2;
    }

    private void put(View child, int x, int gravity) {
        int y = middle(child, gravity);
        child.layout(x, y, x + child.getMeasuredWidth(), y + child.getMeasuredHeight());
    }

    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int x = getPaddingLeft(), to = r - l - getPaddingRight();
        if (seen(navigation)) {
            put(navigation, x, 0);
            x += navigation.getMeasuredWidth();
        } else {
            x = Math.max(x, start);
        }
        if (seen(navigation) && startWith >= 0) x = Math.max(x, startWith);
        if (seen(logo)) {
            put(logo, x, 0);
            x += logo.getMeasuredWidth() + dp(12);
        }
        if (seen(actions)) {
            to -= actions.getMeasuredWidth();
            put(actions, to, 0);
        } else {
            to = Math.min(to, r - l - end);
        }
        int lines = (seen(titleView) ? titleView.getMeasuredHeight() : 0) + (seen(subtitleView) ? subtitleView.getMeasuredHeight() : 0);
        int y = getPaddingTop() + (b - t - getPaddingTop() - getPaddingBottom() - lines + top - bottom) / 2;
        int words = 0;
        for (TextView line : new TextView[] {titleView, subtitleView}) {
            if (!seen(line)) continue;
            line.layout(x + left, y, x + left + line.getMeasuredWidth(), y + line.getMeasuredHeight());
            y += line.getMeasuredHeight();
            words = Math.max(words, line.getMeasuredWidth() + left + right);
        }
        x += words;
        // What the app has put into the bar: at the left, at the right, and then in the middle.
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            int across = Gravity.getAbsoluteGravity(lp.gravity, LAYOUT_DIRECTION_LTR) & Gravity.HORIZONTAL_GRAVITY_MASK;
            if (child.getVisibility() == GONE || lp.own || across == Gravity.CENTER_HORIZONTAL) continue;
            if (across == Gravity.RIGHT) {
                to -= child.getMeasuredWidth() + lp.rightMargin;
                put(child, to, lp.gravity);
                to -= lp.leftMargin;
            } else {
                put(child, x + lp.leftMargin, lp.gravity);
                x += child.getMeasuredWidth() + lp.leftMargin + lp.rightMargin;
            }
        }
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            if (child.getVisibility() == GONE || lp.own || (Gravity.getAbsoluteGravity(lp.gravity, LAYOUT_DIRECTION_LTR) & Gravity.HORIZONTAL_GRAVITY_MASK) != Gravity.CENTER_HORIZONTAL) continue;
            put(child, Math.max(x, Math.min(to - child.getMeasuredWidth(), (r - l - child.getMeasuredWidth()) / 2)), lp.gravity);
        }
    }

    /** A touch on the bar does not go to what is under it. */
    public boolean onTouchEvent(MotionEvent event) { super.onTouchEvent(event); return true; }
    public LayoutParams generateLayoutParams(AttributeSet attrs) { return new LayoutParams(getContext(), attrs); }

    protected LayoutParams generateLayoutParams(ViewGroup.LayoutParams from) {
        return from instanceof LayoutParams ? new LayoutParams((LayoutParams) from) : from instanceof MarginLayoutParams ? new LayoutParams((MarginLayoutParams) from) : new LayoutParams(from);
    }

    protected LayoutParams generateDefaultLayoutParams() { return new LayoutParams(-2, -2); }
    protected boolean checkLayoutParams(ViewGroup.LayoutParams params) { return params instanceof LayoutParams; }
}
