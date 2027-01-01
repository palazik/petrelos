// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.app.SearchManager;
import android.app.SearchableInfo;
import android.content.ActivityNotFoundException;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.res.TypedArray;
import android.database.Cursor;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Parcel;
import android.os.Parcelable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.AttributeSet;
import android.util.Log;
import android.view.CollapsibleActionView;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import petrel.Looks;

public class SearchView extends LinearLayout implements CollapsibleActionView {
    public interface OnQueryTextListener {
        boolean onQueryTextSubmit(String query);
        boolean onQueryTextChange(String newText);
    }

    public interface OnCloseListener {
        boolean onClose();
    }

    public interface OnSuggestionListener {
        boolean onSuggestionSelect(int position);
        boolean onSuggestionClick(int position);
    }

    private static final int[] LOOK = {android.R.attr.iconifiedByDefault, android.R.attr.maxWidth, android.R.attr.queryHint, android.R.attr.imeOptions,
        android.R.attr.inputType, android.R.attr.focusable};
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT, FULL = ViewGroup.LayoutParams.MATCH_PARENT;

    private final Field field;
    private final ImageView open, sign, close, go;
    private final LinearLayout box;
    private OnQueryTextListener listener;
    private OnCloseListener closing;
    private OnFocusChangeListener focusing;
    private OnSuggestionListener choosing;
    private OnClickListener searching;
    private boolean closesByDefault, closed, submits, refines, leaves, inBar;
    private CursorAdapter suggestions;
    private CharSequence hint, old, typed;
    private SearchableInfo searchable;
    private Bundle extra;
    private int maxWidth = -1, kept;

