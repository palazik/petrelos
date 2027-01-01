// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.database.DataSetObserver;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import petrel.Host;

public class ListPopupWindow {
    public static final int POSITION_PROMPT_ABOVE = 0, POSITION_PROMPT_BELOW = 1;
    public static final int MATCH_PARENT = ViewGroup.LayoutParams.MATCH_PARENT, WRAP_CONTENT = ViewGroup.LayoutParams.WRAP_CONTENT;
    public static final int INPUT_METHOD_FROM_FOCUSABLE = PopupWindow.INPUT_METHOD_FROM_FOCUSABLE,
        INPUT_METHOD_NEEDED = PopupWindow.INPUT_METHOD_NEEDED, INPUT_METHOD_NOT_NEEDED = PopupWindow.INPUT_METHOD_NOT_NEEDED;
    private static final int[] LOOK = {android.R.attr.dropDownHorizontalOffset, android.R.attr.dropDownVerticalOffset};

    private final Context context;
    final PopupWindow popup;
    private ListAdapter adapter;
    private DropDownListView list;
    private ViewGroup all;
    private DataSetObserver observer;
    private int width = WRAP_CONTENT, height = WRAP_CONTENT, x, y, gravity, promptPlace = POSITION_PROMPT_ABOVE;
    private boolean modal, always, ignoresOutside, hasY;
    private View anchor, prompt;
    private Drawable selector;
    private AdapterView.OnItemClickListener click;
    private AdapterView.OnItemSelectedListener select;
    private Runnable later;
    private final Rect pad = new Rect();
    /** Set by menus of a whole window: then it stands at the lower edge. */
    boolean atBottom;

