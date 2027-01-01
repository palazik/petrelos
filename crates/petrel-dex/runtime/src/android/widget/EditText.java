// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.R.attr;
import android.content.Context;
import android.text.Editable;
import android.text.Selection;
import android.text.TextUtils;
import android.text.method.ArrowKeyMovementMethod;
import android.text.method.MovementMethod;
import android.util.AttributeSet;

public class EditText extends TextView {
    public EditText(Context context) { this(context, null); }
    public EditText(Context context, AttributeSet attrs) { this(context, attrs, attr.editTextStyle); }
    public EditText(Context context, AttributeSet attrs, int style) { this(context, attrs, style, 0); }
    public EditText(Context context, AttributeSet attrs, int style, int otherwise) { super(context, attrs, style, otherwise); }

    public boolean getFreezesText() { return true; }
    protected boolean getDefaultEditable() { return true; }
    protected MovementMethod getDefaultMovementMethod() { return ArrowKeyMovementMethod.getInstance(); }

    public Editable getText() {
        CharSequence text = super.getText();
        if (text == null) return null;
        if (!(text instanceof Editable)) super.setText(text, BufferType.EDITABLE);
        return (Editable) super.getText();
    }

    public void setText(CharSequence text, BufferType type) { super.setText(text, BufferType.EDITABLE); }
    public void setSelection(int start, int stop) { Selection.setSelection(getText(), start, stop); }
    public void setSelection(int index) { Selection.setSelection(getText(), index); }
    public void selectAll() { Selection.selectAll(getText()); }
    public void extendSelection(int index) { Selection.extendSelection(getText(), index); }

    public void setEllipsize(TextUtils.TruncateAt where) {
        if (where == TextUtils.TruncateAt.MARQUEE) throw new IllegalArgumentException("EditText cannot use the ellipsize mode TextUtils.TruncateAt.MARQUEE");
        super.setEllipsize(where);
    }

    protected boolean supportsAutoSizeText() { return false; }
    public CharSequence getAccessibilityClassName() { return "android.widget.EditText"; }
}
