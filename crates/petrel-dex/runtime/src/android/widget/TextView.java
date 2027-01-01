// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.R.attr;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.content.res.TypedArray;
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.LocaleList;
import android.os.Parcel;
import android.os.Parcelable;
import android.text.BoringLayout;
import android.text.DynamicLayout;
import android.text.Editable;
import android.text.Highlights;
import android.text.InputFilter;
import android.text.InputType;
import android.text.Layout;
import android.text.PrecomputedText;
import android.text.Selection;
import android.text.SpanWatcher;
import android.text.Spannable;
import android.text.Spanned;
import android.text.StaticLayout;
import android.text.TextDirectionHeuristic;
import android.text.TextDirectionHeuristics;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.method.AllCapsTransformationMethod;
import android.text.method.ArrowKeyMovementMethod;
import android.text.method.DateKeyListener;
import android.text.method.DateTimeKeyListener;
import android.text.method.DialerKeyListener;
import android.text.method.DigitsKeyListener;
import android.text.method.KeyListener;
import android.text.method.LinkMovementMethod;
import android.text.method.MovementMethod;
import android.text.method.PasswordTransformationMethod;
import android.text.method.SingleLineTransformationMethod;
import android.text.method.TextKeyListener;
import android.text.method.TimeKeyListener;
import android.text.method.TransformationMethod;
import android.text.style.CharacterStyle;
import android.text.style.ParagraphStyle;
import android.text.style.URLSpan;
import android.text.style.UpdateAppearance;
import android.text.util.Linkify;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.ActionMode;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.inputmethod.CompletionInfo;
import android.view.inputmethod.CorrectionInfo;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InputConnection;
import java.util.ArrayList;
import java.util.Locale;

public class TextView extends View implements ViewTreeObserver.OnPreDrawListener {
    public static final int PROCESS_TEXT_REQUEST_CODE = 100, AUTO_SIZE_TEXT_TYPE_NONE = 0, AUTO_SIZE_TEXT_TYPE_UNIFORM = 1,
        FOCUSED_SEARCH_RESULT_INDEX_NONE = -1;
    public enum BufferType { NORMAL, SPANNABLE, EDITABLE }
    public interface OnEditorActionListener { boolean onEditorAction(TextView view, int action, KeyEvent event); }

    private static final int[] TEXT = {attr.textSize, attr.textColor, attr.textColorHint, attr.textColorLink, attr.textColorHighlight, attr.textStyle, attr.typeface, attr.fontFamily, attr.textAllCaps,
        attr.shadowColor, attr.shadowDx, attr.shadowDy, attr.shadowRadius, attr.letterSpacing, attr.elegantTextHeight, attr.textFontWeight};
    private static final int[] LOOK = {attr.textAppearance, attr.text, attr.hint, attr.gravity, attr.singleLine, attr.lines, attr.maxLines, attr.minLines, attr.ellipsize, attr.maxWidth, attr.minWidth,
        attr.maxHeight, attr.minHeight, attr.width, attr.height, attr.ems, attr.maxEms, attr.minEms, attr.lineSpacingExtra, attr.lineSpacingMultiplier, attr.includeFontPadding, attr.drawableLeft,
        attr.drawableTop, attr.drawableRight, attr.drawableBottom, attr.drawableStart, attr.drawableEnd, attr.drawablePadding, attr.inputType, attr.imeOptions, attr.password, attr.numeric, attr.digits,
        attr.phoneNumber, attr.capitalize, attr.editable, attr.autoLink, attr.linksClickable, attr.textIsSelectable, attr.selectAllOnFocus, attr.cursorVisible, attr.scrollHorizontally, attr.maxLength,
        attr.bufferType, attr.freezesText, attr.enabled, attr.textScaleX, attr.imeActionLabel, attr.imeActionId, attr.privateImeOptions, attr.textCursorDrawable, attr.drawableTint, attr.drawableTintMode,
        attr.autoSizeTextType, attr.autoSizeMinTextSize, attr.autoSizeMaxTextSize, attr.autoSizeStepGranularity, attr.autoSizePresetSizes, attr.justificationMode, attr.breakStrategy,
        attr.hyphenationFrequency, attr.firstBaselineToTopHeight, attr.lastBaselineToBottomHeight, attr.lineHeight, attr.marqueeRepeatLimit, attr.inputMethod, attr.textSelectHandle};
    private static final InputFilter[] NO_FILTERS = new InputFilter[0];
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT, MATCH = ViewGroup.LayoutParams.MATCH_PARENT, FREE = Integer.MAX_VALUE;

    /** The pictures around the text. */
    private static final class Sides {
        final Drawable[] all = new Drawable[4];
        int padding;
        ColorStateList tint;
        PorterDuff.Mode mode;
        boolean tinted, relative;

        int width(int i) { return all[i] == null ? 0 : all[i].getBounds().width(); }
        int height(int i) { return all[i] == null ? 0 : all[i].getBounds().height(); }
    }

    private CharSequence text = "", shown = "", hint, error;
    private BufferType type = BufferType.NORMAL;
    private final TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private Paint highlightPaint;
    private Layout layout, hintLayout;
    private ColorStateList colors = ColorStateList.valueOf(0xff000000), hints, links;
    private int color = 0xff000000, hintColor, highlight = 0x6633b5e5, gravity = Gravity.TOP | Gravity.START;
    private float times = 1, extra;
    private boolean pad = true, single, wide, freezes, linksClick = true, caps, userMoved;
    private int mostLines = FREE, leastLines, mostHeight = FREE, leastHeight, mostWidth = FREE, leastWidth, mostEms, leastEms;
    private TextUtils.TruncateAt dots;
    private Sides sides;
    private InputFilter[] filters = NO_FILTERS;
    private ArrayList<TextWatcher> listeners;
    private ChangeWatcher watcher;
    private Editable.Factory editables = Editable.Factory.getInstance();
    private Spannable.Factory spannables = Spannable.Factory.getInstance();
    private MovementMethod movement;
    private TransformationMethod transformation;
    private int autoLink, strategy, hyphens, justify, marquee = 3;
    private Editor editor;
    private boolean revealing;
    /** A size that fits into the view is looked for between these. */
    private int autoSize;
    private int[] sizes;
    private float stepSize, leastSize, mostSize;
    private Highlights highlights;

    public TextView(Context context) { this(context, null); }
    public TextView(Context context, AttributeSet attrs) { this(context, attrs, attr.textViewStyle); }
    public TextView(Context context, AttributeSet attrs, int style) { this(context, attrs, style, 0); }

    public TextView(Context context, AttributeSet attrs, int style, int otherwise) {
        super(context, attrs, style, otherwise);
        paint.density = getResources().getDisplayMetrics().density;
        paint.setTextSize(Math.round(14 * getResources().getDisplayMetrics().scaledDensity));
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, style, otherwise);
        int appearance = a.getResourceId(0, 0);
        if (appearance != 0) {
            TypedArray b = context.obtainStyledAttributes(appearance, TEXT);
            look(b);
            b.recycle();
        }
        TypedArray c = context.obtainStyledAttributes(attrs, TEXT, style, otherwise);
        look(c);
        c.recycle();
        boolean editable = getDefaultEditable(), password = a.getBoolean(30, false);
        movement = null;
        setIncludeFontPadding(a.getBoolean(20, true));
        if (a.hasValue(3)) setGravity(a.getInt(3, gravity));
        extra = a.getDimensionPixelSize(18, 0);
        times = a.getFloat(19, 1);
        mostWidth = a.getDimensionPixelSize(9, FREE);
        leastWidth = a.getDimensionPixelSize(10, 0);
        mostHeight = a.getDimensionPixelSize(11, FREE);
        leastHeight = a.getDimensionPixelSize(12, 0);
        if (a.hasValue(13)) leastWidth = mostWidth = a.getDimensionPixelSize(13, 0);
        if (a.hasValue(14)) leastHeight = mostHeight = a.getDimensionPixelSize(14, 0);
        if (a.hasValue(16)) setMaxEms(a.getInt(16, -1));
        if (a.hasValue(17)) setMinEms(a.getInt(17, -1));
        if (a.hasValue(15)) setEms(a.getInt(15, -1));
        if (a.hasValue(6)) setMaxLines(a.getInt(6, FREE));
        if (a.hasValue(7)) setMinLines(a.getInt(7, 0));
        if (a.hasValue(5)) setLines(a.getInt(5, 1));
        paint.setTextScaleX(a.getFloat(46, 1));
        wide = a.getBoolean(41, false);
        linksClick = a.getBoolean(37, true);
        autoLink = a.getInt(36, 0);
        freezes = a.getBoolean(44, false);
        strategy = a.getInt(59, 0);
        hyphens = a.getInt(60, 0);
        justify = a.getInt(58, 0);
        marquee = a.getInt(64, 3);
        int input = a.getInt(28, 0), numeric = a.getInt(31, 0);
        CharSequence digits = a.getText(32);
        BufferType buffer = BufferType.values()[Math.min(2, a.getInt(43, 0))];
        KeyListener keys = null;
        if (digits != null) {
            keys = DigitsKeyListener.getInstance(digits.toString());
            editor().inputType = input != 0 ? input : InputType.TYPE_CLASS_TEXT;
        } else if (input != 0) {
            setInputType(input, true);
            keys = editor().keys;
        } else if (a.getBoolean(33, false)) {
            keys = DialerKeyListener.getInstance();
            editor().inputType = InputType.TYPE_CLASS_PHONE;
        } else if (numeric != 0) {
            keys = DigitsKeyListener.getInstance(null, (numeric & 2) != 0, (numeric & 4) != 0);
            editor().inputType = keys.getInputType();
        } else if (a.getBoolean(35, editable) && (editable || a.hasValue(35)) || a.getInt(34, 0) != 0) {
            int capital = a.getInt(34, 0);
            keys = TextKeyListener.getInstance(false, capital == 1 ? TextKeyListener.Capitalize.SENTENCES : capital == 2 ? TextKeyListener.Capitalize.WORDS
                : capital == 3 ? TextKeyListener.Capitalize.CHARACTERS : TextKeyListener.Capitalize.NONE);
            editor().inputType = keys.getInputType();
        }
        if (keys != null) {
            editor().keys = keys;
            buffer = BufferType.EDITABLE;
            if (input == 0 && !a.getBoolean(4, false)) editor.inputType |= InputType.TYPE_TEXT_FLAG_MULTI_LINE;
            if (password) editor.inputType = editor.inputType & ~InputType.TYPE_MASK_VARIATION | InputType.TYPE_TEXT_VARIATION_PASSWORD;
            if (keys instanceof InputFilter) filters = new InputFilter[] {(InputFilter) keys};
        }
        if (a.hasValue(29)) setImeOptions(a.getInt(29, 0));
        if (a.hasValue(47) || a.hasValue(48)) setImeActionLabel(a.getText(47), a.getInt(48, 0));
        if (a.hasValue(49)) setPrivateImeOptions(a.getString(49));
        if (a.hasValue(39)) setSelectAllOnFocus(a.getBoolean(39, false));
        if (!a.getBoolean(40, true)) setCursorVisible(false);
        if (a.hasValue(50)) setTextCursorDrawable(a.getDrawable(50));
        if (a.hasValue(51) || a.hasValue(52)) {
            sides();
            sides.tint = a.getColorStateList(51);
            if (a.hasValue(52)) sides.mode = Drawable.parseTintMode(a.getInt(52, -1), null);
            sides.tinted = true;
        }
        Drawable left = a.getDrawable(21), right = a.getDrawable(23), start = a.getDrawable(25), end = a.getDrawable(26), top = a.getDrawable(22), bottom = a.getDrawable(24);
        if (left != null || right != null || start != null || end != null || top != null || bottom != null)
            setCompoundDrawablesWithIntrinsicBounds(start != null ? start : left, top, end != null ? end : right, bottom);
        setCompoundDrawablePadding(a.getDimensionPixelSize(27, 0));
        int where = a.getInt(8, 0);
        if (where > 0) dots = where == 1 ? TextUtils.TruncateAt.START : where == 2 ? TextUtils.TruncateAt.MIDDLE : where == 3 ? TextUtils.TruncateAt.END : TextUtils.TruncateAt.MARQUEE;
        boolean multi = editor != null && (editor.inputType & (InputType.TYPE_MASK_CLASS | InputType.TYPE_TEXT_FLAG_MULTI_LINE)) == (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        boolean one = a.getBoolean(4, keys != null && input != 0 && !multi);
        boolean secret = editor != null && editor.keys != null && isPassword(editor.inputType);
        if (one) line(true, !secret && transformation == null, !a.hasValue(6) && !a.hasValue(5));
        if (secret) transformation = PasswordTransformationMethod.getInstance();
        if (caps && transformation == null) transformation = new AllCapsTransformationMethod(context);
        if (a.getBoolean(38, false)) setTextIsSelectable(true);
        if (a.hasValue(42)) {
            InputFilter[] more = java.util.Arrays.copyOf(filters, filters.length + 1);
            more[filters.length] = new InputFilter.LengthFilter(a.getInt(42, 0));
            filters = more;
        }
        if (a.hasValue(53) && a.getInt(53, 0) == 1) {
            float unit = getResources().getDisplayMetrics().scaledDensity;
            autoSize = 1;
            leastSize = a.getDimension(54, 12 * unit);
            mostSize = a.getDimension(55, 112 * unit);
            stepSize = a.getDimension(56, getResources().getDisplayMetrics().density);
            int list = a.getResourceId(57, 0);
            if (list != 0) {
                TypedArray some = getResources().obtainTypedArray(list);
                int[] found = new int[some.length()];
                for (int i = 0; i < found.length; i++) found[i] = some.getDimensionPixelSize(i, 0);
                some.recycle();
                java.util.Arrays.sort(found);
                sizes = found;
            }
        }
        if (getDefaultMovementMethod() != null && keys != null) movement = getDefaultMovementMethod();
        else if (keys != null) movement = ArrowKeyMovementMethod.getInstance();
        CharSequence what = a.getText(1);
        hint = a.getText(2);
        setText(what == null ? "" : what, buffer);
        if (!a.getBoolean(45, true)) setEnabled(false);
        if (movement != null || keys != null) petrelFocusable(attrs, style, otherwise);
        if (a.hasValue(61)) setFirstBaselineToTopHeight(a.getDimensionPixelSize(61, 0));
        if (a.hasValue(62)) setLastBaselineToBottomHeight(a.getDimensionPixelSize(62, 0));
        if (a.hasValue(63)) setLineHeight(a.getDimensionPixelSize(63, 0));
        a.recycle();
        paint.linkColor = links == null ? color : links.getDefaultColor();
    }

