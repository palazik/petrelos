// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.database.DataSetObserver;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Parcel;
import android.os.Parcelable;
import android.util.AttributeSet;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import petrel.Host;
import petrel.Looks;

public class Spinner extends AbsSpinner implements DialogInterface.OnClickListener {
    public static final int MODE_DIALOG = 0, MODE_DROPDOWN = 1;
    private static final int[] LOOK = {android.R.attr.spinnerMode, android.R.attr.popupTheme, android.R.attr.popupBackground,
        android.R.attr.dropDownWidth, android.R.attr.gravity, android.R.attr.prompt, android.R.attr.dropDownSelector, android.R.attr.background,
        android.R.attr.dropDownHorizontalOffset, android.R.attr.dropDownVerticalOffset};

    private final Context popupContext;
    private final Rect pad = new Rect();
    private final Popup popup;
    private int dropDownWidth, gravity;
    private ListPopupWindow.Forward forward;
    private Choices waiting;

    public Spinner(Context context) { this(context, null); }
    public Spinner(Context context, int mode) { this(context, null, android.R.attr.spinnerStyle, mode); }
    public Spinner(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.spinnerStyle); }
    public Spinner(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0, -1); }
    public Spinner(Context context, AttributeSet attrs, int defStyleAttr, int mode) { this(context, attrs, defStyleAttr, 0, mode); }

    public Spinner(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes, int mode) {
        this(context, attrs, defStyleAttr, defStyleRes, mode, null);
    }

    public Spinner(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes, int mode, Resources.Theme popupTheme) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, defStyleAttr, defStyleRes);
        int theme = a.getResourceId(1, 0);
        popupContext = popupTheme != null ? new ContextThemeWrapper(context, popupTheme) : theme != 0 ? new ContextThemeWrapper(context, theme) : context;
        if (!a.hasValue(7) && !Looks.said(attrs, android.R.attr.background) && Looks.ours(context, attrs, defStyleAttr, defStyleRes, android.R.attr.spinnerStyle)) {
            setBackground(Looks.picture(context, "spinner"));
            if (getMinimumHeight() == 0) setMinimumHeight(Looks.dp(44));
        }
        if (mode == -1) mode = a.getInt(0, MODE_DROPDOWN);
        setClickable(true);
        dropDownWidth = a.getLayoutDimension(3, ViewGroup.LayoutParams.WRAP_CONTENT);
        gravity = a.getInt(4, Gravity.CENTER);
        if (mode == MODE_DIALOG) {
            popup = new InDialog();
        } else {
            DropDown down = new DropDown(popupContext, attrs, defStyleAttr, defStyleRes);
            if (a.hasValue(2)) down.setBackgroundDrawable(a.getDrawable(2));
            if (a.hasValue(6)) down.setListSelector(a.getDrawable(6));
            popup = down;
            forward = new ListPopupWindow.Forward(this) {
                @Override ListPopupWindow popup() { return down; }

                @Override boolean start() {
                    if (!down.isShowing()) down.open();
                    return true;
                }
            };
        }
        popup.setPromptText(a.getText(5));
        a.recycle();
        if (waiting != null) popup.setAdapter(waiting);
        waiting = null;
    }

    public Context getPopupContext() { return popupContext; }
    public void setPopupBackgroundDrawable(Drawable background) { popup.setBackgroundDrawable(background); }
    public void setPopupBackgroundResource(int resId) { setPopupBackgroundDrawable(popupContext.getDrawable(resId)); }
    public Drawable getPopupBackground() { return popup.getBackground(); }
    public boolean isPopupShowing() { return popup != null && popup.isShowing(); }
    public void setDropDownVerticalOffset(int pixels) { popup.setVerticalOffset(pixels); }
    public int getDropDownVerticalOffset() { return popup.getVerticalOffset(); }
    public void setDropDownHorizontalOffset(int pixels) { popup.setHorizontalOffset(pixels); }
    public int getDropDownHorizontalOffset() { return popup.getHorizontalOffset(); }
    /** Only a drop-down has a width of its own. */
    public void setDropDownWidth(int pixels) { if (popup instanceof DropDown) dropDownWidth = pixels; }
    public int getDropDownWidth() { return dropDownWidth; }

    @Override public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        for (int i = getChildCount() - 1; i >= 0; i--) getChildAt(i).setEnabled(enabled);
    }

    public void setGravity(int gravity) {
        if (this.gravity == gravity) return;
        if ((gravity & Gravity.HORIZONTAL_GRAVITY_MASK) == 0) gravity |= Gravity.START;
        this.gravity = gravity;
        requestLayout();
    }

    public int getGravity() { return gravity; }

    @Override public void setAdapter(SpinnerAdapter adapter) {
        super.setAdapter(adapter);
        Context context = popupContext == null ? getContext() : popupContext;
        Choices choices = new Choices(adapter, context.getTheme());
        // The constructor of AbsSpinner may already bring the things of the XML.
        if (popup == null) waiting = choices;
        else popup.setAdapter(choices);
    }

    @Override public int getBaseline() {
        View child = getChildCount() > 0 ? getChildAt(0) : mItemCount > 0 && mAdapter != null ? viewFor(0) : null;
        if (child == null) return -1;
        int line = child.getBaseline();
        return line >= 0 ? child.getTop() + line : -1;
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (popup != null && popup.isShowing()) popup.dismiss();
    }

    @Override public void setOnItemClickListener(OnItemClickListener l) {
        throw new RuntimeException("setOnItemClickListener cannot be used with a spinner.");
    }

    @Override public boolean onTouchEvent(MotionEvent event) { return forward != null && forward.onTouch(this, event) || super.onTouchEvent(event); }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        // Wide enough for the widest of the choices, so that it does not change its size with them.
        if (popup == null || MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.AT_MOST) return;
        int wide = Math.max(getMeasuredWidth(), contentWidth(mAdapter, getBackground()));
        setMeasuredDimension(Math.min(wide, MeasureSpec.getSize(widthMeasureSpec)), getMeasuredHeight());
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        mInLayout = true;
        layout(0, false);
        mInLayout = false;
    }

    @Override void layout(int delta, boolean animate) {
        if (mDataChanged) {
            made.clear();
            handleDataChanged();
        }
        if (mItemCount == 0) {
            resetList();
            return;
        }
        if (mNextSelectedPosition >= 0) setSelectedPositionInt(mNextSelectedPosition);
        int left = getPaddingLeft(), room = getWidth() - left - getPaddingRight();
        if (mAdapter != null && mSelectedPosition >= 0) {
            View child = viewFor(mSelectedPosition);
            mFirstPosition = mSelectedPosition;
            if (child.getParent() != this) {
                removeAllViewsInLayout();
                addViewInLayout(child, 0, child.getLayoutParams());
            }
            made.clear();
            mDataChanged = false;
            child.setSelected(hasFocus());
            child.setEnabled(isEnabled());
            ViewGroup.LayoutParams lp = child.getLayoutParams();
            child.measure(ViewGroup.getChildMeasureSpec(MeasureSpec.makeMeasureSpec(getWidth(), MeasureSpec.EXACTLY), left + getPaddingRight(), lp.width),
                ViewGroup.getChildMeasureSpec(mHeightMeasureSpec, getPaddingTop() + getPaddingBottom(), lp.height));
            int wide = child.getMeasuredWidth(), high = child.getMeasuredHeight(), x = left;
            int top = getPaddingTop() + (getMeasuredHeight() - getPaddingTop() - getPaddingBottom() - high) / 2;
            switch (gravity & Gravity.HORIZONTAL_GRAVITY_MASK) {
                case Gravity.CENTER_HORIZONTAL: x = left + room / 2 - wide / 2; break;
                case Gravity.RIGHT: x = left + room - wide; break;
                default:
            }
            child.layout(x, top, x + wide, top + high);
        }
        invalidate();
        checkSelectionChanged();
        mDataChanged = mNeedSync = false;
        setNextSelectedPositionInt(mSelectedPosition);
    }

    @Override public boolean performClick() {
        boolean handled = super.performClick();
        if (!handled) {
            handled = true;
            if (!popup.isShowing()) popup.open();
        }
        return handled;
    }

    @Override public void onClick(DialogInterface dialog, int which) {
        setSelection(which);
        dialog.dismiss();
    }

    @Override public CharSequence getAccessibilityClassName() { return "android.widget.Spinner"; }
    public void setPrompt(CharSequence prompt) { popup.setPromptText(prompt); }
    public void setPromptId(int promptId) { setPrompt(getContext().getText(promptId)); }
    public CharSequence getPrompt() { return popup.getHintText(); }

    /** Looks at no more than 15 things around the chosen one. */
    int contentWidth(SpinnerAdapter adapter, Drawable background) {
        if (adapter == null) return 0;
        int width = 0, type = 0, free = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        int from = Math.max(0, getSelectedItemPosition()), to = Math.min(adapter.getCount(), from + 15);
        from = Math.max(0, from - (15 - (to - from)));
        View view = null;
        for (int i = from; i < to; i++) {
            int now = adapter.getItemViewType(i);
            if (now != type) view = null;
            type = now;
            view = adapter.getView(i, view, this);
            if (view.getLayoutParams() == null) {
                view.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            view.measure(free, free);
            width = Math.max(width, view.getMeasuredWidth());
        }
        if (background != null && background.getPadding(pad)) width += pad.left + pad.right;
        return width;
    }

    static class SavedState extends AbsSpinner.SavedState {
        boolean open;

        SavedState(Parcelable superState) { super(superState); }

        SavedState(Parcel in) {
            super(in);
            open = in.readByte() != 0;
        }

        @Override public void writeToParcel(Parcel out, int flags) {
            super.writeToParcel(out, flags);
            out.writeByte((byte) (open ? 1 : 0));
        }

        public static final Parcelable.Creator<SavedState> CREATOR = new Parcelable.Creator<SavedState>() {
            @Override public SavedState createFromParcel(Parcel in) { return new SavedState(in); }
            @Override public SavedState[] newArray(int size) { return new SavedState[size]; }
        };
    }

    @Override public Parcelable onSaveInstanceState() {
        SavedState out = new SavedState(((AbsSpinner.SavedState) super.onSaveInstanceState()).getSuperState());
        save(out);
        out.open = isPopupShowing();
        return out;
    }

    @Override public void onRestoreInstanceState(Parcelable state) {
        super.onRestoreInstanceState(state);
        if (!(state instanceof SavedState) || !((SavedState) state).open) return;
        getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            @Override public void onGlobalLayout() {
                if (popup != null && !popup.isShowing()) popup.open();
                getViewTreeObserver().removeOnGlobalLayoutListener(this);
            }
        });
    }

    /** The choices as a list. */
    private static class Choices implements ListAdapter, SpinnerAdapter {
        private final SpinnerAdapter from;
        private final ListAdapter list;

        Choices(SpinnerAdapter adapter, Resources.Theme theme) {
            from = adapter;
            list = adapter instanceof ListAdapter ? (ListAdapter) adapter : null;
            if (theme == null || !(adapter instanceof ThemedSpinnerAdapter)) return;
            ThemedSpinnerAdapter themed = (ThemedSpinnerAdapter) adapter;
            if (themed.getDropDownViewTheme() == null) themed.setDropDownViewTheme(theme);
        }

        @Override public int getCount() { return from == null ? 0 : from.getCount(); }
        @Override public Object getItem(int position) { return from == null ? null : from.getItem(position); }
        @Override public long getItemId(int position) { return from == null ? -1 : from.getItemId(position); }
        @Override public View getView(int position, View convertView, ViewGroup parent) { return getDropDownView(position, convertView, parent); }
        @Override public View getDropDownView(int position, View convertView, ViewGroup parent) { return from == null ? null : from.getDropDownView(position, convertView, parent); }
        @Override public boolean hasStableIds() { return from != null && from.hasStableIds(); }
        @Override public void registerDataSetObserver(DataSetObserver observer) { if (from != null) from.registerDataSetObserver(observer); }
        @Override public void unregisterDataSetObserver(DataSetObserver observer) { if (from != null) from.unregisterDataSetObserver(observer); }
        @Override public boolean areAllItemsEnabled() { return list == null || list.areAllItemsEnabled(); }
        @Override public boolean isEnabled(int position) { return list == null || list.isEnabled(position); }
        @Override public int getItemViewType(int position) { return 0; }
        @Override public int getViewTypeCount() { return 1; }
        @Override public boolean isEmpty() { return getCount() == 0; }
    }

    private interface Popup {
        void setAdapter(ListAdapter adapter);
        void open();
        void dismiss();
        boolean isShowing();
        void setPromptText(CharSequence hintText);
        CharSequence getHintText();
        void setBackgroundDrawable(Drawable background);
        void setVerticalOffset(int px);
        void setHorizontalOffset(int px);
        Drawable getBackground();
        int getVerticalOffset();
        int getHorizontalOffset();
    }

    private final class InDialog implements Popup, DialogInterface.OnClickListener {
        private AlertDialog dialog;
        private ListAdapter choices;
        private CharSequence prompt;

        @Override public void dismiss() {
            if (dialog != null) dialog.dismiss();
            dialog = null;
        }

        @Override public boolean isShowing() { return dialog != null && dialog.isShowing(); }
        @Override public void setAdapter(ListAdapter adapter) { choices = adapter; }
        @Override public void setPromptText(CharSequence hintText) { prompt = hintText; }
        @Override public CharSequence getHintText() { return prompt; }

        @Override public void open() {
            if (choices == null) return;
            AlertDialog.Builder builder = new AlertDialog.Builder(getPopupContext());
            if (prompt != null) builder.setTitle(prompt);
            dialog = builder.setSingleChoiceItems(choices, getSelectedItemPosition(), this).create();
            dialog.show();
        }

        @Override public void onClick(DialogInterface from, int which) {
            setSelection(which);
            if (mOnItemClickListener != null) performItemClick(null, which, choices.getItemId(which));
            dismiss();
        }

        // A dialog has its own place and look.
        @Override public void setBackgroundDrawable(Drawable background) {}
        @Override public void setVerticalOffset(int px) {}
        @Override public void setHorizontalOffset(int px) {}
        @Override public Drawable getBackground() { return null; }
        @Override public int getVerticalOffset() { return 0; }
        @Override public int getHorizontalOffset() { return 0; }
    }

    private final class DropDown extends ListPopupWindow implements Popup {
        private CharSequence prompt;
        private ListAdapter choices;

        DropDown(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
            super(context, attrs, defStyleAttr, defStyleRes);
            setAnchorView(Spinner.this);
            setModal(true);
            setPromptPosition(POSITION_PROMPT_ABOVE);
            setOnItemClickListener((parent, view, position, id) -> {
                Spinner.this.setSelection(position);
                if (mOnItemClickListener != null) Spinner.this.performItemClick(view, position, choices.getItemId(position));
                dismiss();
            });
        }

        @Override public void setAdapter(ListAdapter adapter) {
            super.setAdapter(adapter);
            choices = adapter;
        }

        @Override public CharSequence getHintText() { return prompt; }
        @Override public void setPromptText(CharSequence hintText) { prompt = hintText; }

        private void size() {
            Drawable background = getBackground();
            if (background == null || !background.getPadding(pad)) pad.setEmpty();
            int sides = pad.left + pad.right, own = Spinner.this.getWidth();
            if (dropDownWidth == WRAP_CONTENT) {
                int wide = Math.min(contentWidth((SpinnerAdapter) choices, background), Host.width() - sides);
                setContentWidth(Math.max(wide, own - Spinner.this.getPaddingLeft() - Spinner.this.getPaddingRight()));
            } else if (dropDownWidth == MATCH_PARENT) {
                setContentWidth(own - Spinner.this.getPaddingLeft() - Spinner.this.getPaddingRight());
            } else {
                setContentWidth(dropDownWidth);
            }
        }

        @Override public void open() {
            boolean was = isShowing();
            size();
            setInputMethodMode(INPUT_METHOD_NOT_NEEDED);
            show();
            ListView list = getListView();
            if (list == null) return;
            list.setChoiceMode(ListView.CHOICE_MODE_SINGLE);
            setSelection(Spinner.this.getSelectedItemPosition());
            if (was) return;
            // It follows the spinner, and goes when that is gone.
            ViewTreeObserver.OnGlobalLayoutListener follows = () -> {
                if (!Spinner.this.isShown()) dismiss();
            };
            ViewTreeObserver tree = getViewTreeObserver();
            tree.addOnGlobalLayoutListener(follows);
            setOnDismissListener(() -> {
                ViewTreeObserver now = getViewTreeObserver();
                if (now != null) now.removeOnGlobalLayoutListener(follows);
            });
        }
    }
}
