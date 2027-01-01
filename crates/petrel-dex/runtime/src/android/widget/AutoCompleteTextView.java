// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.database.DataSetObserver;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.text.Editable;
import android.text.Selection;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.AttributeSet;
import android.view.ContextThemeWrapper;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.CompletionInfo;
import android.view.inputmethod.InputMethodManager;
import petrel.Looks;

public class AutoCompleteTextView extends EditText implements Filter.FilterListener {
    public interface Validator {
        boolean isValid(CharSequence text);
        CharSequence fixText(CharSequence invalidText);
    }

    public interface OnDismissListener {
        void onDismiss();
    }

    private static final int[] LOOK = {android.R.attr.completionHint, android.R.attr.completionThreshold, android.R.attr.dropDownSelector,
        android.R.attr.dropDownAnchor, android.R.attr.dropDownWidth, android.R.attr.dropDownHeight, android.R.attr.popupTheme,
        android.R.attr.completionHintView, android.R.attr.popupBackground};

    private final Context popupContext;
    private final ListPopupWindow popup;
    private CharSequence hint;
    private TextView hintView;
    private ListAdapter adapter;
    private Filter filter;
    private int threshold, anchorId, lastKey = KeyEvent.KEYCODE_UNKNOWN;
    private AdapterView.OnItemClickListener click;
    private AdapterView.OnItemSelectedListener select;
    private boolean closes = true, writes, wasOpen, mayOpen = true;
    private Validator validator;
    private DataSetObserver observer;
    private OnClickListener clicked;

