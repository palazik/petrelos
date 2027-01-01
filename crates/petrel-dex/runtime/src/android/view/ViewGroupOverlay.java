// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

public class ViewGroupOverlay extends ViewOverlay {
    ViewGroupOverlay(ViewGroup host) { super(host); }

    public void add(View view) {
        if (view.getParent() instanceof ViewGroup) {
            int[] here = new int[2], there = new int[2];
            ((View) view.getParent()).getLocationInWindow(there);
            host.getLocationInWindow(here);
            ((ViewGroup) view.getParent()).removeView(view);
            view.offsetLeftAndRight(there[0] - here[0]);
            view.offsetTopAndBottom(there[1] - here[1]);
        }
        if (!all.contains(view)) all.add(view);
        host.invalidate();
    }

    public void remove(View view) { if (all.remove(view)) host.invalidate(); }
}
