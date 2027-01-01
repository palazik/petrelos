// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.LocaleList;
import android.os.SystemClock;
import android.text.Editable;
import android.text.Layout;
import android.text.Selection;
import android.text.Spannable;
import android.text.method.KeyListener;
import android.view.ActionMode;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;

/** What a text view needs when its text can be written or chosen: the cursor, its two handles, and what can be done with the chosen part. */
final class Editor {
    private static final int BLINK = 500;

    final TextView view;
    KeyListener keys;
    int inputType, imeOptions, actionId, depth;
    String privateOptions;
    CharSequence actionLabel;
    Bundle extras;
    LocaleList hintLocales;
    TextView.OnEditorActionListener listener;
    ActionMode.Callback selecting, inserting;
    Drawable cursorPicture;
    boolean selectsAll, cursor = true, selectable, showsKeyboard = true, dirty, ignoresUp, dragged, selectedByFocus, chosen;

    private boolean on, blinking;
    private long shownAt, lastTap;
    private float downX, downY, tapX, tapY;
    private final Runnable blink = this::blink;
    private Handle start, end;
    private Bar bar;
    private PopupWindow wrong;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    Editor(TextView view) { this.view = view; }

    private Spannable text() { return view.getText() instanceof Spannable ? (Spannable) view.getText() : null; }
    private int dp(float points) { return Math.round(points * view.getResources().getDisplayMetrics().density); }

    // ---- The cursor

    private boolean blinks() { return cursor && keys != null && view.isFocused() && view.hasWindowFocus() && view.isEnabled() && view.getSelectionStart() == view.getSelectionEnd() && view.getSelectionStart() >= 0; }

    private void blink() {
        blinking = false;
        if (!blinks()) return;
        on = !on;
        view.invalidate();
        next();
    }

    private void next() {
        if (blinking) return;
        blinking = true;
        view.postDelayed(blink, BLINK);
    }

    /** The cursor was moved, and is seen for a while. */
    void moved() {
        on = true;
        view.removeCallbacks(blink);
        blinking = false;
        if (blinks()) next();
        if (bar != null || start != null || end != null) view.post(this::follow);
    }

    void drawCursor(Canvas canvas, Layout layout, int at) {
        if (!on || at < 0 || !blinks() || layout == null) return;
        int line = layout.getLineForOffset(at), top = layout.getLineTop(line), bottom = layout.getLineBottom(line, false);
        float x = layout.getPrimaryHorizontal(at), width = Math.max(2, dp(2));
        x = Math.max(0, Math.min(x - width / 2, Math.max(0, layout.getWidth() - width)));
        if (cursorPicture != null) {
            int w = Math.max(1, cursorPicture.getIntrinsicWidth());
            cursorPicture.setBounds((int) x, top, (int) x + w, bottom);
            cursorPicture.draw(canvas);
            return;
        }
        paint.setColor(petrel.Looks.accent(view.getContext()));
        canvas.drawRect(x, top, x + width, bottom, paint);
    }

    // ---- What happens to the view

    void begin() { if (depth++ == 0) { dirty = false; view.onBeginBatchEdit(); } }

    void end() {
        if (depth == 0 || --depth > 0) return;
        view.onEndBatchEdit();
        if (dirty) {
            dirty = false;
            view.edited();
        }
    }

    void replaced() {
        close();
        error(null);
        if (view.isFocused()) petrel.Keyboard.restart(view);
    }

    void placed() { if (bar != null || start != null || end != null || wrong != null) view.post(this::follow); }

    void focus(boolean has) {
        shownAt = SystemClock.uptimeMillis();
        selectedByFocus = false;
        Spannable text = text();
        if (has) {
            if (text != null && view.getSelectionStart() < 0) Selection.setSelection(text, keys != null ? text.length() : 0);
            if (selectsAll && text != null) {
                Selection.selectAll(text);
                selectedByFocus = true;
            }
            moved();
            if (view.getError() != null) error(view.getError());
        } else {
            view.onEndBatchEdit();
            depth = 0;
            close();
            error(null);
            if (selectable && keys == null && text != null) Selection.removeSelection(text);
            view.removeCallbacks(blink);
            blinking = on = false;
            view.invalidate();
        }
    }

    void window(boolean has) {
        if (has) {
            moved();
            return;
        }
        view.removeCallbacks(blink);
        blinking = false;
    }

    void detach() {
        close();
        error(null);
        view.removeCallbacks(blink);
        blinking = false;
    }