    /** What can be written into can be touched and has the focus, unless the layout says no. */
    private void petrelFocusable(AttributeSet attrs, int style, int otherwise) {
        TypedArray a = getContext().obtainStyledAttributes(attrs, new int[] {attr.focusable, attr.clickable, attr.longClickable, attr.focusableInTouchMode}, style, otherwise);
        boolean on = a.getBoolean(0, true);
        setFocusable(on);
        setFocusableInTouchMode(a.getBoolean(3, on));
        setClickable(a.getBoolean(1, true));
        setLongClickable(a.getBoolean(2, true));
        a.recycle();
    }

    private void look(TypedArray a) {
        if (a.hasValue(0)) paint.setTextSize(a.getDimensionPixelSize(0, Math.round(paint.getTextSize())));
        if (a.getColorStateList(1) != null) setTextColor(a.getColorStateList(1));
        if (a.getColorStateList(2) != null) setHintTextColor(a.getColorStateList(2));
        if (a.getColorStateList(3) != null) setLinkTextColor(a.getColorStateList(3));
        if (a.hasValue(4)) highlight = a.getColor(4, highlight);
        if (a.hasValue(5) || a.hasValue(6) || a.hasValue(7) || a.hasValue(15)) {
            int style = a.getInt(5, getTypefaceStyle()), kind = a.getInt(6, -1);
            Typeface face = a.hasValue(7) ? a.getFont(7) : null;
            if (face == null && a.hasValue(7)) face = Typeface.create(a.getString(7), style);
            if (face == null) face = kind == 1 ? Typeface.SANS_SERIF : kind == 2 ? Typeface.SERIF : kind == 3 ? Typeface.MONOSPACE : paint.getTypeface();
            if (a.getInt(15, 400) >= 600) style |= Typeface.BOLD;
            setTypeface(face, style);
        }
        if (a.hasValue(8)) caps = a.getBoolean(8, false);
        if (a.hasValue(9)) paint.setShadowLayer(a.getFloat(12, 0), a.getFloat(10, 0), a.getFloat(11, 0), a.getColor(9, 0));
        if (a.hasValue(13)) paint.setLetterSpacing(a.getFloat(13, 0));
    }

    private Editor editor() {
        if (editor == null) editor = new Editor(this);
        return editor;
    }

    protected boolean getDefaultEditable() { return false; }
    protected MovementMethod getDefaultMovementMethod() { return null; }

    // ---- The text

    public CharSequence getText() { return text; }
    public int length() { return text.length(); }
    public Editable getEditableText() { return text instanceof Editable ? (Editable) text : null; }
    public CharSequence petrelShown() { return shown; }
    public final void setText(CharSequence text) { setText(text, type); }
    public final void setTextKeepState(CharSequence text) { setTextKeepState(text, type); }
    public final void setText(int id) { setText(getContext().getResources().getText(id)); }
    public final void setText(int id, BufferType type) { setText(getContext().getResources().getText(id), type); }
    public final void setText(char[] chars, int start, int count) { setText(new String(chars, start, count)); }

    public final void setTextKeepState(CharSequence text, BufferType type) {
        int start = getSelectionStart(), end = getSelectionEnd();
        setText(text, type);
        if ((start >= 0 || end >= 0) && this.text instanceof Spannable) Selection.setSelection((Spannable) this.text, Math.max(0, Math.min(start, length())), Math.max(0, Math.min(end, length())));
    }

    public void setText(CharSequence now, BufferType type) {
        if (now == null) now = "";
        for (InputFilter filter : filters) {
            CharSequence out = filter.filter(now, 0, now.length(), EMPTY, 0, 0);
            if (out != null) now = out;
        }
        CharSequence old = text;
        int before = old.length();
        before(old, 0, before, now.length());
        boolean editable = type == BufferType.EDITABLE || editor != null && editor.keys != null;
        if (editable) {
            editor();
            Editable made = editables.newEditable(now);
            made.setFilters(filters);
            now = made;
        } else if (type == BufferType.SPANNABLE || movement != null) {
            now = spannables.newSpannable(now);
        } else {
            now = TextUtils.stringOrSpannedString(now);
        }
        if (autoLink != 0) {
            Spannable linked = editable || now instanceof Spannable ? (Spannable) now : spannables.newSpannable(now);
            if (Linkify.addLinks(linked, autoLink)) {
                now = linked;
                type = type == BufferType.EDITABLE ? type : BufferType.SPANNABLE;
                if (linksClick && movement == null) {
                    movement = LinkMovementMethod.getInstance();
                    petrelFocusable(null, 0, 0);
                }
            }
        }
        this.type = type;
        if (old instanceof Spannable && watcher != null) ((Spannable) old).removeSpan(watcher);
        text = now;
        shown = transformation == null ? now : transformation.getTransformation(now, this);
        int length = now.length();
        if (now instanceof Spannable) {
            Spannable spans = (Spannable) now;
            for (ChangeWatcher one : spans.getSpans(0, length, ChangeWatcher.class)) spans.removeSpan(one);
            if (watcher == null) watcher = new ChangeWatcher();
            spans.setSpan(watcher, 0, length, Spanned.SPAN_INCLUSIVE_INCLUSIVE | 100 << Spanned.SPAN_PRIORITY_SHIFT);
            if (editor != null && editor.keys != null) spans.setSpan(editor.keys, 0, length, Spanned.SPAN_INCLUSIVE_INCLUSIVE);
            if (transformation != null) spans.setSpan(transformation, 0, length, Spanned.SPAN_INCLUSIVE_INCLUSIVE);
            if (movement != null) {
                movement.initialize(this, spans);
                if (editor != null) editor.chosen = false;
            }
        }
        if (layout != null) relayout();
        changed(now, 0, before, length);
        onTextChanged(now, 0, before, length);
        if (listeners != null && now instanceof Editable) after((Editable) now);
        else if (listeners != null) {
            Editable copy = editables.newEditable(now);
            after(copy);
        }
        if (editor != null) editor.replaced();
    }

    static final int ID_SELECT_ALL = android.R.id.selectAll, ID_CUT = android.R.id.cut, ID_COPY = android.R.id.copy, ID_PASTE = android.R.id.paste, ID_PASTE_AS_PLAIN = android.R.id.pasteAsPlainText;
    private static final Spanned EMPTY = new android.text.SpannedString("");

    public Runnable setTextAsync(CharSequence text) { return () -> setText(text); }
    public final void append(CharSequence text) { append(text, 0, text.length()); }

    public void append(CharSequence more, int start, int end) {
        if (!(text instanceof Editable)) setText(text, BufferType.EDITABLE);
        ((Editable) text).append(more, start, end);
        if (autoLink != 0 && Linkify.addLinks((Spannable) text, autoLink) && linksClick && movement == null) setMovementMethod(LinkMovementMethod.getInstance());
    }

    public final void setEditableFactory(Editable.Factory factory) { editables = factory; setText(text); }
    public final void setSpannableFactory(Spannable.Factory factory) { spannables = factory; setText(text); }
    public final void setHint(int id) { setHint(getContext().getResources().getText(id)); }
    public CharSequence getHint() { return hint; }

    public final void setHint(CharSequence hint) {
        this.hint = TextUtils.stringOrSpannedString(hint);
        if (layout != null) relayout();
        if (text.length() == 0) invalidate();
    }

    public void addTextChangedListener(TextWatcher one) {
        if (listeners == null) listeners = new ArrayList<>(1);
        listeners.add(one);
    }

    public void removeTextChangedListener(TextWatcher one) { if (listeners != null) listeners.remove(one); }

    private void before(CharSequence text, int start, int before, int after) {
        if (listeners != null) for (Object one : listeners.toArray()) ((TextWatcher) one).beforeTextChanged(text, start, before, after);
    }

    private void changed(CharSequence text, int start, int before, int after) {
        if (listeners != null) for (Object one : listeners.toArray()) ((TextWatcher) one).onTextChanged(text, start, before, after);
    }