    public AutoCompleteTextView(Context context) { this(context, null); }
    public AutoCompleteTextView(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.autoCompleteTextViewStyle); }
    public AutoCompleteTextView(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public AutoCompleteTextView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        this(context, attrs, defStyleAttr, defStyleRes, null);
    }

    public AutoCompleteTextView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes, Resources.Theme popupTheme) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, defStyleAttr, defStyleRes);
        int theme = a.getResourceId(6, 0);
        popupContext = popupTheme != null ? new ContextThemeWrapper(context, popupTheme) : theme != 0 ? new ContextThemeWrapper(context, theme) : context;
        popup = new ListPopupWindow(popupContext, attrs, defStyleAttr, defStyleRes);
        popup.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        popup.setPromptPosition(ListPopupWindow.POSITION_PROMPT_BELOW);
        if (a.hasValue(2)) popup.setListSelector(a.getDrawable(2));
        anchorId = a.getResourceId(3, View.NO_ID);
        popup.setWidth(a.getLayoutDimension(4, ViewGroup.LayoutParams.WRAP_CONTENT));
        popup.setHeight(a.getLayoutDimension(5, ViewGroup.LayoutParams.WRAP_CONTENT));
        popup.setOnItemClickListener((parent, view, position, id) -> complete(view, position, id));
        threshold = a.getInt(1, 2);
        setCompletionHint(a.getText(0));
        a.recycle();
        setFocusable(true);
        addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { doBeforeTextChanged(); }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { doAfterTextChanged(); }
        });
        super.setOnClickListener(view -> {
            if (isPopupShowing()) ensureImeVisible(true);
            if (clicked != null) clicked.onClick(view);
        });
    }

    @Override public void setOnClickListener(OnClickListener listener) { clicked = listener; }

    public void setCompletionHint(CharSequence hint) {
        this.hint = hint;
        if (hint == null) {
            popup.setPromptView(null);
            hintView = null;
        } else if (hintView == null) {
            hintView = new TextView(popupContext);
            hintView.setTextSize(13);
            hintView.setTextColor(Looks.color(popupContext, android.R.attr.textColorSecondary, 0xff808080));
            hintView.setPadding(Looks.dp(16), Looks.dp(8), Looks.dp(16), Looks.dp(8));
            hintView.setText(hint);
            popup.setPromptView(hintView);
        } else {
            hintView.setText(hint);
        }
    }

    public CharSequence getCompletionHint() { return hint; }
    public int getDropDownWidth() { return popup.getWidth(); }
    public void setDropDownWidth(int width) { popup.setWidth(width); }
    public int getDropDownHeight() { return popup.getHeight(); }
    public void setDropDownHeight(int height) { popup.setHeight(height); }
    public int getDropDownAnchor() { return anchorId; }

    public void setDropDownAnchor(int id) {
        anchorId = id;
        popup.setAnchorView(null);
    }

    public Drawable getDropDownBackground() { return popup.getBackground(); }
    public void setDropDownBackgroundDrawable(Drawable d) { popup.setBackgroundDrawable(d); }
    public void setDropDownBackgroundResource(int id) { popup.setBackgroundDrawable(getContext().getDrawable(id)); }
    public void setDropDownVerticalOffset(int offset) { popup.setVerticalOffset(offset); }
    public int getDropDownVerticalOffset() { return popup.getVerticalOffset(); }
    public void setDropDownHorizontalOffset(int offset) { popup.setHorizontalOffset(offset); }
    public int getDropDownHorizontalOffset() { return popup.getHorizontalOffset(); }
    public void setDropDownAnimationStyle(int animationStyle) { popup.setAnimationStyle(animationStyle); }
    public int getDropDownAnimationStyle() { return popup.getAnimationStyle(); }
    public boolean isDropDownAlwaysVisible() { return popup.isDropDownAlwaysVisible(); }
    public void setDropDownAlwaysVisible(boolean dropDownAlwaysVisible) { popup.setDropDownAlwaysVisible(dropDownAlwaysVisible); }
    public boolean isDropDownDismissedOnCompletion() { return closes; }
    public void setDropDownDismissedOnCompletion(boolean dropDownDismissedOnCompletion) { closes = dropDownDismissedOnCompletion; }
    public int getThreshold() { return threshold; }
    public void setThreshold(int threshold) { this.threshold = Math.max(1, threshold); }
    public void setOnItemClickListener(AdapterView.OnItemClickListener l) { click = l; }

    public void setOnItemSelectedListener(AdapterView.OnItemSelectedListener l) {
        select = l;
        popup.setOnItemSelectedListener(l);
    }

    public AdapterView.OnItemClickListener getItemClickListener() { return click; }
    public AdapterView.OnItemSelectedListener getItemSelectedListener() { return select; }
    public AdapterView.OnItemClickListener getOnItemClickListener() { return click; }
    public AdapterView.OnItemSelectedListener getOnItemSelectedListener() { return select; }
    public void setOnDismissListener(OnDismissListener dismissListener) { popup.setOnDismissListener(dismissListener == null ? null : dismissListener::onDismiss); }
    public ListAdapter getAdapter() { return adapter; }

    public <T extends ListAdapter & Filterable> void setAdapter(T adapter) {
        if (observer == null) {
            observer = new DataSetObserver() {
                @Override public void onChanged() {
                    ListAdapter now = AutoCompleteTextView.this.adapter;
                    if (now != null) post(() -> { if (AutoCompleteTextView.this.adapter != null) opened(AutoCompleteTextView.this.adapter.getCount()); });
                }
            };
        } else if (this.adapter != null) {
            this.adapter.unregisterDataSetObserver(observer);
        }
        this.adapter = adapter;
        if (adapter != null) {
            filter = adapter.getFilter();
            adapter.registerDataSetObserver(observer);
        } else {
            filter = null;
        }
        popup.setAdapter(adapter);
    }

    // ---- Keys

    @Override public boolean onKeyPreIme(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK && isPopupShowing() && !popup.isDropDownAlwaysVisible()) {
            KeyEvent.DispatcherState state = getKeyDispatcherState();
            if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                if (state != null) state.startTracking(event, this);
                return true;
            }
            if (event.getAction() == KeyEvent.ACTION_UP) {
                if (state != null) state.handleUpEvent(event);
                if (event.isTracking() && !event.isCanceled()) {
                    dismissDropDown();
                    return true;
                }
            }
        }
        return super.onKeyPreIme(keyCode, event);
    }

    @Override public boolean onKeyUp(int keyCode, KeyEvent event) {
        boolean tab = keyCode == KeyEvent.KEYCODE_TAB && event.hasNoModifiers();
        if (popup.onKeyUp(keyCode, event)) {
            if (tab || keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER) {
                if (event.hasNoModifiers()) performCompletion();
                return true;
            }
        }
        if (isPopupShowing() && tab) {
            performCompletion();
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (popup.onKeyDown(keyCode, event)) return true;
        if (!isPopupShowing() && keyCode == KeyEvent.KEYCODE_DPAD_DOWN && event.hasNoModifiers()) performValidation();
        if (isPopupShowing() && keyCode == KeyEvent.KEYCODE_TAB && event.hasNoModifiers()) return true;
        lastKey = keyCode;
        boolean handled = super.onKeyDown(keyCode, event);
        lastKey = KeyEvent.KEYCODE_UNKNOWN;
        if (handled && isPopupShowing()) clearListSelection();
        return handled;
    }

    // ---- Looking for completions

    public boolean enoughToFilter() { return getText().length() >= threshold; }

    void doBeforeTextChanged() {
        if (!writes) wasOpen = isPopupShowing();
    }

    void doAfterTextChanged() {
        // Who closed the list while the text changed wanted it closed.
        if (!writes && !(wasOpen && !isPopupShowing())) refreshAutoCompleteResults();
    }

    public final void refreshAutoCompleteResults() {
        if (writes) return;
        if (enoughToFilter()) {
            if (filter == null) return;
            mayOpen = true;
            performFiltering(getText(), lastKey);
        } else {
            if (!popup.isDropDownAlwaysVisible()) dismissDropDown();
            if (filter != null) filter.filter(null);
        }
    }

    public boolean isPopupShowing() { return popup != null && popup.isShowing(); }
    protected CharSequence convertSelectionToString(Object selectedItem) { return filter.convertResultToString(selectedItem); }
    public void clearListSelection() { popup.clearListSelection(); }
    public void setListSelection(int position) { popup.setSelection(position); }
    public int getListSelection() { return popup.getSelectedItemPosition(); }
    protected void performFiltering(CharSequence text, int keyCode) { filter.filter(text, this); }
    public void performCompletion() { complete(null, -1, -1); }

    @Override public void onCommitCompletion(CompletionInfo completion) {
        if (isPopupShowing()) popup.performItemClick(completion.getPosition());
    }

    private void complete(View view, int position, long id) {
        if (isPopupShowing()) {
            Object item = position < 0 ? popup.getSelectedItem() : adapter.getItem(position);
            if (item == null) return;
            writes = true;
            replaceText(convertSelectionToString(item));
            writes = false;
            if (click != null) {
                if (view == null || position < 0) {
                    view = popup.getSelectedView();
                    position = popup.getSelectedItemPosition();
                    id = popup.getSelectedItemId();
                }
                click.onItemClick(popup.getListView(), view, position, id);
            }
        }
        if (closes && !popup.isDropDownAlwaysVisible()) dismissDropDown();
    }

    public boolean isPerformingCompletion() { return writes; }

    public void setText(CharSequence text, boolean filter) {
        if (filter) {
            setText(text);
            return;
        }
        writes = true;
        setText(text);
        writes = false;
    }

    protected void replaceText(CharSequence text) {
        clearComposingText();
        setText(text);
        Editable now = getText();
        Selection.setSelection(now, now.length());
    }

    @Override public void onFilterComplete(int count) { opened(count); }

    private void opened(int count) {
        if (getWindowVisibility() == GONE) return;
        boolean always = popup.isDropDownAlwaysVisible();
        if ((count > 0 || always) && enoughToFilter()) {
            if (hasFocus() && hasWindowFocus() && mayOpen) showDropDown();
        } else if (!always && isPopupShowing()) {
            dismissDropDown();
            mayOpen = true;
        }
    }

    // ---- The list

    @Override public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        if (!hasWindowFocus && !popup.isDropDownAlwaysVisible()) dismissDropDown();
    }

    @Override protected void onDisplayHint(int hint) {
        super.onDisplayHint(hint);
        if (hint == INVISIBLE && !popup.isDropDownAlwaysVisible()) dismissDropDown();
    }

    @Override protected void onFocusChanged(boolean focused, int direction, Rect previouslyFocusedRect) {
        super.onFocusChanged(focused, direction, previouslyFocusedRect);
        if (focused) return;
        performValidation();
        if (!popup.isDropDownAlwaysVisible()) dismissDropDown();
    }

    @Override protected void onDetachedFromWindow() {
        dismissDropDown();
        super.onDetachedFromWindow();
    }

    public void dismissDropDown() {
        popup.dismiss();
        mayOpen = false;
    }

    @Override protected boolean setFrame(int l, int t, int r, int b) {
        boolean moved = super.setFrame(l, t, r, b);
        if (isPopupShowing()) showDropDown();
        return moved;
    }

    public void showDropDownAfterLayout() { popup.postShow(); }

    public void ensureImeVisible(boolean visible) {
        popup.setInputMethodMode(visible ? ListPopupWindow.INPUT_METHOD_NEEDED : ListPopupWindow.INPUT_METHOD_NOT_NEEDED);
        if (popup.isDropDownAlwaysVisible() || filter != null && enoughToFilter()) showDropDown();
        if (visible) ((InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE)).showSoftInput(this, 0);
    }

    public boolean isInputMethodNotNeeded() { return popup.getInputMethodMode() == ListPopupWindow.INPUT_METHOD_NOT_NEEDED; }
    public int getInputMethodMode() { return popup.getInputMethodMode(); }
    public void setInputMethodMode(int mode) { popup.setInputMethodMode(mode); }

    public void showDropDown() {
        if (popup.getAnchorView() == null) {
            View anchor = anchorId == View.NO_ID ? null : getRootView().findViewById(anchorId);
            popup.setAnchorView(anchor == null ? this : anchor);
        }
        if (!isPopupShowing()) popup.setInputMethodMode(ListPopupWindow.INPUT_METHOD_NEEDED);
        popup.show();
    }

    public void setForceIgnoreOutsideTouch(boolean forceIgnoreOutsideTouch) { popup.setForceIgnoreOutsideTouch(forceIgnoreOutsideTouch); }
    public void setValidator(Validator validator) { this.validator = validator; }
    public Validator getValidator() { return validator; }

    public void performValidation() {
        if (validator == null) return;
        CharSequence text = getText();
        if (!TextUtils.isEmpty(text) && !validator.isValid(text)) setText(validator.fixText(text));
    }

    protected Filter getFilter() { return filter; }
    @Override public CharSequence getAccessibilityClassName() { return "android.widget.AutoCompleteTextView"; }
}
