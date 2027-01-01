// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.R.attr;
import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;

/** Keeps the place of a layout that is made when somebody needs it. */
public final class ViewStub extends View {
    public interface OnInflateListener { void onInflate(ViewStub stub, View made); }

    private static final int[] LOOK = {attr.inflatedId, attr.layout, attr.id};
    private int madeId, layout;
    private LayoutInflater inflater;
    private java.lang.ref.WeakReference<View> made;
    private OnInflateListener listener;

    public ViewStub(Context context) { this(context, 0); }

    public ViewStub(Context context, int layout) {
        super(context);
        this.layout = layout;
        madeId = NO_ID;
        hide();
    }

    public ViewStub(Context context, AttributeSet attrs) { this(context, attrs, 0, 0); }
    public ViewStub(Context context, AttributeSet attrs, int style) { this(context, attrs, style, 0); }

    public ViewStub(Context context, AttributeSet attrs, int style, int otherwise) {
        super(context);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, style, otherwise);
        madeId = a.getResourceId(0, NO_ID);
        layout = a.getResourceId(1, 0);
        setId(a.getResourceId(2, NO_ID));
        a.recycle();
        hide();
    }

    private void hide() {
        super.setVisibility(GONE);
        setWillNotDraw(true);
    }

    public int getInflatedId() { return madeId; }
    public void setInflatedId(int id) { madeId = id; }
    public int getLayoutResource() { return layout; }
    public void setLayoutResource(int layout) { this.layout = layout; }
    public void setLayoutInflater(LayoutInflater inflater) { this.inflater = inflater; }
    public LayoutInflater getLayoutInflater() { return inflater; }
    public void setOnInflateListener(OnInflateListener one) { listener = one; }
    protected void onMeasure(int width, int height) { setMeasuredDimension(0, 0); }
    public void draw(android.graphics.Canvas canvas) {}

    public void setVisibility(int visibility) {
        if (made != null) {
            View view = made.get();
            if (view == null) throw new IllegalStateException("setVisibility called on un-referenced view");
            view.setVisibility(visibility);
            return;
        }
        super.setVisibility(visibility);
        if (visibility == VISIBLE || visibility == INVISIBLE) inflate();
    }

    public View inflate() {
        if (!(getParent() instanceof ViewGroup)) throw new IllegalStateException("ViewStub must have a non-null ViewGroup viewParent");
        if (layout == 0) throw new IllegalArgumentException("ViewStub must have a valid layoutResource");
        ViewGroup parent = (ViewGroup) getParent();
        View view = (inflater == null ? LayoutInflater.from(getContext()) : inflater).inflate(layout, parent, false);
        if (madeId != NO_ID) view.setId(madeId);
        int index = parent.indexOfChild(this);
        parent.removeViewInLayout(this);
        if (getLayoutParams() == null) parent.addView(view, index);
        else parent.addView(view, index, getLayoutParams());
        made = new java.lang.ref.WeakReference<>(view);
        if (listener != null) listener.onInflate(this, view);
        return view;
    }
}