    private void after(Editable text) { if (listeners != null) for (Object one : listeners.toArray()) ((TextWatcher) one).afterTextChanged(text); }
    protected void onTextChanged(CharSequence text, int start, int before, int after) {}
    protected void onSelectionChanged(int start, int end) {}

    /** Hears what happens to a text that can be changed. */
    private final class ChangeWatcher implements TextWatcher, SpanWatcher {
        public void beforeTextChanged(CharSequence text, int start, int before, int after) { before(text, start, before, after); }

        public void onTextChanged(CharSequence text, int start, int before, int after) {
            if (editor == null || editor.depth == 0) edited();
            else editor.dirty = true;
            changed(text, start, before, after);
            TextView.this.onTextChanged(text, start, before, after);
        }

        public void afterTextChanged(Editable text) { after(text); }

        private void span(Spanned text, Object what, int start, int end, int now) {
            if (what == Selection.SELECTION_END || what == Selection.SELECTION_START) {
                if (editor != null) editor.moved();
                if (isFocused() || what == Selection.SELECTION_END) reveal();
                invalidate();
                if (what == Selection.SELECTION_END && (text.getSpanFlags(what) & Spanned.SPAN_INTERMEDIATE) == 0 || what == Selection.SELECTION_START && (text.getSpanFlags(what) & Spanned.SPAN_INTERMEDIATE) == 0)
                    onSelectionChanged(Selection.getSelectionStart(text), Selection.getSelectionEnd(text));
                return;
            }
            if (what instanceof UpdateAppearance || what instanceof ParagraphStyle || what instanceof CharacterStyle) {
                if (layout instanceof DynamicLayout) edited();
                else if (layout != null) relayout();
                invalidate();
            }
        }

        public void onSpanAdded(Spannable text, Object what, int start, int end) { span(text, what, -1, -1, start); }
        public void onSpanRemoved(Spannable text, Object what, int start, int end) { span(text, what, start, end, -1); }
        public void onSpanChanged(Spannable text, Object what, int start, int end, int start2, int end2) { span(text, what, start, end, start2); }
    }

    /** The text was changed in its place. */
    void edited() {
        if (layout != null) {
            if (wide || !(layout instanceof DynamicLayout)) {
                relayout();
            } else {
                ViewGroup.LayoutParams lp = getLayoutParams();
                if (lp != null && lp.width == WRAP || desiredHeight() != getMeasuredHeight() && (lp == null || lp.height == WRAP || lp.height == MATCH)) requestLayout();
            }
        }
        invalidate();
        reveal();
    }

    public void setFilters(InputFilter[] filters) {
        if (filters == null) throw new IllegalArgumentException();
        this.filters = filters;
        if (text instanceof Editable) ((Editable) text).setFilters(filters);
    }

    public InputFilter[] getFilters() { return filters; }
    public void setFreezesText(boolean on) { freezes = on; }
    public boolean getFreezesText() { return freezes; }

    // ---- How it is written

    public TextPaint getPaint() { return paint; }
    public int getPaintFlags() { return paint.getFlags(); }
    public void setPaintFlags(int flags) { if (paint.getFlags() == flags) return; paint.setFlags(flags); fresh(); }
    /** The letters are of another size or shape. */
    private void fresh() { if (layout != null) { drop(); requestLayout(); invalidate(); } }
    private void drop() { layout = hintLayout = null; }

    public float getTextSize() { return paint.getTextSize(); }
    public float getScaledTextSize() { return paint.getTextSize() / paint.density; }
    public int getTextSizeUnit() { return TypedValue.COMPLEX_UNIT_SP; }
    public void setTextSize(float size) { setTextSize(TypedValue.COMPLEX_UNIT_SP, size); }
    public void setTextSize(int unit, float size) { if (autoSize == 0) size(TypedValue.applyDimension(unit, size, getResources().getDisplayMetrics())); }

    private void size(float pixels) {
        if (pixels == paint.getTextSize()) return;
        paint.setTextSize(pixels);
        fresh();
    }

    public float getTextScaleX() { return paint.getTextScaleX(); }
    public void setTextScaleX(float scale) { if (paint.getTextScaleX() != scale) { paint.setTextScaleX(scale); fresh(); } }
    public Typeface getTypeface() { return paint.getTypeface(); }
    public int getTypefaceStyle() { return paint.getTypeface() == null ? 0 : paint.getTypeface().getStyle(); }
    public void setTypeface(Typeface face) { if (paint.getTypeface() != face) { paint.setTypeface(face); fresh(); } }

    public void setTypeface(Typeface face, int style) {
        if (style <= 0) {
            paint.setFakeBoldText(false);
            paint.setTextSkewX(0);
            setTypeface(face);
            return;
        }
        face = face == null ? Typeface.defaultFromStyle(style) : Typeface.create(face, style);
        int missing = style & ~(face == null ? 0 : face.getStyle());
        paint.setFakeBoldText((missing & Typeface.BOLD) != 0);
        paint.setTextSkewX((missing & Typeface.ITALIC) != 0 ? -0.25f : 0);
        setTypeface(face);
    }

    public void setTextAppearance(int id) { setTextAppearance(getContext(), id); }

    public void setTextAppearance(Context context, int id) {
        TypedArray a = context.obtainStyledAttributes(id, TEXT);
        boolean was = caps;
        look(a);
        a.recycle();
        if (caps != was) setAllCaps(caps);
        fresh();
    }

    public Locale getTextLocale() { return paint.getTextLocale(); }
    public LocaleList getTextLocales() { return paint.getTextLocales(); }
    public void setTextLocale(Locale locale) { paint.setTextLocale(locale); }
    public void setTextLocales(LocaleList all) { paint.setTextLocales(all); }
    public float getLetterSpacing() { return paint.getLetterSpacing(); }
    public void setLetterSpacing(float space) { if (paint.getLetterSpacing() != space) { paint.setLetterSpacing(space); fresh(); } }
    public String getFontFeatureSettings() { return paint.getFontFeatureSettings(); }
    public void setFontFeatureSettings(String settings) { paint.setFontFeatureSettings(settings); }
    public String getFontVariationSettings() { return paint.getFontVariationSettings(); }
    public boolean setFontVariationSettings(String settings) { return paint.setFontVariationSettings(settings); }
    public void setElegantTextHeight(boolean on) {}
    public boolean isElegantTextHeight() { return false; }
    public void setFallbackLineSpacing(boolean on) {}
    public boolean isFallbackLineSpacing() { return true; }
    public void setBreakStrategy(int strategy) { this.strategy = strategy; fresh(); }
    public int getBreakStrategy() { return strategy; }
    public void setHyphenationFrequency(int frequency) { hyphens = frequency; fresh(); }
    public int getHyphenationFrequency() { return hyphens; }
    public void setJustificationMode(int mode) { justify = mode; fresh(); }
    public int getJustificationMode() { return justify; }
    public void setLineBreakStyle(int style) {}
    public void setLineBreakWordStyle(int style) {}
    public int getLineBreakStyle() { return 0; }
    public int getLineBreakWordStyle() { return 0; }

    public PrecomputedText.Params getTextMetricsParams() {
        return new PrecomputedText.Params.Builder(new TextPaint(paint)).setTextDirection(getTextDirectionHeuristic()).setBreakStrategy(strategy).setHyphenationFrequency(hyphens).build();
    }

    public void setTextMetricsParams(PrecomputedText.Params params) {
        paint.set(params.getTextPaint());
        strategy = params.getBreakStrategy();
        hyphens = params.getHyphenationFrequency();
        fresh();
    }

    public TextDirectionHeuristic getTextDirectionHeuristic() {
        switch (getTextDirection()) {
            case TEXT_DIRECTION_ANY_RTL: return TextDirectionHeuristics.ANYRTL_LTR;
            case TEXT_DIRECTION_LTR: return TextDirectionHeuristics.LTR;
            case TEXT_DIRECTION_RTL: return TextDirectionHeuristics.RTL;
            case TEXT_DIRECTION_LOCALE: return TextDirectionHeuristics.LOCALE;
            case TEXT_DIRECTION_FIRST_STRONG_RTL: return TextDirectionHeuristics.FIRSTSTRONG_RTL;
        }
        return TextDirectionHeuristics.FIRSTSTRONG_LTR;
    }

    public void setTextColor(int color) { setTextColor(ColorStateList.valueOf(color)); }

    public void setTextColor(ColorStateList colors) {
        if (colors == null) throw new NullPointerException();
        this.colors = colors;
        recolor();
    }

    public final ColorStateList getTextColors() { return colors; }
    public final int getCurrentTextColor() { return color; }
    public final void setHintTextColor(int color) { setHintTextColor(ColorStateList.valueOf(color)); }
    public final void setHintTextColor(ColorStateList colors) { hints = colors; recolor(); }
    public final ColorStateList getHintTextColors() { return hints; }
    public final int getCurrentHintTextColor() { return hints == null ? color : hintColor; }
    public final void setLinkTextColor(int color) { setLinkTextColor(ColorStateList.valueOf(color)); }
    public final void setLinkTextColor(ColorStateList colors) { links = colors; recolor(); }
    public final ColorStateList getLinkTextColors() { return links; }

    private void recolor() {
        int[] state = getDrawableState();
        int now = colors.getColorForState(state, colors.getDefaultColor());
        boolean again = now != color;
        color = now;
        if (links != null) {
            now = links.getColorForState(state, links.getDefaultColor());
            again |= now != paint.linkColor;
            paint.linkColor = now;
        }
        if (hints != null) {
            now = hints.getColorForState(state, hints.getDefaultColor());
            again |= now != hintColor && text.length() == 0;
            hintColor = now;
        }
        if (again) invalidate();
    }

    public void setHighlightColor(int color) { if (highlight != color) { highlight = color; invalidate(); } }
    public int getHighlightColor() { return highlight; }
    public void setHighlights(Highlights one) { highlights = one; invalidate(); }
    public Highlights getHighlights() { return highlights; }

    private float shadowRadius, shadowX, shadowY;
    private int shadow;

    public void setShadowLayer(float radius, float dx, float dy, int color) {
        paint.setShadowLayer(radius, dx, dy, color);
        shadowRadius = radius;
        shadowX = dx;
        shadowY = dy;
        shadow = color;
        invalidate();
    }

    public float getShadowRadius() { return shadowRadius; }
    public float getShadowDx() { return shadowX; }
    public float getShadowDy() { return shadowY; }
    public int getShadowColor() { return shadow; }

    protected void drawableStateChanged() {
        super.drawableStateChanged();
        if (colors.isStateful() || hints != null && hints.isStateful() || links != null && links.isStateful()) recolor();
        if (sides != null) {
            int[] state = getDrawableState();
            for (Drawable one : sides.all) if (one != null && one.isStateful() && one.setState(state)) invalidate();
        }
    }

    public void drawableHotspotChanged(float x, float y) { super.drawableHotspotChanged(x, y); }

    protected int[] onCreateDrawableState(int space) {
        if (!single) return mergeDrawableStates(super.onCreateDrawableState(space + 1), MANY);
        return super.onCreateDrawableState(space);
    }

    private static final int[] MANY = {attr.state_multiline};

    // ---- Links, keys, and how it is shown

