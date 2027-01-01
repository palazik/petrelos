// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

public class ViewSwitcher extends ViewAnimator {
    public interface ViewFactory {
        View makeView();
    }

    ViewFactory mFactory;

    public ViewSwitcher(Context context) { super(context); }
    public ViewSwitcher(Context context, AttributeSet attrs) { super(context, attrs); }

    @Override public void addView(View child, int index, ViewGroup.LayoutParams params) {
        if (getChildCount() >= 2) throw new IllegalStateException("Can't add more than 2 views to a ViewSwitcher");
        super.addView(child, index, params);
    }

    public View getNextView() { return getChildAt(getDisplayedChild() == 0 ? 1 : 0); }

    private void make() {
        View child = mFactory.makeView();
        LayoutParams lp = (LayoutParams) child.getLayoutParams();
        addView(child, lp != null ? lp : new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    public void setFactory(ViewFactory factory) {
        mFactory = factory;
        make();
        make();
    }

    public void reset() {
        for (int i = 0; i < 2; i++) if (getChildAt(i) != null) getChildAt(i).setVisibility(GONE);
    }

    @Override public CharSequence getAccessibilityClassName() { return "android.widget.ViewSwitcher"; }
}