    /** What is wrong, in a small window under the view. */
    void error(CharSequence what) {
        if (wrong != null) {
            wrong.dismiss();
            wrong = null;
        }
        if (what == null || !view.isFocused() || !view.isAttachedToWindow()) return;
        TextView label = new TextView(view.getContext());
        label.setText(what);
        label.setTextSize(14);
        label.setTextColor(0xffffffff);
        label.setPadding(dp(14), dp(9), dp(14), dp(9));
        GradientDrawable back = new GradientDrawable();
        back.setColor(0xffb3413b);
        back.setCornerRadius(dp(14));
        label.setBackground(back);
        wrong = new PopupWindow(label, -2, -2);
        wrong.setTouchable(false);
        wrong.showAsDropDown(view, 0, dp(4));
    }

    // ---- Fingers

    void touch(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            downX = event.getX();
            downY = event.getY();
            dragged = ignoresUp = selectedByFocus = false;
        } else if (action == MotionEvent.ACTION_MOVE && !dragged) {
            dragged = Math.hypot(event.getX() - downX, event.getY() - downY) > ViewConfiguration.get(view.getContext()).getScaledTouchSlop();
        }
    }

    void tap(MotionEvent event) {
        Spannable text = text();
        if (text == null) return;
        long now = event.getEventTime();
        boolean twice = now - lastTap < ViewConfiguration.getDoubleTapTimeout() && Math.hypot(event.getX() - tapX, event.getY() - tapY) < dp(24);
        lastTap = now;
        tapX = event.getX();
        tapY = event.getY();
        if (keys != null && showsKeyboard) petrel.Keyboard.show(view);
        if (selectedByFocus) return;
        int at = view.getOffsetForPosition(event.getX(), event.getY());
        if (at < 0) return;
        if (twice && word(at)) {
            open();
            return;
        }
        boolean same = view.getSelectionStart() == at && view.getSelectionEnd() == at;
        Selection.setSelection(text, at);
        if (keys == null || text.length() == 0) {
            close();
        } else if (same && bar == null) {
            open();
        } else {
            hideBar();
            handles();
        }
    }

    /** Somebody holds a finger on the text. */
    boolean hold() {
        if (keys == null && !selectable || text() == null) return false;
        if (!view.isFocused()) view.requestFocus();
        int at = view.getOffsetForPosition(downX, downY);
        if (at < 0) return false;
        int a = Math.min(view.getSelectionStart(), view.getSelectionEnd()), b = Math.max(view.getSelectionStart(), view.getSelectionEnd());
        if (!(a < b && at >= a && at <= b) && !word(at)) Selection.setSelection(text(), at);
        open();
        return true;
    }

    private boolean word(int at) {
        Spannable text = text();
        int length = text.length();
        if (length == 0 || view.hasPasswordTransformationMethod()) {
            Selection.selectAll(text);
            return length > 0;
        }
        int a = Math.min(at, length), b = a;
        while (a > 0 && isWord(text.charAt(a - 1))) a--;
        while (b < length && isWord(text.charAt(b))) b++;
        if (a == b && b < length && !Character.isWhitespace(text.charAt(b))) b += Character.charCount(Character.codePointAt(text, b));
        if (a == b) return false;
        Selection.setSelection(text, a, b);
        return true;
    }

    private static boolean isWord(char c) { return Character.isLetterOrDigit(c) || c == '_' || c == '\'' || Character.isSurrogate(c); }

    // ---- Handles, and what can be done

    boolean isOpen() { return bar != null; }

    void open() {
        handles();
        hideBar();
        bar = new Bar(view.hasSelection() ? selecting : inserting);
        if (!bar.show()) bar = null;
    }

    private void hideBar() {
        Bar old = bar;
        bar = null;
        if (old != null) old.gone();
    }

    void close() {
        hideBar();
        if (start != null) start.gone();
        if (end != null) end.gone();
        start = end = null;
    }

    private void handles() {
        boolean two = view.hasSelection();
        if (!two && start != null) {
            start.gone();
            start = null;
        }
        if (two && start == null) start = new Handle(true);
        if (end == null) end = new Handle(false);
        follow();
    }

    private void follow() {
        if (!view.isAttachedToWindow() || view.getLayout() == null || view.getSelectionStart() < 0) {
            close();
            return;
        }
        if (start != null && !view.hasSelection()) {
            start.gone();
            start = null;
        }
        if (start != null) start.place();
        if (end != null) end.place();
        if (bar != null) bar.place();
    }

    /** Where a place in the text is, in the window. Null if it cannot be seen. */
    private int[] where(int at, boolean below) {
        Layout layout = view.getLayout();
        if (at < 0 || at > view.getText().length()) return null;
        int line = layout.getLineForOffset(at), x = (int) layout.getPrimaryHorizontal(at) + view.getTotalPaddingLeft() - view.getScrollX();
        int y = (below ? layout.getLineBottom(line) : layout.getLineTop(line)) + view.getTotalPaddingTop() - view.getScrollY();
        Rect seen = new Rect();
        if (!view.getLocalVisibleRect(seen)) return null;
        if (x < seen.left - dp(4) || x > seen.right + dp(4) || y < seen.top - dp(4) || y > seen.bottom + dp(4)) return null;
        int[] out = new int[2];
        view.getLocationInWindow(out);
        out[0] += x;
        out[1] += y;
        return out;
    }

    private final class Handle extends View {
        private final boolean first;
        private final PopupWindow window;
        private float gripX, gripY;
        private boolean moving, moved;

        Handle(boolean first) {
            super(view.getContext());
            this.first = first;
            window = new PopupWindow(this, dp(44), dp(40));
            window.setClippingEnabled(false);
            window.setSplitTouchEnabled(true);
        }

        private int at() {
            int a = view.getSelectionStart(), b = view.getSelectionEnd();
            return first ? Math.min(a, b) : Math.max(a, b);
        }

        void place() {
            int[] where = where(at(), true);
            if (where == null && !moving) {
                if (window.isShowing()) window.dismiss();
                return;
            }
            if (where == null) return;
            int x = where[0] - dp(22), y = where[1];
            if (window.isShowing()) window.update(x, y, -1, -1);
            else window.showAtLocation(view, Gravity.NO_GRAVITY, x, y);
        }

        void gone() { if (window.isShowing()) window.dismiss(); }

        protected void onDraw(Canvas canvas) {
            float radius = dp(9), x = getWidth() / 2f, y = radius + dp(1);
            paint.setColor(petrel.Looks.accent(view.getContext()));
            // One chosen place has its handle under it, and two have them at the sides.
            if (start != null || first) x += first ? -radius : radius;
            canvas.drawCircle(x, y, radius, paint);
            if (start != null || first) canvas.drawRect(first ? x : x - radius, y - radius, first ? x + radius : x, y, paint);
            else canvas.drawRect(x - dp(1), 0, x + dp(1), y, paint);
        }

        public boolean onTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    moving = true;
                    moved = false;
                    gripX = event.getX() - getWidth() / 2f;
                    gripY = event.getY();
                    downX = event.getRawX();
                    downY = event.getRawY();
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (!moved && Math.hypot(event.getRawX() - downX, event.getRawY() - downY) < dp(3)) break;
                    if (!moved) hideBar();
                    moved = true;
                    int[] origin = new int[2];
                    view.getLocationOnScreen(origin);
                    int to = view.getOffsetForPosition(event.getRawX() - gripX - origin[0], event.getRawY() - gripY - origin[1] - view.getLineHeight() / 2f);
                    Spannable text = text();
                    if (to < 0 || text == null) break;
                    if (start == null) {
                        Selection.setSelection(text, to);
                    } else {
                        int a = Math.min(view.getSelectionStart(), view.getSelectionEnd()), b = Math.max(view.getSelectionStart(), view.getSelectionEnd());
                        // The two never pass each other.
                        if (first) Selection.setSelection(text, Math.min(to, b - 1), b);
                        else Selection.setSelection(text, a, Math.max(to, a + 1));
                    }
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    moving = false;
                    if (moved && start == null) break;
                    if (bar != null) hideBar();
                    else open();
                    break;
            }
            return true;
        }
    }

    /** Cut, copy, paste and what the app adds to them. */
    private final class Bar extends ActionMode implements petrel.Menus.Callback {
        private final petrel.Menus menu = new petrel.Menus(view.getContext());
        private final ActionMode.Callback own;
        private PopupWindow window;
        private View content;

        Bar(ActionMode.Callback own) {
            this.own = own;
            menu.callback = this;
            fill();
            setType(TYPE_FLOATING);
        }

        private void fill() {
            menu.clear();
            if (view.canCut()) menu.add(0, TextView.ID_CUT, 1, "Cut");
            if (view.canCopy()) menu.add(0, TextView.ID_COPY, 2, "Copy");
            if (view.canPaste()) menu.add(0, TextView.ID_PASTE, 3, "Paste");
            if (view.canSelectAllText()) menu.add(0, TextView.ID_SELECT_ALL, 4, "Select all");
        }

        boolean show() {
            if (own != null) {
                if (!own.onCreateActionMode(this, menu)) return false;
                own.onPrepareActionMode(this, menu);
            }
            if (!menu.hasVisibleItems()) return false;
            LinearLayout row = new LinearLayout(view.getContext());
            for (int i = 0; i < menu.size(); i++) {
                MenuItem item = menu.getItem(i);
                if (!item.isVisible()) continue;
                TextView button = new TextView(view.getContext());
                button.setText(item.getTitle());
                button.setTextSize(15);
                button.setTextColor(0xfff2f4f5);
                button.setGravity(Gravity.CENTER);
                button.setPadding(dp(14), 0, dp(14), 0);
                button.setOnClickListener(one -> ((petrel.Menus.Item) item).choose());
                row.addView(button, new LinearLayout.LayoutParams(-2, dp(44)));
            }
            GradientDrawable back = new GradientDrawable();
            back.setColor(0xff2a3136);
            back.setCornerRadius(dp(22));
            HorizontalScrollView sheet = new HorizontalScrollView(view.getContext());
            sheet.setBackground(back);
            sheet.setPadding(dp(6), 0, dp(6), 0);
            sheet.setClipToOutline(true);
            sheet.addView(row);
            content = sheet;
            window = new PopupWindow(sheet, -2, -2);
            window.setClippingEnabled(true);
            place();
            return true;
        }

        void place() {
            int a = Math.min(view.getSelectionStart(), view.getSelectionEnd()), b = Math.max(view.getSelectionStart(), view.getSelectionEnd());
            int[] top = where(a, false), last = where(b, false);
            if (top == null) top = last;
            if (top == null) {
                if (window.isShowing()) window.dismiss();
                return;
            }
            int width = view.getRootView().getWidth();
            content.measure(View.MeasureSpec.makeMeasureSpec(width - dp(16), View.MeasureSpec.AT_MOST), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            int w = content.getMeasuredWidth(), middle = last != null && last[1] == top[1] ? (top[0] + last[0]) / 2 : top[0];
            int x = Math.max(dp(8), Math.min(width - w - dp(8), middle - w / 2)), y = top[1] - dp(52);
            if (y < dp(4)) {
                int[] under = where(b, true);
                y = (under == null ? top[1] + view.getLineHeight() : under[1]) + dp(34);
            }
            if (window.isShowing()) window.update(x, y, -1, -1);
            else window.showAtLocation(view, Gravity.NO_GRAVITY, x, y);
        }

        void gone() {
            if (window != null && window.isShowing()) window.dismiss();
            if (own != null) own.onDestroyActionMode(this);
        }

        public boolean onMenuItemSelected(petrel.Menus menu, MenuItem item) {
            if (own != null && own.onActionItemClicked(this, item)) return true;
            if (view.onTextContextMenuItem(item.getItemId())) return true;
            finish();
            return true;
        }

        public void setTitle(CharSequence title) {}
        public void setTitle(int title) {}
        public void setSubtitle(CharSequence title) {}
        public void setSubtitle(int title) {}
        public void setCustomView(View view) {}
        public void invalidate() { if (bar == this) open(); }
        public void finish() { if (bar == this) close(); }
        public Menu getMenu() { return menu; }
        public CharSequence getTitle() { return null; }
        public CharSequence getSubtitle() { return null; }
        public View getCustomView() { return null; }
        public MenuInflater getMenuInflater() { return new MenuInflater(view.getContext()); }
    }

    // ---- The keyboard

    InputConnection connect() {
        return new BaseInputConnection(view, true) {
            private int open;

            public Editable getEditable() { return view.getEditableText(); }

            public boolean beginBatchEdit() {
                open++;
                view.beginBatchEdit();
                return true;
            }

            public boolean endBatchEdit() {
                if (open == 0) return false;
                open--;
                view.endBatchEdit();
                return open > 0;
            }

            public boolean commitText(CharSequence text, int cursor) {
                hideBar();
                error(null);
                return getEditable() != null && super.commitText(text, cursor);
            }

            public boolean performEditorAction(int action) {
                view.onEditorAction(action);
                return true;
            }

            public boolean performContextMenuAction(int id) {
                view.beginBatchEdit();
                view.onTextContextMenuItem(id);
                view.endBatchEdit();
                return true;
            }

            public boolean performPrivateCommand(String action, Bundle data) { return view.onPrivateIMECommand(action, data); }
        };
    }
}
