// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.method;

import android.graphics.Rect;
import android.view.View;

public interface TransformationMethod {
    CharSequence getTransformation(CharSequence source, View view);
    void onFocusChanged(View view, CharSequence source, boolean focused, int direction, Rect previouslyFocusedRect);
}