    public SearchView(Context context) { this(context, null); }
    public SearchView(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.searchViewStyle); }
    public SearchView(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public SearchView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        setGravity(Gravity.CENTER_VERTICAL);
        open = button(context, "search", "Search");
        addView(open, new LayoutParams(Looks.dp(48), Looks.dp(48)));
        box = new LinearLayout(context);
        box.setGravity(Gravity.CENTER_VERTICAL);
        addView(box, new LayoutParams(0, FULL, 1));
        sign = new ImageView(context);
        sign.setScaleType(ImageView.ScaleType.CENTER);
        sign.setImageDrawable(Looks.picture(context, "search"));
        sign.setAlpha(0.6f);
        box.addView(sign, new LayoutParams(Looks.dp(36), Looks.dp(48)));
        field = new Field(context);
        field.owner = this;
        field.setBackground(null);
        field.setSingleLine(true);
        field.setGravity(Gravity.CENTER_VERTICAL);
        field.setPadding(Looks.dp(8), 0, Looks.dp(8), 0);
        field.setDropDownAnchor(View.NO_ID);
        field.setDropDownBackgroundDrawable(Looks.picture(context, "popup"));
        field.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_AUTO_COMPLETE);
        box.addView(field, new LayoutParams(0, FULL, 1));
        close = button(context, "close", "Clear");
        box.addView(close, new LayoutParams(Looks.dp(44), Looks.dp(48)));
        go = button(context, "go", "Submit");
        addView(go, new LayoutParams(Looks.dp(48), Looks.dp(48)));

        open.setOnClickListener(view -> opened());
        close.setOnClickListener(view -> closed());
        go.setOnClickListener(view -> submit());
        field.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int before, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int after) { changed(s); }
            @Override public void afterTextChanged(Editable s) {}
        });
        field.setOnEditorActionListener((view, action, event) -> {
            submit();
            return true;
        });
        field.setOnItemClickListener((parent, view, position, id) -> chosen(position));
        field.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) { selected(position); }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        field.setOnKeyListener((view, code, event) -> {
            if (code != KeyEvent.KEYCODE_ENTER || !event.hasNoModifiers() || field.getListSelection() != ListView.INVALID_POSITION) return false;
            if (event.getAction() == KeyEvent.ACTION_UP) submit();
            return true;
        });
        field.setOnFocusChangeListener((view, has) -> { if (focusing != null) focusing.onFocusChange(this, has); });

        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, defStyleAttr, defStyleRes);
        setIconifiedByDefault(a.getBoolean(0, true));
        int width = a.getDimensionPixelSize(1, -1), options = a.getInt(3, -1), type = a.getInt(4, -1);
        if (width != -1) setMaxWidth(width);
        hint = a.getText(2);
        if (options != -1) setImeOptions(options);
        if (type != -1) setInputType(type);
        setFocusable(a.getBoolean(5, true));
        a.recycle();
        see(closesByDefault);
        showHint();
    }

    private static ImageView button(Context context, String picture, String says) {
        ImageView out = new ImageView(context);
        out.setScaleType(ImageView.ScaleType.CENTER);
        out.setImageDrawable(Looks.picture(context, picture));
        out.setBackground(Looks.picture(context, "pressed"));
        out.setContentDescription(says);
        out.setFocusable(true);
        out.setClickable(true);
        return out;
    }

    /** The field. It gives the focus to the whole, and a back key leaves the search. */
    private static final class Field extends AutoCompleteTextView {
        SearchView owner;

        Field(Context context) { super(context); }

        @Override public boolean enoughToFilter() { return owner != null && owner.suggestions != null && super.enoughToFilter(); }
        // The list is for looking; the words are taken by the view that owns this.
        @Override protected void replaceText(CharSequence text) {}
        @Override public void performCompletion() {}

        @Override public void onWindowFocusChanged(boolean has) {
            super.onWindowFocusChanged(has);
            if (has && owner.hasFocus() && getVisibility() == VISIBLE) keyboard(true);
        }

        @Override public boolean onKeyPreIme(int code, KeyEvent event) {
            if (code == KeyEvent.KEYCODE_BACK && petrel.Keyboard.isShown()) {
                if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) {
                    owner.clearFocus();
                    keyboard(false);
                }
                return true;
            }
            return super.onKeyPreIme(code, event);
        }

        void keyboard(boolean on) {
            InputMethodManager manager = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
            if (on) post(() -> manager.showSoftInput(this, 0));
            else manager.hideSoftInputFromWindow(getWindowToken(), 0);
        }
    }

    // ---- What apps set

    public void setSearchableInfo(SearchableInfo searchable) {
        this.searchable = searchable;
        if (searchable != null) {
            field.setThreshold(searchable.getSuggestThreshold());
            field.setImeOptions(searchable.getImeOptions());
            int type = searchable.getInputType();
            if ((type & InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_TEXT) {
                type &= ~InputType.TYPE_TEXT_FLAG_AUTO_COMPLETE;
                if (searchable.getSuggestAuthority() != null) type |= InputType.TYPE_TEXT_FLAG_AUTO_COMPLETE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS;
            }
            field.setInputType(type);
            if (suggestions != null) suggestions.changeCursor(null);
            if (searchable.getSuggestAuthority() != null) {
                suggestions = new Found(getContext(), searchable);
                field.setAdapter(suggestions);
            }
            showHint();
        }
        see(isIconified());
    }

    public void setAppSearchData(Bundle appSearchData) { extra = appSearchData; }
    public void setImeOptions(int imeOptions) { field.setImeOptions(imeOptions); }
    public int getImeOptions() { return field.getImeOptions(); }
    public void setInputType(int inputType) { field.setInputType(inputType); }
    public int getInputType() { return field.getInputType(); }

    @Override public boolean requestFocus(int direction, Rect previouslyFocusedRect) {
        if (leaves || !isFocusable()) return false;
        if (isIconified()) return super.requestFocus(direction, previouslyFocusedRect);
        boolean done = field.requestFocus(direction, previouslyFocusedRect);
        if (done) see(false);
        return done;
    }

    @Override public void clearFocus() {
        leaves = true;
        super.clearFocus();
        field.clearFocus();
        field.keyboard(false);
        leaves = false;
    }

    public void setOnQueryTextListener(OnQueryTextListener listener) { this.listener = listener; }
    public void setOnCloseListener(OnCloseListener listener) { closing = listener; }
    public void setOnQueryTextFocusChangeListener(OnFocusChangeListener listener) { focusing = listener; }
    public void setOnSuggestionListener(OnSuggestionListener listener) { choosing = listener; }
    public void setOnSearchClickListener(OnClickListener listener) { searching = listener; }
    public CharSequence getQuery() { return field.getText(); }

    public void setQuery(CharSequence query, boolean submit) {
        field.setText(query);
        if (query != null) {
            field.setSelection(field.length());
            typed = query;
        }
        if (submit && !TextUtils.isEmpty(query)) submit();
    }

    public void setQueryHint(CharSequence hint) { this.hint = hint; showHint(); }

    public CharSequence getQueryHint() {
        if (hint != null) return hint;
        return searchable != null && searchable.getHintId() != 0 ? getContext().getText(searchable.getHintId()) : "Search…";
    }

    private void showHint() { field.setHint(getQueryHint()); }

    public void setIconifiedByDefault(boolean iconified) {
        if (closesByDefault == iconified) return;
        closesByDefault = iconified;
        see(iconified);
        showHint();
    }

    public boolean isIconfiedByDefault() { return closesByDefault; }
    public boolean isIconifiedByDefault() { return closesByDefault; }

    public void setIconified(boolean iconify) {
        if (iconify) closed();
        else opened();
    }

    public boolean isIconified() { return closed; }
    public void setSubmitButtonEnabled(boolean enabled) { submits = enabled; see(isIconified()); }
    public boolean isSubmitButtonEnabled() { return submits; }

    /** An arrow beside each suggestion puts it into the field. */
    public void setQueryRefinementEnabled(boolean enable) {
        refines = enable;
        if (suggestions != null) suggestions.notifyDataSetChanged();
    }

    public boolean isQueryRefinementEnabled() { return refines; }

    public void setSuggestionsAdapter(CursorAdapter adapter) {
        suggestions = adapter;
        field.setAdapter(adapter);
    }

    public CursorAdapter getSuggestionsAdapter() { return suggestions; }
    public void setMaxWidth(int maxpixels) { maxWidth = maxpixels; requestLayout(); }
    public int getMaxWidth() { return maxWidth; }

    // ---- What is seen

    private void see(boolean closed) {
        this.closed = closed;
        boolean words = !TextUtils.isEmpty(field.getText());
        open.setVisibility(closed ? VISIBLE : GONE);
        box.setVisibility(closed ? GONE : VISIBLE);
        sign.setVisibility(closesByDefault ? GONE : VISIBLE);
        close.setVisibility(words || closesByDefault && !inBar ? VISIBLE : GONE);
        go.setVisibility(submits && !closed && words ? VISIBLE : GONE);
        requestLayout();
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        if (isIconified()) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            return;
        }
        int mode = MeasureSpec.getMode(widthMeasureSpec), width = MeasureSpec.getSize(widthMeasureSpec), most = maxWidth > 0 ? maxWidth : Looks.dp(320);
        if (mode == MeasureSpec.UNSPECIFIED) width = most;
        else if (mode == MeasureSpec.AT_MOST || maxWidth > 0) width = Math.min(width, most);
        int high = MeasureSpec.getMode(heightMeasureSpec), height = Looks.dp(48);
        if (high == MeasureSpec.EXACTLY) height = MeasureSpec.getSize(heightMeasureSpec);
        else if (high == MeasureSpec.AT_MOST) height = Math.min(height, MeasureSpec.getSize(heightMeasureSpec));
        super.onMeasure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
    }

    @Override protected void onDetachedFromWindow() {
        field.dismissDropDown();
        super.onDetachedFromWindow();
    }

    // ---- What happens

    private void changed(CharSequence text) {
        typed = field.getText();
        see(isIconified());
        if (listener != null && !TextUtils.equals(text, old)) listener.onQueryTextChange(text.toString());
        old = text.toString();
    }

    private void submit() {
        CharSequence query = field.getText();
        if (query == null || TextUtils.getTrimmedLength(query) == 0) return;
        if (listener != null && listener.onQueryTextSubmit(query.toString())) return;
        if (searchable != null) launch(Intent.ACTION_SEARCH, null, null, query.toString());
        field.keyboard(false);
        field.dismissDropDown();
    }

    private void opened() {
        see(false);
        field.requestFocus();
        field.keyboard(true);
        if (searching != null) searching.onClick(this);
    }

    private void closed() {
        if (!TextUtils.isEmpty(field.getText())) {
            field.setText("");
            field.requestFocus();
            field.keyboard(true);
        } else if (closesByDefault && (closing == null || !closing.onClose())) {
            clearFocus();
            see(true);
        }
    }

    @Override public void onActionViewCollapsed() {
        setQuery("", false);
        clearFocus();
        see(true);
        field.setImeOptions(kept);
        inBar = false;
    }

    @Override public void onActionViewExpanded() {
        if (inBar) return;
        inBar = true;
        kept = field.getImeOptions();
        field.setImeOptions(kept | EditorInfo.IME_FLAG_NO_FULLSCREEN);
        field.setText("");
        setIconified(false);
    }

    private void chosen(int position) {
        if (choosing != null && choosing.onSuggestionClick(position)) return;
        Cursor cursor = suggestions == null ? null : suggestions.getCursor();
        if (searchable != null && cursor != null && cursor.moveToPosition(position)) {
            String action = text(cursor, SearchManager.SUGGEST_COLUMN_INTENT_ACTION), data = text(cursor, SearchManager.SUGGEST_COLUMN_INTENT_DATA);
            if (action == null) action = searchable.getSuggestIntentAction();
            if (data == null) data = searchable.getSuggestIntentData();
            String id = text(cursor, SearchManager.SUGGEST_COLUMN_INTENT_DATA_ID);
            if (data != null && id != null) data += "/" + Uri.encode(id);
            launch(action == null ? Intent.ACTION_SEARCH : action, data, text(cursor, SearchManager.SUGGEST_COLUMN_INTENT_EXTRA_DATA),
                text(cursor, SearchManager.SUGGEST_COLUMN_QUERY));
        }
        field.keyboard(false);
        field.dismissDropDown();
    }

    private void selected(int position) {
        if (choosing != null && choosing.onSuggestionSelect(position)) return;
        Cursor cursor = suggestions == null ? null : suggestions.getCursor();
        if (cursor == null) return;
        CharSequence query = cursor.moveToPosition(position) ? suggestions.convertToString(cursor) : null;
        write(query != null ? query : typed);
    }

    private void write(CharSequence query) {
        field.setText(query, false);
        field.setSelection(field.length());
    }

    private void launch(String action, String data, String more, String query) {
        Intent intent = new Intent(action);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (data != null) intent.setData(Uri.parse(data));
        intent.putExtra(SearchManager.USER_QUERY, typed);
        if (query != null) intent.putExtra("query", query);
        if (more != null) intent.putExtra(SearchManager.EXTRA_DATA_KEY, more);
        if (extra != null) intent.putExtra(SearchManager.APP_DATA, extra);
        intent.setComponent(searchable.getSearchActivity());
        try {
            getContext().startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Log.e("SearchView", "Nobody searches", e);
        }
    }

    static String text(Cursor cursor, String column) {
        int index = cursor.getColumnIndex(column);
        return index < 0 ? null : cursor.getString(index);
    }

    /** What the app's own provider suggests. */
    private final class Found extends ResourceCursorAdapter {
        private final SearchableInfo info;

        Found(Context context, SearchableInfo info) {
            super(context, android.R.layout.simple_list_item_2, null, true);
            this.info = info;
        }

        @Override public Cursor runQueryOnBackgroundThread(CharSequence constraint) {
            String query = constraint == null ? "" : constraint.toString();
            Uri.Builder uri = new Uri.Builder().scheme(ContentResolver.SCHEME_CONTENT).authority(info.getSuggestAuthority());
            if (info.getSuggestPath() != null) uri.appendEncodedPath(info.getSuggestPath());
            uri.appendPath(SearchManager.SUGGEST_URI_PATH_QUERY);
            String[] args = null;
            if (info.getSuggestSelection() != null) args = new String[] {query};
            else uri.appendPath(query);
            uri.appendQueryParameter(SearchManager.SUGGEST_PARAMETER_LIMIT, "50");
            try {
                return getContext().getContentResolver().query(uri.build(), null, info.getSuggestSelection(), args, null);
            } catch (RuntimeException e) {
                Log.w("SearchView", "No suggestions", e);
                return null;
            }
        }

        @Override public CharSequence convertToString(Cursor cursor) {
            if (cursor == null) return null;
            String query = text(cursor, SearchManager.SUGGEST_COLUMN_QUERY);
            if (query == null && info.shouldRewriteQueryFromData()) query = text(cursor, SearchManager.SUGGEST_COLUMN_INTENT_DATA);
            if (query == null && info.shouldRewriteQueryFromText()) query = text(cursor, SearchManager.SUGGEST_COLUMN_TEXT_1);
            return query;
        }

        @Override public void bindView(View view, Context context, Cursor cursor) {
            TextView first = view.findViewById(android.R.id.text1), second = view.findViewById(android.R.id.text2);
            first.setText(text(cursor, SearchManager.SUGGEST_COLUMN_TEXT_1));
            String more = text(cursor, SearchManager.SUGGEST_COLUMN_TEXT_2);
            second.setText(more);
            second.setVisibility(TextUtils.isEmpty(more) ? GONE : VISIBLE);
            Drawable icon = icon(context, text(cursor, SearchManager.SUGGEST_COLUMN_ICON_1)), fill = refines ? Looks.picture(context, "go") : null;
            first.setCompoundDrawablePadding(Looks.dp(12));
            first.setCompoundDrawablesWithIntrinsicBounds(icon, null, fill, null);
            String words = text(cursor, SearchManager.SUGGEST_COLUMN_TEXT_1);
            first.setOnTouchListener(fill == null ? null : (one, event) -> {
                if (event.getX() < one.getWidth() - Looks.dp(44)) return false;
                if (event.getAction() == android.view.MotionEvent.ACTION_UP) setQuery(words, false);
                return true;
            });
        }

        private Drawable icon(Context context, String name) {
            if (TextUtils.isEmpty(name) || name.equals("0")) return null;
            try {
                if (TextUtils.isDigitsOnly(name)) return context.getDrawable(Integer.parseInt(name));
                return Drawable.createFromStream(context.getContentResolver().openInputStream(Uri.parse(name)), null);
            } catch (Exception e) {
                return null;
            }
        }
    }

    static class SavedState extends BaseSavedState {
        boolean closed;

        SavedState(Parcelable superState) { super(superState); }

        private SavedState(Parcel in) {
            super(in);
            closed = in.readInt() != 0;
        }

        @Override public void writeToParcel(Parcel out, int flags) {
            super.writeToParcel(out, flags);
            out.writeInt(closed ? 1 : 0);
        }

        public static final Parcelable.Creator<SavedState> CREATOR = new Parcelable.Creator<SavedState>() {
            @Override public SavedState createFromParcel(Parcel in) { return new SavedState(in); }
            @Override public SavedState[] newArray(int size) { return new SavedState[size]; }
        };
    }

    @Override protected Parcelable onSaveInstanceState() {
        SavedState out = new SavedState(super.onSaveInstanceState());
        out.closed = isIconified();
        return out;
    }

    @Override protected void onRestoreInstanceState(Parcelable state) {
        SavedState saved = (SavedState) state;
        super.onRestoreInstanceState(saved.getSuperState());
        see(saved.closed);
        requestLayout();
    }

    @Override public CharSequence getAccessibilityClassName() { return "android.widget.SearchView"; }
}
