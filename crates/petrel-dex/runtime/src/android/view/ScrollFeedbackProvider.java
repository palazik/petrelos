// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

public interface ScrollFeedbackProvider {
    static ScrollFeedbackProvider createProvider(View view) {
        return new ScrollFeedbackProvider() {
            public void onSnapToItem(int device, int source, int axis) {}
            public void onScrollLimit(int device, int source, int axis, boolean start) {}
            public void onScrollProgress(int device, int source, int axis, int delta) {}
        };
    }

    void onSnapToItem(int device, int source, int axis);
    void onScrollLimit(int device, int source, int axis, boolean start);
    void onScrollProgress(int device, int source, int axis, int delta);
}
