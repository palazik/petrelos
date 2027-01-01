// SPDX-License-Identifier: GPL-3.0-or-later
package android.transition;

import android.graphics.Canvas;
import android.view.View;

/** Stands over the root for a view that is gone, and looks as it did. */
final class Ghost extends View {
    private final View gone;

    Ghost(View gone) {
        super(gone.getContext());
        this.gone = gone;
    }

    protected void onDraw(Canvas canvas) { gone.draw(canvas); }
}