    public final void setAutoLinkMask(int mask) { autoLink = mask; }
    public final int getAutoLinkMask() { return autoLink; }
    public final void setLinksClickable(boolean on) { linksClick = on; }
    public final boolean getLinksClickable() { return linksClick; }
    public URLSpan[] getUrls() { return text instanceof Spanned ? ((Spanned) text).getSpans(0, text.length(), URLSpan.class) : new URLSpan[0]; }
    public final MovementMethod getMovementMethod() { return movement; }

    public final void setMovementMethod(MovementMethod one) {
        if (movement == one) return;
        movement = one;
        if (one != null && !(text instanceof Spannable)) setText(text);
        boolean on = one != null || editor != null && editor.keys != null;
        setFocusable(on);
        setFocusableInTouchMode(on);
        setClickable(on);
        setLongClickable(on);
    }

    public final TransformationMethod getTransformationMethod() { return transformation; }

    public final void setTransformationMethod(TransformationMethod one) {
        if (one == transformation) return;
        if (transformation != null && text instanceof Spannable) ((Spannable) text).removeSpan(transformation);
        transformation = one;
        int start = getSelectionStart(), end = getSelectionEnd();
        shown = one == null ? text : one.getTransformation(text, this);
        if (one != null && text instanceof Spannable) ((Spannable) text).setSpan(one, 0, text.length(), Spanned.SPAN_INCLUSIVE_INCLUSIVE);
        if (layout != null) {
            drop();
            relayoutFresh();
        }
        if (start >= 0 && text instanceof Spannable) Selection.setSelection((Spannable) text, start, end);
    }

    public final KeyListener getKeyListener() { return editor == null ? null : editor.keys; }

    public void setKeyListener(KeyListener keys) {
        listen(keys);
        if (keys != null) editor().inputType = keys.getInputType();
        else if (editor != null) editor.inputType = 0;
        restart();
    }

    private void listen(KeyListener keys) {
        if (keys == null && editor == null) return;
        KeyListener old = editor().keys;
        editor.keys = keys;
        if (old instanceof InputFilter || keys instanceof InputFilter) {
            ArrayList<InputFilter> all = new ArrayList<>(java.util.Arrays.asList(filters));
            if (old instanceof InputFilter) all.remove(old);
            if (keys instanceof InputFilter) all.add((InputFilter) keys);
            setFilters(all.toArray(NO_FILTERS));
        }
        if (keys != null && !(text instanceof Editable)) setText(text);
        boolean on = keys != null || movement != null;
        if (keys != null && movement == null) {
            movement = ArrowKeyMovementMethod.getInstance();
            if (text instanceof Spannable) movement.initialize(this, (Spannable) text);
        }
        setFocusable(on);
        setFocusableInTouchMode(on);
        setClickable(on);
        setLongClickable(on);
    }

    private void restart() { if (isFocused()) petrel.Keyboard.restart(this); }