    public ListPopupWindow(Context context) { this(context, null, android.R.attr.listPopupWindowStyle, 0); }
    public ListPopupWindow(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.listPopupWindowStyle, 0); }
    public ListPopupWindow(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public ListPopupWindow(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        this.context = context;
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, defStyleAttr, defStyleRes);
        x = a.getDimensionPixelOffset(0, 0);
        y = a.getDimensionPixelOffset(1, 0);
        hasY = y != 0;
        a.recycle();
        popup = new PopupWindow(context, attrs, defStyleAttr, defStyleRes);
        popup.setInputMethodMode(PopupWindow.INPUT_METHOD_NEEDED);
    }

    public void setAdapter(ListAdapter adapter) {
        if (observer == null) {
            observer = new DataSetObserver() {
                @Override public void onChanged() { if (isShowing()) show(); }
                @Override public void onInvalidated() { dismiss(); }
            };
        } else if (this.adapter != null) {
            this.adapter.unregisterDataSetObserver(observer);
        }
        this.adapter = adapter;
        if (adapter != null) adapter.registerDataSetObserver(observer);
        if (list != null) list.setAdapter(adapter);
    }

    public void setPromptPosition(int position) { promptPlace = position; }
    public int getPromptPosition() { return promptPlace; }

    public void setModal(boolean modal) {
        this.modal = modal;
        popup.setFocusable(modal);
    }

    public boolean isModal() { return modal; }
    public void setForceIgnoreOutsideTouch(boolean forceIgnoreOutsideTouch) { ignoresOutside = forceIgnoreOutsideTouch; }
    public void setDropDownAlwaysVisible(boolean dropDownAlwaysVisible) { always = dropDownAlwaysVisible; }
    public boolean isDropDownAlwaysVisible() { return always; }
    public void setSoftInputMode(int mode) { popup.setSoftInputMode(mode); }
    public int getSoftInputMode() { return popup.getSoftInputMode(); }
    public void setListSelector(Drawable selector) { this.selector = selector; }
    public Drawable getBackground() { return popup.getBackground(); }
    public void setBackgroundDrawable(Drawable d) { popup.setBackgroundDrawable(d); }
    public void setAnimationStyle(int animationStyle) { popup.setAnimationStyle(animationStyle); }
    public int getAnimationStyle() { return popup.getAnimationStyle(); }
    public View getAnchorView() { return anchor; }
    public void setAnchorView(View anchor) { this.anchor = anchor; }
    public int getHorizontalOffset() { return x; }
    public void setHorizontalOffset(int offset) { x = offset; }
    public int getVerticalOffset() { return hasY ? y : 0; }

    public void setVerticalOffset(int offset) {
        y = offset;
        hasY = true;
    }

    public void setEpicenterBounds(Rect bounds) { popup.setEpicenterBounds(bounds); }
    public Rect getEpicenterBounds() { return popup.getEpicenterBounds(); }
    public void setDropDownGravity(int gravity) { this.gravity = gravity; }
    public int getWidth() { return width; }
    public void setWidth(int width) { this.width = width; }

    public void setContentWidth(int width) {
        Drawable background = popup.getBackground();
        if (background != null && background.getPadding(pad)) width += pad.left + pad.right;
        setWidth(width);
    }

    public int getHeight() { return height; }

    public void setHeight(int height) {
        if (height < 0 && height != WRAP_CONTENT && height != MATCH_PARENT) {
            throw new IllegalArgumentException("Invalid height. Must be a positive value, MATCH_PARENT, or WRAP_CONTENT.");
        }
        this.height = height;
    }

    public void setWindowLayoutType(int layoutType) { popup.setWindowLayoutType(layoutType); }

    public void setOnItemClickListener(AdapterView.OnItemClickListener clickListener) {
        click = clickListener;
        if (list != null) list.setOnItemClickListener(click);
    }

    public void setOnItemSelectedListener(AdapterView.OnItemSelectedListener selectedListener) { select = selectedListener; }

    public void setPromptView(View prompt) {
        boolean showing = isShowing();
        if (showing && this.prompt != null && this.prompt.getParent() instanceof ViewGroup) ((ViewGroup) this.prompt.getParent()).removeView(this.prompt);
        this.prompt = prompt;
        if (showing) show();
    }

    public void postShow() {
        if (anchor == null) return;
        if (later == null) later = this::show;
        anchor.post(later);
    }

    DropDownListView makeList(Context context, boolean hijackFocus) { return new DropDownListView(context, hijackFocus); }

    public void show() {
        if (anchor == null) throw new IllegalStateException("ListPopupWindow has no anchor view");
        int high = build();
        popup.setAllowScrollingAnchorParent(!isInputMethodNotNeeded());
        int w = width == MATCH_PARENT ? MATCH_PARENT : width == WRAP_CONTENT ? anchor.getWidth() : width;
        int h = height == MATCH_PARENT ? isInputMethodNotNeeded() ? high : MATCH_PARENT : height == WRAP_CONTENT ? high : height;
        popup.setOutsideTouchable(!ignoresOutside && !always);
        if (popup.isShowing()) {
            if (!anchor.isAttachedToWindow()) return;
            popup.setWidth(w);
            popup.setHeight(h);
            popup.update(anchor, x, getVerticalOffset(), w < 0 ? -1 : w, h < 0 ? -1 : h);
            return;
        }
        popup.setWidth(w);
        popup.setHeight(h);
        if (atBottom) popup.showAtLocation(anchor, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 0, petrel.Looks.dp(12));
        else popup.showAsDropDown(anchor, x, getVerticalOffset(), gravity == 0 ? Gravity.TOP | Gravity.START : gravity);
        list.setSelection(ListView.INVALID_POSITION);
        if (!modal || list.isInTouchMode()) clearListSelection();
    }

    /** Makes the list and finds out how high it wants to be. */
    private int build() {
        int others = 0;
        if (list == null) {
            list = makeList(context, !modal);
            if (selector != null) list.setSelector(selector);
            list.setAdapter(adapter);
            list.setOnItemClickListener(click);
            list.setFocusable(true);
            list.setFocusableInTouchMode(true);
            list.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                    if (position >= 0 && list != null) list.setListSelectionHidden(false);
                    if (select != null) select.onItemSelected(parent, view, position, id);
                }

                @Override public void onNothingSelected(AdapterView<?> parent) { if (select != null) select.onNothingSelected(parent); }
            });
            all = list;
            if (prompt != null) {
                LinearLayout box = new LinearLayout(context);
                box.setOrientation(LinearLayout.VERTICAL);
                LinearLayout.LayoutParams rest = new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1);
                if (promptPlace == POSITION_PROMPT_BELOW) box.addView(list, rest);
                box.addView(prompt);
                if (promptPlace == POSITION_PROMPT_ABOVE) box.addView(list, rest);
                all = box;
            }
            popup.setContentView(all);
        }
        Drawable background = popup.getBackground();
        if (background == null || !background.getPadding(pad)) pad.setEmpty();
        int padding = pad.top + pad.bottom, wide = width == WRAP_CONTENT ? anchor.getWidth() : width == MATCH_PARENT ? Host.width() : width;
        int spec = View.MeasureSpec.makeMeasureSpec(Math.max(0, wide - pad.left - pad.right), View.MeasureSpec.EXACTLY);
        if (prompt != null) {
            prompt.measure(spec, View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            others = prompt.getMeasuredHeight();
            if (prompt.getLayoutParams() instanceof LinearLayout.LayoutParams) {
                LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) prompt.getLayoutParams();
                others += params.topMargin + params.bottomMargin;
            }
        }
        int most = atBottom ? Host.height() * 3 / 4 : popup.getMaxAvailableHeight(anchor, getVerticalOffset(), isInputMethodNotNeeded());
        if (always || height == MATCH_PARENT) return most + padding;
        list.padding();
        int content = list.measureHeightOfChildren(spec, 0, ListView.NO_POSITION, most - others, -1);
        return content + others + (content > 0 ? padding : 0);
    }

    public void dismiss() {
        popup.dismiss();
        if (prompt != null && prompt.getParent() instanceof ViewGroup) ((ViewGroup) prompt.getParent()).removeView(prompt);
        popup.setContentView(null);
        list = null;
    }

    public void setOnDismissListener(PopupWindow.OnDismissListener listener) { popup.setOnDismissListener(listener); }
    public void setInputMethodMode(int mode) { popup.setInputMethodMode(mode); }
    public int getInputMethodMode() { return popup.getInputMethodMode(); }

    public void setSelection(int position) {
        if (!isShowing() || list == null) return;
        list.setListSelectionHidden(false);
        list.setSelection(position);
        if (list.getChoiceMode() != ListView.CHOICE_MODE_NONE) list.setItemChecked(position, true);
    }

    public void clearListSelection() {
        if (list == null) return;
        list.setListSelectionHidden(true);
        list.setSelectedPositionInt(ListView.INVALID_POSITION);
        list.setNextSelectedPositionInt(ListView.INVALID_POSITION);
        list.requestLayout();
    }

    public boolean isShowing() { return popup.isShowing(); }
    public boolean isInputMethodNotNeeded() { return popup.getInputMethodMode() == INPUT_METHOD_NOT_NEEDED; }

    public boolean performItemClick(int position) {
        if (!isShowing() || list == null) return false;
        if (click != null) click.onItemClick(list, list.getChildAt(position - list.getFirstVisiblePosition()), position, list.getAdapter().getItemId(position));
        return true;
    }

    public Object getSelectedItem() { return isShowing() && list != null ? list.getSelectedItem() : null; }
    public int getSelectedItemPosition() { return isShowing() && list != null ? list.getSelectedItemPosition() : ListView.INVALID_POSITION; }
    public long getSelectedItemId() { return isShowing() && list != null ? list.getSelectedItemId() : ListView.INVALID_ROW_ID; }
    public View getSelectedView() { return isShowing() && list != null ? list.getSelectedView() : null; }
    public ListView getListView() { return list; }

    /** The keys of a text field that has this list below it. */
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (!isShowing() || list == null || adapter == null || keyCode == KeyEvent.KEYCODE_SPACE) return false;
        int now = list.getSelectedItemPosition();
        if (now < 0 && KeyEvent.isConfirmKey(keyCode)) return false;
        boolean below = !popup.isAboveAnchor();
        int first = 0, last = adapter.getCount() - 1;
        // Beyond the end that touches the text field the selection goes back into the text.
        if (below && keyCode == KeyEvent.KEYCODE_DPAD_UP && now <= first || !below && keyCode == KeyEvent.KEYCODE_DPAD_DOWN && now >= last) {
            clearListSelection();
            popup.setInputMethodMode(PopupWindow.INPUT_METHOD_NEEDED);
            show();
            return now >= 0;
        }
        if (keyCode != KeyEvent.KEYCODE_DPAD_DOWN && keyCode != KeyEvent.KEYCODE_DPAD_UP && !KeyEvent.isConfirmKey(keyCode)) return false;
        list.setListSelectionHidden(false);
        boolean done = list.onKeyDown(keyCode, event);
        if (done) popup.setInputMethodMode(PopupWindow.INPUT_METHOD_NOT_NEEDED);
        return done;
    }

    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (!isShowing() || list == null || list.getSelectedItemPosition() < 0) return false;
        boolean done = list.onKeyUp(keyCode, event);
        if (done && KeyEvent.isConfirmKey(keyCode)) dismiss();
        return done;
    }

    public boolean onKeyPreIme(int keyCode, KeyEvent event) {
        if (keyCode != KeyEvent.KEYCODE_BACK || !isShowing() || anchor == null) return false;
        KeyEvent.DispatcherState state = anchor.getKeyDispatcherState();
        if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
            if (state != null) state.startTracking(event, this);
            return true;
        }
        if (event.getAction() != KeyEvent.ACTION_UP) return false;
        if (state != null) state.handleUpEvent(event);
        if (!event.isTracking() || event.isCanceled()) return false;
        dismiss();
        return true;
    }

    public View.OnTouchListener createDragToOpenListener(View src) {
        return new Forward(src) {
            @Override ListPopupWindow popup() { return ListPopupWindow.this; }
        };
    }

    public void setOverlapAnchor(boolean overlap) { popup.setOverlapAnchor(overlap); }

    /** Opens the popup when a finger leaves the button downwards, and lets it choose there without lifting it. */
    abstract static class Forward implements View.OnTouchListener {
        private final View from;
        private boolean on;
        private float startX, startY;
        private final int[] here = new int[2], there = new int[2];

        Forward(View from) {
            this.from = from;
        }

        abstract ListPopupWindow popup();

        boolean start() {
            ListPopupWindow popup = popup();
            if (popup != null && !popup.isShowing()) popup.show();
            return popup != null;
        }

        void stop() {
            ListPopupWindow popup = popup();
            if (popup != null && popup.isShowing()) popup.dismiss();
        }

        @Override public boolean onTouch(View view, MotionEvent event) {
            if (on) {
                on = pass(event);
                if (!on) stop();
                return true;
            }
            if (!from.isEnabled()) return false;
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                startX = event.getX();
                startY = event.getY();
            } else if (event.getActionMasked() == MotionEvent.ACTION_MOVE) {
                int slop = ViewConfiguration.get(from.getContext()).getScaledTouchSlop();
                float px = event.getX(), py = event.getY();
                boolean out = px < -slop || py < -slop || px > from.getWidth() + slop || py > from.getHeight() + slop;
                if (out && Math.abs(py - startY) > Math.abs(px - startX) && start()) {
                    on = true;
                    if (from.getParent() != null) from.getParent().requestDisallowInterceptTouchEvent(true);
                    MotionEvent cancel = MotionEvent.obtain(event);
                    cancel.setAction(MotionEvent.ACTION_CANCEL);
                    from.onTouchEvent(cancel);
                    cancel.recycle();
                    return true;
                }
            }
            return false;
        }

        private boolean pass(MotionEvent event) {
            ListPopupWindow popup = popup();
            DropDownListView list = popup == null || !popup.isShowing() ? null : popup.list;
            if (list == null || !list.isShown()) return false;
            from.getLocationOnScreen(here);
            list.getLocationOnScreen(there);
            MotionEvent moved = MotionEvent.obtain(event);
            moved.offsetLocation(here[0] - there[0], here[1] - there[1]);
            boolean goesOn = list.forwarded(moved);
            moved.recycle();
            return goesOn;
        }
    }
}