    private static boolean isPassword(int input) {
        int kind = input & (InputType.TYPE_MASK_CLASS | InputType.TYPE_MASK_VARIATION);
        return kind == (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD) || kind == (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD)
            || kind == (InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
    }

    private static boolean isVisiblePassword(int input) {
        return (input & (InputType.TYPE_MASK_CLASS | InputType.TYPE_MASK_VARIATION)) == (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
    }

    public boolean isAnyPasswordInputType() { int input = getInputType(); return isPassword(input) || isVisiblePassword(input); }
    boolean hasPasswordTransformationMethod() { return transformation instanceof PasswordTransformationMethod; }
    public int getInputType() { return editor == null ? 0 : editor.inputType; }
    public void setRawInputType(int input) { if (input != 0 || editor != null) editor().inputType = input; }

    public void setInputType(int input) {
        boolean secret = isPassword(getInputType()), visible = isVisiblePassword(getInputType());
        setInputType(input, false);
        if (isPassword(input)) {
            setTransformationMethod(PasswordTransformationMethod.getInstance());
            setTypeface(null, 0);
        } else if (isVisiblePassword(input)) {
            if (transformation instanceof PasswordTransformationMethod) setTransformationMethod(null);
            setTypeface(Typeface.MONOSPACE, 0);
        } else if (secret || visible) {
            setTypeface(null, 0);
            if (transformation instanceof PasswordTransformationMethod) setTransformationMethod(null);
        }
        boolean one = (input & (InputType.TYPE_MASK_CLASS | InputType.TYPE_TEXT_FLAG_MULTI_LINE)) != (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        if (single != one || secret && !isPassword(input)) line(one, !isPassword(input), true);
        restart();
    }

    private void setInputType(int input, boolean only) {
        int kind = input & InputType.TYPE_MASK_CLASS;
        KeyListener keys;
        if (kind == InputType.TYPE_CLASS_TEXT) {
            keys = TextKeyListener.getInstance((input & InputType.TYPE_TEXT_FLAG_AUTO_CORRECT) != 0, (input & InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS) != 0 ? TextKeyListener.Capitalize.CHARACTERS
                : (input & InputType.TYPE_TEXT_FLAG_CAP_WORDS) != 0 ? TextKeyListener.Capitalize.WORDS
                : (input & InputType.TYPE_TEXT_FLAG_CAP_SENTENCES) != 0 ? TextKeyListener.Capitalize.SENTENCES : TextKeyListener.Capitalize.NONE);
        } else if (kind == InputType.TYPE_CLASS_NUMBER) {
            keys = DigitsKeyListener.getInstance(null, (input & InputType.TYPE_NUMBER_FLAG_SIGNED) != 0, (input & InputType.TYPE_NUMBER_FLAG_DECIMAL) != 0);
        } else if (kind == InputType.TYPE_CLASS_DATETIME) {
            int what = input & InputType.TYPE_MASK_VARIATION;
            keys = what == InputType.TYPE_DATETIME_VARIATION_DATE ? DateKeyListener.getInstance() : what == InputType.TYPE_DATETIME_VARIATION_TIME ? TimeKeyListener.getInstance() : DateTimeKeyListener.getInstance();
        } else if (kind == InputType.TYPE_CLASS_PHONE) {
            keys = DialerKeyListener.getInstance();
        } else {
            // Nothing can be typed, as far as we know. What it says stays true for the keyboard.
            keys = input == 0 ? null : TextKeyListener.getInstance();
        }
        setRawInputType(input);
        if (only) editor().keys = keys;
        else listen(keys);
    }

    public void setImeOptions(int options) { editor().imeOptions = options; }
    public int getImeOptions() { return editor == null ? 0 : editor.imeOptions; }
    public void setImeActionLabel(CharSequence label, int action) { editor().actionLabel = label; editor.actionId = action; }
    public CharSequence getImeActionLabel() { return editor == null ? null : editor.actionLabel; }
    public int getImeActionId() { return editor == null ? 0 : editor.actionId; }
    public void setPrivateImeOptions(String options) { editor().privateOptions = options; }
    public String getPrivateImeOptions() { return editor == null ? null : editor.privateOptions; }
    public void setInputExtras(int xml) {}
    public Bundle getInputExtras(boolean create) { if (create && editor().extras == null) editor.extras = new Bundle(); return editor == null ? null : editor.extras; }
    public void setImeHintLocales(LocaleList all) { editor().hintLocales = all; }
    public LocaleList getImeHintLocales() { return editor == null ? null : editor.hintLocales; }
    public void setOnEditorActionListener(OnEditorActionListener one) { editor().listener = one; }
    public final void setShowSoftInputOnFocus(boolean on) { editor().showsKeyboard = on; }
    public final boolean getShowSoftInputOnFocus() { return editor == null || editor.showsKeyboard; }
    public void setImeConsumesInput(boolean on) {}
    public void setAutoHandwritingEnabled(boolean on) {}

    public void onEditorAction(int action) {
        if (editor != null && editor.listener != null && editor.listener.onEditorAction(this, action, null)) return;
        if (action == EditorInfo.IME_ACTION_NEXT || action == EditorInfo.IME_ACTION_PREVIOUS) {
            View to = focusSearch(action == EditorInfo.IME_ACTION_NEXT ? FOCUS_FORWARD : FOCUS_BACKWARD);
            if (to != null) to.requestFocus(action == EditorInfo.IME_ACTION_NEXT ? FOCUS_FORWARD : FOCUS_BACKWARD);
        } else if (action == EditorInfo.IME_ACTION_DONE) {
            petrel.Keyboard.hide();
        } else {
            long now = android.os.SystemClock.uptimeMillis();
            dispatchKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER, 0));
            dispatchKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER, 0));
        }
    }

    public void setSingleLine() { setSingleLine(true); }

    public void setSingleLine(boolean on) {
        if (editor != null && (editor.inputType & InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_TEXT) {
            if (on) editor.inputType &= ~InputType.TYPE_TEXT_FLAG_MULTI_LINE;
            else editor.inputType |= InputType.TYPE_TEXT_FLAG_MULTI_LINE;
        }
        line(on, true, true);
    }

    private void line(boolean on, boolean transforms, boolean lines) {
        single = on;
        wide = on;
        if (lines) {
            if (on) setLines(1);
            else setMaxLines(FREE);
        }
        if (!on && leastLines == 1) leastLines = 0;
        if (transforms && !(caps && transformation instanceof AllCapsTransformationMethod)) setTransformationMethod(on ? SingleLineTransformationMethod.getInstance() : null);
    }

    public boolean isSingleLine() { return single; }
    public void setHorizontallyScrolling(boolean on) { if (wide != on) { wide = on; fresh(); } }
    public final boolean isHorizontallyScrollable() { return wide; }
    public boolean getHorizontallyScrolling() { return wide; }

    public void setAllCaps(boolean on) {
        caps = on;
        if (on) setTransformationMethod(new AllCapsTransformationMethod(getContext()));
        else if (transformation instanceof AllCapsTransformationMethod) setTransformationMethod(single ? SingleLineTransformationMethod.getInstance() : null);
    }

    public boolean isAllCaps() { return caps; }
    public void setEllipsize(TextUtils.TruncateAt where) { if (dots != where) { dots = where; fresh(); } }
    public TextUtils.TruncateAt getEllipsize() { return dots; }
    public void setMarqueeRepeatLimit(int times) { marquee = times; }
    public int getMarqueeRepeatLimit() { return marquee; }
    public void setSelectAllOnFocus(boolean on) { editor().selectsAll = on; if (on && !(text instanceof Spannable)) setText(text, BufferType.SPANNABLE); }
    public void setCursorVisible(boolean on) { editor().cursor = on; invalidate(); }
    public boolean isCursorVisible() { return editor == null || editor.cursor; }
    public void setTextCursorDrawable(Drawable one) { editor().cursorPicture = one; }
    public void setTextCursorDrawable(int id) { setTextCursorDrawable(id == 0 ? null : getContext().getDrawable(id)); }
    public Drawable getTextCursorDrawable() { return editor == null ? null : editor.cursorPicture; }
    public void setTextSelectHandle(Drawable one) {}
    public void setTextSelectHandle(int id) {}
    public Drawable getTextSelectHandle() { return null; }
    public void setTextSelectHandleLeft(Drawable one) {}
    public void setTextSelectHandleLeft(int id) {}
    public Drawable getTextSelectHandleLeft() { return null; }
    public void setTextSelectHandleRight(Drawable one) {}
    public void setTextSelectHandleRight(int id) {}
    public Drawable getTextSelectHandleRight() { return null; }
    public CharSequence getError() { return error; }
    public void setError(CharSequence text) { setError(text, null); }

    /** What is wrong with the text, written over it until it is changed. */
    public void setError(CharSequence text, Drawable icon) {
        error = TextUtils.stringOrSpannedString(text);
        if (error == null && editor == null) return;
        editor().error(error);
        invalidate();
    }

    public boolean isTextSelectable() { return editor != null && editor.selectable; }

    public void setTextIsSelectable(boolean on) {
        if (!on && editor == null || editor().selectable == on) return;
        editor.selectable = on;
        setFocusableInTouchMode(on);
        setFocusable(on);
        setClickable(on);
        setLongClickable(on);
        movement = on ? ArrowKeyMovementMethod.getInstance() : null;
        setText(text, on ? BufferType.SPANNABLE : BufferType.NORMAL);
    }

    // ---- Its size

    public void setGravity(int gravity) {
        if ((gravity & Gravity.RELATIVE_HORIZONTAL_GRAVITY_MASK) == 0) gravity |= Gravity.START;
        if ((gravity & Gravity.VERTICAL_GRAVITY_MASK) == 0) gravity |= Gravity.TOP;
        boolean across = (gravity & Gravity.RELATIVE_HORIZONTAL_GRAVITY_MASK) != (this.gravity & Gravity.RELATIVE_HORIZONTAL_GRAVITY_MASK);
        if (gravity == this.gravity) return;
        this.gravity = gravity;
        invalidate();
        if (layout != null && across) {
            drop();
            relayoutFresh();
        }
    }

    public int getGravity() { return gravity; }
    public void setMinLines(int lines) { leastLines = lines; leastHeight = 0; requestLayout(); invalidate(); }
    public int getMinLines() { return leastLines; }
    public void setMaxLines(int lines) { mostLines = lines; mostHeight = FREE; fresh(); }
    public int getMaxLines() { return mostLines == FREE && mostHeight != FREE ? -1 : mostLines; }
    public void setLines(int lines) { leastLines = mostLines = lines; leastHeight = 0; mostHeight = FREE; fresh(); }
    public void setMinHeight(int pixels) { leastHeight = pixels; leastLines = 0; requestLayout(); invalidate(); }
    public int getMinHeight() { return leastLines > 0 ? -1 : leastHeight; }
    public void setMaxHeight(int pixels) { mostHeight = pixels; mostLines = FREE; requestLayout(); invalidate(); }
    public int getMaxHeight() { return mostLines != FREE ? -1 : mostHeight; }
    public void setHeight(int pixels) { leastHeight = mostHeight = pixels; leastLines = 0; mostLines = FREE; requestLayout(); invalidate(); }
    public void setMinEms(int ems) { leastEms = ems; leastWidth = 0; requestLayout(); invalidate(); }
    public int getMinEms() { return leastEms > 0 ? leastEms : -1; }
    public void setMaxEms(int ems) { mostEms = ems; mostWidth = FREE; requestLayout(); invalidate(); }
    public int getMaxEms() { return mostEms > 0 ? mostEms : -1; }
    public void setEms(int ems) { leastEms = mostEms = ems; leastWidth = 0; mostWidth = FREE; requestLayout(); invalidate(); }
    public void setMinWidth(int pixels) { leastWidth = pixels; leastEms = 0; requestLayout(); invalidate(); }
    public int getMinWidth() { return leastEms > 0 ? -1 : leastWidth; }
    public void setMaxWidth(int pixels) { mostWidth = pixels; mostEms = 0; requestLayout(); invalidate(); }
    public int getMaxWidth() { return mostEms > 0 ? -1 : mostWidth; }
    public void setWidth(int pixels) { leastWidth = mostWidth = pixels; leastEms = mostEms = 0; requestLayout(); invalidate(); }
    public int getLineHeight() { return Math.round(paint.getFontMetricsInt(null) * times + extra); }

    public void setLineSpacing(float add, float mult) {
        if (extra == add && times == mult) return;
        extra = add;
        times = mult;
        fresh();
    }

    public float getLineSpacingMultiplier() { return times; }
    public float getLineSpacingExtra() { return extra; }
    public void setLineHeight(int pixels) { int own = paint.getFontMetricsInt(null); if (pixels != own) setLineSpacing(pixels - own, 1); }
    public void setLineHeight(int unit, float size) { setLineHeight(Math.round(TypedValue.applyDimension(unit, size, getResources().getDisplayMetrics()))); }
    public void setIncludeFontPadding(boolean on) { if (pad != on) { pad = on; fresh(); } }
    public boolean getIncludeFontPadding() { return pad; }

    public void setFirstBaselineToTopHeight(int pixels) {
        Paint.FontMetricsInt m = paint.getFontMetricsInt();
        int above = -(pad ? m.top : m.ascent);
        if (pixels > above) setPadding(getPaddingLeft(), pixels - above, getPaddingRight(), getPaddingBottom());
    }

    public void setLastBaselineToBottomHeight(int pixels) {
        Paint.FontMetricsInt m = paint.getFontMetricsInt();
        int below = pad ? m.bottom : m.descent;
        if (pixels > below) setPadding(getPaddingLeft(), getPaddingTop(), getPaddingRight(), pixels - below);
    }

    public int getFirstBaselineToTopHeight() { Paint.FontMetricsInt m = paint.getFontMetricsInt(); return getPaddingTop() - (pad ? m.top : m.ascent); }
    public int getLastBaselineToBottomHeight() { Paint.FontMetricsInt m = paint.getFontMetricsInt(); return getPaddingBottom() + (pad ? m.bottom : m.descent); }

    public void setPadding(int l, int t, int r, int b) {
        if (l != getPaddingLeft() || r != getPaddingRight() || t != getPaddingTop() || b != getPaddingBottom()) drop();
        super.setPadding(l, t, r, b);
        invalidate();
    }

    public void setPaddingRelative(int l, int t, int r, int b) { setPadding(l, t, r, b); }

    private Layout.Alignment align() {
        switch (getTextAlignment()) {
            case TEXT_ALIGNMENT_TEXT_START: case TEXT_ALIGNMENT_VIEW_START: return Layout.Alignment.ALIGN_NORMAL;
            case TEXT_ALIGNMENT_TEXT_END: case TEXT_ALIGNMENT_VIEW_END: return Layout.Alignment.ALIGN_OPPOSITE;
            case TEXT_ALIGNMENT_CENTER: return Layout.Alignment.ALIGN_CENTER;
        }
        int across = Gravity.getAbsoluteGravity(gravity, LAYOUT_DIRECTION_LTR) & Gravity.HORIZONTAL_GRAVITY_MASK;
        return across == Gravity.CENTER_HORIZONTAL ? Layout.Alignment.ALIGN_CENTER : across == Gravity.RIGHT ? Layout.Alignment.ALIGN_OPPOSITE : Layout.Alignment.ALIGN_NORMAL;
    }

    private boolean isDynamic() { return text instanceof Spannable && (editor != null && (editor.keys != null || editor.selectable) || text instanceof Editable); }

    private Layout make(CharSequence what, int room, boolean main) {
        room = Math.max(0, room);
        boolean keyed = editor != null && editor.keys != null;
        TextUtils.TruncateAt cut = main && keyed ? null : dots == TextUtils.TruncateAt.MARQUEE ? TextUtils.TruncateAt.END : dots;
        int width = room;
        TextDirectionHeuristic way = getTextDirectionHeuristic();
        if (wide && cut == null) width = Math.max(room, (int) Math.ceil(Layout.getDesiredWidth(what, paint)) + (keyed ? Math.round(2 * paint.density) : 0));
        if (main && isDynamic())
            return DynamicLayout.Builder.obtain(text, paint, width).setDisplayText(what).setAlignment(align()).setTextDirection(way).setLineSpacing(extra, times).setIncludePad(pad)
                .setBreakStrategy(strategy).setHyphenationFrequency(hyphens).setJustificationMode(justify).setEllipsize(cut).setEllipsizedWidth(room).build();
        BoringLayout.Metrics plain = BoringLayout.isBoring(what, paint, way, null);
        if (plain != null && (plain.width <= width || cut != null && (single || mostLines == 1))) return BoringLayout.make(what, paint, width, align(), times, extra, plain, pad, cut, room);
        StaticLayout.Builder b = StaticLayout.Builder.obtain(what, 0, what.length(), paint, width).setAlignment(align()).setTextDirection(way).setLineSpacing(extra, times).setIncludePad(pad)
            .setBreakStrategy(strategy).setHyphenationFrequency(hyphens).setJustificationMode(justify);
        if (mostLines != FREE) b.setMaxLines(mostLines);
        if (cut != null) b.setEllipsize(cut).setEllipsizedWidth(room);
        return b.build();
    }

    private void lay(int room) {
        layout = make(shown, room, true);
        hintLayout = hint == null || text.length() > 0 ? null : make(hint, room, false);
        laid = room;
        if (editor != null) editor.placed();
    }

    /** The room that the layouts were made for. */
    private int laid;

    private void relayout() {
        ViewGroup.LayoutParams lp = getLayoutParams();
        int room = getWidth() - getCompoundPaddingLeft() - getCompoundPaddingRight();
        if (lp == null || lp.width == WRAP && (mostWidth != leastWidth) || room <= 0) {
            drop();
            requestLayout();
            invalidate();
            return;
        }
        // The width stays, so perhaps nothing else has to move.
        int old = getMeasuredHeight();
        lay(room);
        if (autoSize != 0 || desiredHeight() != old && lp.height < 0 || lp.height < 0 && isLayoutRequested()) requestLayout();
        invalidate();
    }

    private void relayoutFresh() { relayout(); }

    public final Layout getLayout() { return layout; }
    public int getLineCount() { return layout == null ? 0 : layout.getLineCount(); }

    public int getLineBounds(int line, Rect bounds) {
        if (layout == null) {
            if (bounds != null) bounds.set(0, 0, 0, 0);
            return 0;
        }
        int base = layout.getLineBounds(line, bounds), top = getExtendedPaddingTop() + offset();
        if (bounds != null) bounds.offset(getCompoundPaddingLeft(), top);
        return base + top;
    }

    public int getBaseline() { return layout == null ? super.getBaseline() : getExtendedPaddingTop() + offset() + layout.getLineBaseline(0); }

    private int width(CharSequence what) {
        TextDirectionHeuristic way = getTextDirectionHeuristic();
        BoringLayout.Metrics plain = BoringLayout.isBoring(what, paint, way, null);
        return plain != null ? plain.width : (int) Math.ceil(Layout.getDesiredWidth(what, 0, what.length(), paint, way));
    }

    private int desiredHeight() {
        return Math.max(height(layout, true), height(hintLayout, hintLayout != null));
    }

    private int height(Layout layout, boolean cap) {
        if (layout == null) return 0;
        int lines = layout.getLineCount(), padding = getCompoundPaddingTop() + getCompoundPaddingBottom(), high = layout.getHeight(cap);
        if (cap && mostLines != FREE && lines > mostLines) {
            high = layout.getLineTop(mostLines) + Math.min(0, layout.getBottomPadding());
            lines = mostLines;
        }
        if (sides != null) high = Math.max(high, Math.max(sides.height(0), sides.height(2)));
        high += padding;
        if (mostHeight != FREE && mostLines == FREE) high = Math.min(high, mostHeight);
        if (leastLines > 0 && lines < leastLines) high += getLineHeight() * (leastLines - lines);
        if (leastLines == 0) high = Math.max(high, leastHeight);
        return Math.max(high, getSuggestedMinimumHeight());
    }

    protected void onMeasure(int widthSpec, int heightSpec) {
        int widthMode = MeasureSpec.getMode(widthSpec), heightMode = MeasureSpec.getMode(heightSpec), width = MeasureSpec.getSize(widthSpec), height = MeasureSpec.getSize(heightSpec);
        int padding = getCompoundPaddingLeft() + getCompoundPaddingRight();
        if (widthMode != MeasureSpec.EXACTLY) {
            int wanted = width(shown);
            if (hint != null && text.length() == 0) wanted = Math.max(wanted, width(hint));
            if (editor != null && editor.keys != null) wanted += Math.round(2 * paint.density);
            if (sides != null) wanted = Math.max(wanted, Math.max(sides.width(1), sides.width(3)));
            wanted += padding;
            wanted = mostEms > 0 ? Math.min(wanted, mostEms * getLineHeight()) : Math.min(wanted, mostWidth);
            wanted = leastEms > 0 ? Math.max(wanted, leastEms * getLineHeight()) : Math.max(wanted, leastWidth);
            wanted = Math.max(wanted, getSuggestedMinimumWidth());
            width = widthMode == MeasureSpec.AT_MOST ? Math.min(width, wanted) : wanted;
        }
        int room = width - padding;
        if (autoSize != 0 && widthMode != MeasureSpec.UNSPECIFIED && heightMode != MeasureSpec.UNSPECIFIED) fitSize(room, height - getCompoundPaddingTop() - getCompoundPaddingBottom());
        if (layout == null || laid != room || hint != null && text.length() == 0 && hintLayout == null) lay(room);
        if (heightMode != MeasureSpec.EXACTLY) {
            int wanted = desiredHeight();
            height = heightMode == MeasureSpec.AT_MOST ? Math.min(wanted, height) : wanted;
        }
        setMeasuredDimension(width, height);
        if (getScrollY() != 0 || getScrollX() != 0 || movement != null) reveal();
    }

    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (editor != null && changed) editor.placed();
    }

    // ---- A size that fits

    private float[] steps() {
        if (sizes != null && sizes.length > 0) {
            float[] out = new float[sizes.length];
            for (int i = 0; i < out.length; i++) out[i] = sizes[i];
            return out;
        }
        int n = (int) ((mostSize - leastSize) / Math.max(1, stepSize)) + 1;
        float[] out = new float[Math.max(1, n)];
        for (int i = 0; i < out.length; i++) out[i] = Math.round(leastSize + i * Math.max(1, stepSize));
        return out;
    }

    private void fitSize(int width, int height) {
        if (width <= 0 || height <= 0) return;
        float[] all = steps();
        TextPaint trial = new TextPaint(paint);
        int low = 0, high = all.length - 1;
        while (low < high) {
            int middle = (low + high + 1) / 2;
            trial.setTextSize(all[middle]);
            Layout one = StaticLayout.Builder.obtain(shown, 0, shown.length(), trial, width).setLineSpacing(extra, times).setIncludePad(pad).setAlignment(align()).build();
            boolean fits = one.getHeight() <= height && (mostLines == FREE || one.getLineCount() <= mostLines) && (one.getLineCount() == 1 || !breaksWords(one));
            if (single && Layout.getDesiredWidth(shown, trial) > width) fits = false;
            if (fits) low = middle;
            else high = middle - 1;
        }
        if (all[low] != paint.getTextSize()) {
            paint.setTextSize(all[low]);
            drop();
        }
    }

    private boolean breaksWords(Layout one) {
        for (int i = 1; i < one.getLineCount(); i++) {
            int at = one.getLineStart(i);
            if (at > 0 && Character.isLetterOrDigit(shown.charAt(at - 1)) && at < shown.length() && Character.isLetterOrDigit(shown.charAt(at))) return true;
        }
        return false;
    }

    protected boolean supportsAutoSizeText() { return true; }
    public void setAutoSizeTextTypeWithDefaults(int type) {
        float unit = getResources().getDisplayMetrics().scaledDensity;
        autoSize = supportsAutoSizeText() ? type : 0;
        leastSize = 12 * unit;
        mostSize = 112 * unit;
        stepSize = getResources().getDisplayMetrics().density;
        sizes = null;
        fresh();
    }

    public void setAutoSizeTextTypeUniformWithConfiguration(int least, int most, int step, int unit) {
        if (least <= 0 || most <= least || step <= 0) throw new IllegalArgumentException("Minimum auto-size text size is not valid");
        autoSize = supportsAutoSizeText() ? 1 : 0;
        leastSize = TypedValue.applyDimension(unit, least, getResources().getDisplayMetrics());
        mostSize = TypedValue.applyDimension(unit, most, getResources().getDisplayMetrics());
        stepSize = TypedValue.applyDimension(unit, step, getResources().getDisplayMetrics());
        sizes = null;
        fresh();
    }

    public void setAutoSizeTextTypeUniformWithPresetSizes(int[] some, int unit) {
        autoSize = supportsAutoSizeText() ? 1 : 0;
        sizes = new int[some.length];
        for (int i = 0; i < some.length; i++) sizes[i] = Math.round(TypedValue.applyDimension(unit, some[i], getResources().getDisplayMetrics()));
        java.util.Arrays.sort(sizes);
        fresh();
    }

    public int getAutoSizeTextType() { return autoSize; }
    public int getAutoSizeStepGranularity() { return autoSize == 0 ? -1 : Math.round(stepSize); }
    public int getAutoSizeMinTextSize() { return autoSize == 0 ? -1 : Math.round(leastSize); }
    public int getAutoSizeMaxTextSize() { return autoSize == 0 ? -1 : Math.round(mostSize); }

    public int[] getAutoSizeTextAvailableSizes() {
        if (autoSize == 0) return new int[0];
        float[] all = steps();
        int[] out = new int[all.length];
        for (int i = 0; i < out.length; i++) out[i] = Math.round(all[i]);
        return out;
    }

    // ---- The pictures around it

    private Sides sides() {
        if (sides == null) sides = new Sides();
        return sides;
    }

    private Drawable sized(Drawable one) {
        if (one != null) one.setBounds(0, 0, one.getIntrinsicWidth(), one.getIntrinsicHeight());
        return one;
    }

    private Drawable get(int id) { return id == 0 ? null : getContext().getDrawable(id); }

    public void setCompoundDrawables(Drawable left, Drawable top, Drawable right, Drawable bottom) {
        if (sides == null && left == null && top == null && right == null && bottom == null) return;
        sides();
        Drawable[] now = {left, top, right, bottom};
        for (int i = 0; i < 4; i++) {
            if (sides.all[i] != null && sides.all[i] != now[i]) sides.all[i].setCallback(null);
            sides.all[i] = now[i];
            if (now[i] == null) continue;
            now[i].setCallback(this);
            if (now[i].isStateful()) now[i].setState(getDrawableState());
        }
        tint();
        drop();
        requestLayout();
        invalidate();
    }

    public void setCompoundDrawablesWithIntrinsicBounds(int left, int top, int right, int bottom) { setCompoundDrawablesWithIntrinsicBounds(get(left), get(top), get(right), get(bottom)); }
    public void setCompoundDrawablesWithIntrinsicBounds(Drawable left, Drawable top, Drawable right, Drawable bottom) { setCompoundDrawables(sized(left), sized(top), sized(right), sized(bottom)); }
    public void setCompoundDrawablesRelative(Drawable start, Drawable top, Drawable end, Drawable bottom) { setCompoundDrawables(start, top, end, bottom); }
    public void setCompoundDrawablesRelativeWithIntrinsicBounds(int start, int top, int end, int bottom) { setCompoundDrawablesWithIntrinsicBounds(start, top, end, bottom); }
    public void setCompoundDrawablesRelativeWithIntrinsicBounds(Drawable start, Drawable top, Drawable end, Drawable bottom) { setCompoundDrawablesWithIntrinsicBounds(start, top, end, bottom); }
    public Drawable[] getCompoundDrawables() { return sides == null ? new Drawable[4] : sides.all.clone(); }
    public Drawable[] getCompoundDrawablesRelative() { return getCompoundDrawables(); }

    public void setCompoundDrawablePadding(int padding) {
        if (padding == 0 && sides == null) return;
        sides().padding = padding;
        drop();
        requestLayout();
        invalidate();
    }

    public int getCompoundDrawablePadding() { return sides == null ? 0 : sides.padding; }

    private void tint() {
        if (sides == null || !sides.tinted) return;
        for (int i = 0; i < 4; i++) {
            if (sides.all[i] == null) continue;
            Drawable one = sides.all[i].mutate();
            one.setCallback(this);
            if (sides.tint != null) one.setTintList(sides.tint);
            if (sides.mode != null) one.setTintMode(sides.mode);
            if (one.isStateful()) one.setState(getDrawableState());
            sides.all[i] = one;
        }
    }

    public void setCompoundDrawableTintList(ColorStateList tint) { sides().tint = tint; sides.tinted = true; tint(); invalidate(); }
    public ColorStateList getCompoundDrawableTintList() { return sides == null ? null : sides.tint; }
    public void setCompoundDrawableTintMode(PorterDuff.Mode mode) { sides().mode = mode; sides.tinted = true; tint(); invalidate(); }
    public void setCompoundDrawableTintBlendMode(BlendMode mode) { setCompoundDrawableTintMode(mode == null ? null : mode.petrelMode()); }
    public PorterDuff.Mode getCompoundDrawableTintMode() { return sides == null ? null : sides.mode; }

    private int side(int which) { return sides == null || sides.all[which] == null ? 0 : sides.padding + (which == 0 || which == 2 ? sides.width(which) : sides.height(which)); }
    public int getCompoundPaddingLeft() { return getPaddingLeft() + side(0); }
    public int getCompoundPaddingTop() { return getPaddingTop() + side(1); }
    public int getCompoundPaddingRight() { return getPaddingRight() + side(2); }
    public int getCompoundPaddingBottom() { return getPaddingBottom() + side(3); }
    public int getCompoundPaddingStart() { return getCompoundPaddingLeft(); }
    public int getCompoundPaddingEnd() { return getCompoundPaddingRight(); }

    /** If there are more lines than may be seen, the room is as high as those that may. */
    public int getExtendedPaddingTop() { return getCompoundPaddingTop() + unused(false); }
    public int getExtendedPaddingBottom() { return getCompoundPaddingBottom() + unused(true); }

    private int unused(boolean below) {
        if (mostLines == FREE || layout == null || layout.getLineCount() <= mostLines) return 0;
        int room = getHeight() - getCompoundPaddingTop() - getCompoundPaddingBottom(), seen = layout.getLineTop(mostLines);
        if (seen >= room) return 0;
        int along = gravity & Gravity.VERTICAL_GRAVITY_MASK;
        return along == Gravity.TOP ? below ? room - seen : 0 : along == Gravity.BOTTOM ? below ? 0 : room - seen : below ? room - seen - (room - seen) / 2 : (room - seen) / 2;
    }

    public int getTotalPaddingLeft() { return getCompoundPaddingLeft(); }
    public int getTotalPaddingRight() { return getCompoundPaddingRight(); }
    public int getTotalPaddingStart() { return getCompoundPaddingLeft(); }
    public int getTotalPaddingEnd() { return getCompoundPaddingRight(); }
    public int getTotalPaddingTop() { return getExtendedPaddingTop() + offset(); }
    public int getTotalPaddingBottom() { return getExtendedPaddingBottom() + Math.max(0, room() - seen() - offset()); }
    private int room() { return getHeight() - getExtendedPaddingTop() - getExtendedPaddingBottom(); }
    private Layout now() { return text.length() == 0 && hintLayout != null ? hintLayout : layout; }
    private int seen() { Layout one = now(); return one == null ? 0 : one.getHeight(); }

    /** How far the lines are from the top, as the gravity says. */
    private int offset() {
        int along = gravity & Gravity.VERTICAL_GRAVITY_MASK;
        if (along == Gravity.TOP || now() == null) return 0;
        int free = room() - seen();
        return free <= 0 ? 0 : along == Gravity.BOTTOM ? free : free / 2;
    }

    protected boolean verifyDrawable(Drawable one) {
        if (super.verifyDrawable(one)) return true;
        if (sides != null) for (Drawable side : sides.all) if (side == one) return true;
        return false;
    }

    public void invalidateDrawable(Drawable one) { if (verifyDrawable(one)) invalidate(); }

    public void jumpDrawablesToCurrentState() {
        super.jumpDrawablesToCurrentState();
        if (sides != null) for (Drawable one : sides.all) if (one != null) one.jumpToCurrentState();
    }

    public boolean hasOverlappingRendering() { return getBackground() != null && getBackground().getCurrent() != null || text instanceof Spannable || hasSelection(); }

    // ---- The picture

    private void drawSides(Canvas canvas) {
        int left = getCompoundPaddingLeft(), right = getCompoundPaddingRight(), top = getCompoundPaddingTop(), bottom = getCompoundPaddingBottom();
        int across = getWidth() - left - right, along = getHeight() - top - bottom;
        for (int i = 0; i < 4; i++) {
            if (sides.all[i] == null) continue;
            int w = sides.width(i), h = sides.height(i);
            int x = i == 0 ? getPaddingLeft() : i == 2 ? getWidth() - getPaddingRight() - w : left + (across - w) / 2;
            int y = i == 1 ? getPaddingTop() : i == 3 ? getHeight() - getPaddingBottom() - h : top + (along - h) / 2;
            canvas.save();
            canvas.translate(getScrollX() + x, getScrollY() + y);
            sides.all[i].draw(canvas);
            canvas.restore();
        }
    }

    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (sides != null) drawSides(canvas);
        if (layout == null) {
            int room = getWidth() - getCompoundPaddingLeft() - getCompoundPaddingRight();
            if (room < 0) return;
            lay(room);
        }
        Layout one = now();
        boolean hinting = one == hintLayout;
        paint.setColor(hinting && hints != null ? hintColor : color);
        paint.drawableState = getDrawableState();
        canvas.save();
        int top = getExtendedPaddingTop(), bottom = getExtendedPaddingBottom(), high = layout.getHeight() - room();
        int seenTop = getScrollY() == 0 ? 0 : top + getScrollY(), seenBottom = getHeight() + getScrollY() - (getScrollY() >= high ? 0 : bottom);
        if (getShadowRadius() == 0) canvas.clipRect(getCompoundPaddingLeft() + getScrollX(), seenTop, getWidth() - getCompoundPaddingRight() + getScrollX(), seenBottom);
        canvas.translate(getCompoundPaddingLeft(), top + offset());
        Path selected = null;
        int start = getSelectionStart(), end = getSelectionEnd();
        if (start >= 0 && end >= 0 && start != end && (isFocused() || isPressed()) && layout != null) {
            selected = new Path();
            layout.getSelectionPath(start, end, selected);
            if (highlightPaint == null) highlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            highlightPaint.setColor(highlight);
            highlightPaint.setStyle(Paint.Style.FILL);
        }
        if (highlights != null) {
            for (int i = 0; i < highlights.getSize(); i++) {
                int[] ranges = highlights.getRanges(i);
                for (int k = 0; k + 1 < ranges.length; k += 2) {
                    Path path = new Path();
                    layout.getSelectionPath(ranges[k], ranges[k + 1], path);
                    canvas.drawPath(path, highlights.getPaint(i));
                }
            }
        }
        one.draw(canvas, selected, highlightPaint, 0);
        if (editor != null && start == end) editor.drawCursor(canvas, layout, start);
        canvas.restore();
    }

    public void getFocusedRect(Rect out) {
        int at = getSelectionEnd();
        if (layout == null || at < 0) {
            super.getFocusedRect(out);
            return;
        }
        int line = layout.getLineForOffset(at);
        out.set((int) layout.getPrimaryHorizontal(at) - 2, layout.getLineTop(line), (int) layout.getPrimaryHorizontal(at) + 4, layout.getLineBottom(line));
        out.offset(getCompoundPaddingLeft(), getExtendedPaddingTop() + offset());
    }

    // ---- Scrolling

    void reveal() {
        if (revealing || !(movement != null || wide) || !isAttachedToWindow()) return;
        revealing = true;
        getViewTreeObserver().addOnPreDrawListener(this);
    }

    public boolean onPreDraw() {
        getViewTreeObserver().removeOnPreDrawListener(this);
        revealing = false;
        if (layout == null) return true;
        if (movement != null) {
            int at = getSelectionEnd();
            if (at < 0 && (gravity & Gravity.VERTICAL_GRAVITY_MASK) == Gravity.BOTTOM) at = text.length();
            if (at >= 0 && (isFocused() || at == 0 || editor == null)) bringPointIntoView(at);
        } else if (getScrollX() != 0) {
            scrollTo(Math.min(getScrollX(), Math.max(0, layout.getWidth() - widthInside())), getScrollY());
        }
        return true;
    }

    private int widthInside() { return getWidth() - getCompoundPaddingLeft() - getCompoundPaddingRight(); }
    public boolean bringPointIntoView(int offset) { return bringPointIntoView(offset, true); }

    public boolean bringPointIntoView(int offset, boolean focused) {
        if (layout == null || isLayoutRequested() || offset > layout.getText().length()) return false;
        int line = layout.getLineForOffset(offset), top = layout.getLineTop(line), bottom = layout.getLineBottom(line), x = (int) layout.getPrimaryHorizontal(offset);
        int w = widthInside(), h = room(), sx = getScrollX(), sy = getScrollY(), margin = Math.min((bottom - top) / 2, h / 4);
        if (line == 0) margin = 0;
        if (top - sy < margin) sy = top - margin;
        if (bottom - sy > h - (line == layout.getLineCount() - 1 ? 0 : margin)) sy = bottom - h + (line == layout.getLineCount() - 1 ? 0 : margin);
        sy = Math.max(0, Math.min(sy, Math.max(0, layout.getHeight() - h)));
        if (wide) {
            int side = w / 4, all = layout.getWidth();
            if (x - sx < 0) sx = x - side;
            if (x - sx > w - Math.round(2 * paint.density)) sx = x - w + side;
            sx = Math.max(0, Math.min(sx, Math.max(0, all - w)));
        } else {
            sx = 0;
        }
        boolean moved = sx != getScrollX() || sy != getScrollY();
        if (moved) scrollTo(sx, sy);
        if (focused && isFocused()) {
            Rect area = new Rect(x - 2, top, x + 2, bottom);
            area.offset(getCompoundPaddingLeft(), getExtendedPaddingTop() + offset());
            moved |= requestRectangleOnScreen(area);
        }
        return moved;
    }

    public boolean moveCursorToVisibleOffset() { return false; }
    protected int computeHorizontalScrollRange() { return layout == null ? super.computeHorizontalScrollRange() : layout.getWidth(); }
    protected int computeVerticalScrollRange() { return layout == null ? super.computeVerticalScrollRange() : layout.getHeight(); }
    protected int computeVerticalScrollExtent() { return room(); }
    public void setScroller(Scroller one) { scroller = one; }
    private Scroller scroller;

    public void computeScroll() {
        if (scroller != null && scroller.computeScrollOffset()) {
            scrollTo(scroller.getCurrX(), scroller.getCurrY());
            postInvalidateOnAnimation();
        }
    }

    protected void onScrollChanged(int x, int y, int oldX, int oldY) {
        super.onScrollChanged(x, y, oldX, oldY);
        if (editor != null) editor.placed();
    }

    // ---- The chosen part

    public int getSelectionStart() { return Selection.getSelectionStart(text); }
    public int getSelectionEnd() { return Selection.getSelectionEnd(text); }
    public boolean hasSelection() { int a = getSelectionStart(), b = getSelectionEnd(); return a >= 0 && b > 0 && a != b; }

    public int getOffsetForPosition(float x, float y) {
        if (layout == null) return -1;
        int line = getLineAtCoordinate(y);
        return layout.getOffsetForHorizontal(line, Math.max(0, x - getTotalPaddingLeft()) + getScrollX());
    }

    private int getLineAtCoordinate(float y) { return layout.getLineForVertical((int) Math.max(0, Math.min(room() - 1, y - getTotalPaddingTop())) + getScrollY()); }
    public void setCustomSelectionActionModeCallback(ActionMode.Callback one) { editor().selecting = one; }
    public ActionMode.Callback getCustomSelectionActionModeCallback() { return editor == null ? null : editor.selecting; }
    public void setCustomInsertionActionModeCallback(ActionMode.Callback one) { editor().inserting = one; }
    public ActionMode.Callback getCustomInsertionActionModeCallback() { return editor == null ? null : editor.inserting; }
    public void setTextClassifier(android.view.textclassifier.TextClassifier one) { classifier = one; }
    public android.view.textclassifier.TextClassifier getTextClassifier() { return classifier == null ? android.view.textclassifier.TextClassifier.NO_OP : classifier; }
    private android.view.textclassifier.TextClassifier classifier;
    protected void stopTextActionMode() { if (editor != null) editor.close(); }
    public boolean isSuggestionsEnabled() { int input = getInputType(); return (input & InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_TEXT && (input & InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) == 0; }

    private android.content.ClipboardManager clipboard() { return (android.content.ClipboardManager) getContext().getSystemService(Context.CLIPBOARD_SERVICE); }
    boolean canCut() { return canCopy() && text instanceof Editable && editor != null && editor.keys != null; }
    boolean canCopy() { return !hasPasswordTransformationMethod() && hasSelection(); }
    boolean canPaste() { return text instanceof Editable && editor != null && editor.keys != null && getSelectionStart() >= 0 && clipboard() != null && clipboard().hasPrimaryClip(); }
    boolean canSelectAllText() { return text.length() > 0 && !(getSelectionStart() == 0 && getSelectionEnd() == text.length()) && !hasPasswordTransformationMethod(); }

    public boolean onTextContextMenuItem(int id) {
        int a = Math.max(0, Math.min(getSelectionStart(), getSelectionEnd())), b = Math.max(0, Math.max(getSelectionStart(), getSelectionEnd()));
        if (id == ID_SELECT_ALL) {
            if (text instanceof Spannable) Selection.selectAll((Spannable) text);
            if (editor != null) editor.open();
            return true;
        }
        if (id == ID_COPY || id == ID_CUT) {
            if (a == b || clipboard() == null) return true;
            clipboard().setPrimaryClip(android.content.ClipData.newPlainText(null, text.subSequence(a, b)));
            if (id == ID_CUT && text instanceof Editable) ((Editable) text).delete(a, b);
            else if (text instanceof Spannable) Selection.setSelection((Spannable) text, b);
            stopTextActionMode();
            return true;
        }
        if (id == ID_PASTE || id == ID_PASTE_AS_PLAIN) {
            android.content.ClipData clip = clipboard() == null ? null : clipboard().getPrimaryClip();
            if (clip != null && text instanceof Editable) {
                StringBuilder all = new StringBuilder();
                for (int i = 0; i < clip.getItemCount(); i++) all.append(i > 0 ? "\n" : "").append(clip.getItemAt(i).coerceToText(getContext()));
                ((Editable) text).replace(a, b, all);
                Selection.setSelection((Spannable) text, Math.min(text.length(), a + all.length()));
            }
            stopTextActionMode();
            return true;
        }
        return false;
    }

    public void clearComposingText() { if (text instanceof Spannable) android.view.inputmethod.BaseInputConnection.removeComposingSpans((Spannable) text); }

    // ---- Keys and fingers

    public boolean onCheckIsTextEditor() { return editor != null && editor.inputType != 0; }

    public InputConnection onCreateInputConnection(EditorInfo out) {
        if (!onCheckIsTextEditor() || !isEnabled()) return null;
        out.inputType = editor.inputType;
        out.imeOptions = editor.imeOptions;
        out.privateImeOptions = editor.privateOptions;
        out.actionLabel = editor.actionLabel;
        out.actionId = editor.actionId;
        out.extras = editor.extras;
        out.hintLocales = editor.hintLocales;
        out.hintText = hint;
        out.packageName = getContext().getPackageName();
        out.fieldId = getId();
        if ((out.imeOptions & EditorInfo.IME_MASK_ACTION) == EditorInfo.IME_ACTION_UNSPECIFIED) out.imeOptions |= focusSearch(FOCUS_DOWN) != null ? EditorInfo.IME_ACTION_NEXT : EditorInfo.IME_ACTION_DONE;
        if ((out.inputType & (InputType.TYPE_MASK_CLASS | InputType.TYPE_TEXT_FLAG_MULTI_LINE)) == (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE)) out.imeOptions |= EditorInfo.IME_FLAG_NO_ENTER_ACTION;
        if (!(text instanceof Editable)) return null;
        InputConnection line = editor.connect();
        out.initialSelStart = getSelectionStart();
        out.initialSelEnd = getSelectionEnd();
        out.initialCapsMode = line.getCursorCapsMode(editor.inputType);
        out.setInitialSurroundingText(text);
        return line;
    }

    public boolean extractText(ExtractedTextRequest request, ExtractedText out) {
        out.text = text;
        out.selectionStart = getSelectionStart();
        out.selectionEnd = getSelectionEnd();
        return true;
    }

    public void setExtractedText(ExtractedText text) {}
    public void onCommitCompletion(CompletionInfo text) {}
    public void onCommitCorrection(CorrectionInfo info) {}
    public void beginBatchEdit() { if (editor != null) editor.begin(); }
    public void endBatchEdit() { if (editor != null) editor.end(); }
    public void onBeginBatchEdit() {}
    public void onEndBatchEdit() {}
    public boolean onPrivateIMECommand(String action, Bundle data) { return false; }
    public boolean onKeyPreIme(int code, KeyEvent event) {
        if (code == KeyEvent.KEYCODE_BACK && editor != null && editor.isOpen() && hasSelection()) {
            if (event.getAction() == KeyEvent.ACTION_UP) {
                Selection.setSelection((Spannable) text, getSelectionEnd());
                editor.close();
            }
            return true;
        }
        return super.onKeyPreIme(code, event);
    }

    public boolean onKeyDown(int code, KeyEvent event) {
        if (!isEnabled()) return super.onKeyDown(code, event);
        KeyListener keys = getKeyListener();
        if (code == KeyEvent.KEYCODE_ENTER && event.hasNoModifiers() && keys != null) {
            if (editor.listener != null && editor.listener.onEditorAction(this, EditorInfo.IME_NULL, event)) return true;
            if (single) {
                onEditorAction(EditorInfo.IME_ACTION_DONE);
                return true;
            }
        }
        if (keys != null && text instanceof Editable) {
            beginBatchEdit();
            boolean done = keys.onKeyDown(this, (Editable) text, code, event);
            endBatchEdit();
            if (done) {
                error = null;
                return true;
            }
        }
        if (movement != null && layout != null && text instanceof Spannable && movement.onKeyDown(this, (Spannable) text, code, event)) return true;
        return super.onKeyDown(code, event);
    }

    public boolean onKeyMultiple(int code, int count, KeyEvent event) {
        KeyListener keys = getKeyListener();
        return keys != null && text instanceof Editable && keys.onKeyOther(this, (Editable) text, event) || super.onKeyMultiple(code, count, event);
    }

    public boolean onKeyUp(int code, KeyEvent event) {
        if (!isEnabled()) return super.onKeyUp(code, event);
        KeyListener keys = getKeyListener();
        if (keys != null && text instanceof Editable && keys.onKeyUp(this, (Editable) text, code, event)) return true;
        if (movement != null && layout != null && text instanceof Spannable && movement.onKeyUp(this, (Spannable) text, code, event)) return true;
        return super.onKeyUp(code, event);
    }

    public boolean onKeyShortcut(int code, KeyEvent event) {
        int id = code == KeyEvent.KEYCODE_A ? ID_SELECT_ALL : code == KeyEvent.KEYCODE_X ? ID_CUT : code == KeyEvent.KEYCODE_C ? ID_COPY : code == KeyEvent.KEYCODE_V ? ID_PASTE : 0;
        return id != 0 && onTextContextMenuItem(id) || super.onKeyShortcut(code, event);
    }

    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (editor != null) editor.touch(event);
        boolean above = super.onTouchEvent(event);
        if (editor != null && editor.ignoresUp && action == MotionEvent.ACTION_UP) {
            editor.ignoresUp = false;
            return true;
        }
        boolean up = action == MotionEvent.ACTION_UP && isFocused();
        if ((movement != null || onCheckIsTextEditor()) && isEnabled() && text instanceof Spannable && layout != null) {
            boolean done = movement != null && movement.onTouchEvent(this, (Spannable) text, event);
            if (up && editor != null && (editor.keys != null || editor.selectable) && !editor.dragged) {
                editor.tap(event);
                done = true;
            }
            return done || above;
        }
        return above;
    }

    public boolean onGenericMotionEvent(MotionEvent event) { return super.onGenericMotionEvent(event); }
    public boolean onTrackballEvent(MotionEvent event) { return super.onTrackballEvent(event); }
    public boolean didTouchFocusSelect() { return editor != null && editor.selectedByFocus; }

    public boolean performLongClick() {
        if (super.performLongClick()) {
            if (editor != null) editor.ignoresUp = true;
            return true;
        }
        if (editor == null || !editor.hold()) return false;
        performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        editor.ignoresUp = true;
        return true;
    }

    public void cancelLongPress() { super.cancelLongPress(); if (editor != null) editor.ignoresUp = true; }

    protected void onFocusChanged(boolean has, int direction, Rect from) {
        if (editor != null) editor.focus(has);
        super.onFocusChanged(has, direction, from);
        if (transformation != null) transformation.onFocusChanged(this, text, has, direction, from);
    }

    public void onWindowFocusChanged(boolean has) {
        super.onWindowFocusChanged(has);
        if (editor != null) editor.window(has);
    }

    protected void onAttachedToWindow() { super.onAttachedToWindow(); }

    protected void onDetachedFromWindow() {
        if (revealing) {
            getViewTreeObserver().removeOnPreDrawListener(this);
            revealing = false;
        }
        if (editor != null) editor.detach();
        super.onDetachedFromWindow();
    }

    public void onVisibilityAggregated(boolean on) {
        super.onVisibilityAggregated(on);
        if (sides != null) for (Drawable one : sides.all) if (one != null) one.setVisible(on, false);
    }

    public void setEnabled(boolean on) {
        if (on == isEnabled()) return;
        if (!on && isFocused()) petrel.Keyboard.hide();
        super.setEnabled(on);
        restart();
    }

    public void setSelected(boolean on) { super.setSelected(on); }
    protected void onConfigurationChanged(Configuration now) { super.onConfigurationChanged(now); }
    public boolean isInputMethodTarget() { return isFocused() && petrel.Keyboard.isActive(this); }
    protected float getLeftFadingEdgeStrength() { return getScrollX() > 0 ? 1 : 0; }
    protected float getRightFadingEdgeStrength() { return layout != null && layout.getWidth() > getScrollX() + widthInside() ? 1 : 0; }
    public void findViewsWithText(ArrayList<View> out, CharSequence searched, int flags) {
        super.findViewsWithText(out, searched, flags);
        if (!out.contains(this) && (flags & FIND_VIEWS_WITH_TEXT) != 0 && !TextUtils.isEmpty(searched) && text.toString().toLowerCase().contains(searched.toString().toLowerCase())) out.add(this);
    }

    public CharSequence getAccessibilityClassName() { return "android.widget.TextView"; }

    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        if (!hasPasswordTransformationMethod()) info.setText(text);
        info.setPassword(hasPasswordTransformationMethod());
    }

    // ---- What is kept

    public static class SavedState extends BaseSavedState {
        public static final Parcelable.Creator<SavedState> CREATOR = new Parcelable.Creator<SavedState>() {
            public SavedState createFromParcel(Parcel in) { return new SavedState(in); }
            public SavedState[] newArray(int size) { return new SavedState[size]; }
        };
        int start = -1, end = -1;
        CharSequence text, error;
        boolean focused;

        SavedState(Parcelable above) { super(above); }

        private SavedState(Parcel in) {
            super(in);
            start = in.readInt();
            end = in.readInt();
            focused = in.readInt() != 0;
            text = TextUtils.CHAR_SEQUENCE_CREATOR.createFromParcel(in);
            error = TextUtils.CHAR_SEQUENCE_CREATOR.createFromParcel(in);
        }

        public void writeToParcel(Parcel out, int flags) {
            super.writeToParcel(out, flags);
            out.writeInt(start);
            out.writeInt(end);
            out.writeInt(focused ? 1 : 0);
            TextUtils.writeToParcel(text, out, flags);
            TextUtils.writeToParcel(error, out, flags);
        }
    }

    public Parcelable onSaveInstanceState() {
        Parcelable above = super.onSaveInstanceState();
        int start = getSelectionStart(), end = getSelectionEnd();
        if (!getFreezesText() && start < 0 && end < 0) return above;
        SavedState out = new SavedState(above);
        out.start = start;
        out.end = end;
        if (getFreezesText()) out.text = text instanceof Spanned ? new android.text.SpannedString(text) : text.toString();
        out.focused = isFocused();
        out.error = error;
        return out;
    }

    public void onRestoreInstanceState(Parcelable state) {
        if (!(state instanceof SavedState)) {
            super.onRestoreInstanceState(state);
            return;
        }
        SavedState from = (SavedState) state;
        super.onRestoreInstanceState(from.getSuperState());
        if (from.text != null) setText(from.text);
        if (from.start >= 0 && from.end >= 0 && text instanceof Spannable && Math.max(from.start, from.end) <= text.length()) Selection.setSelection((Spannable) text, from.start, from.end);
        if (from.error != null) setError(from.error);
    }
}
