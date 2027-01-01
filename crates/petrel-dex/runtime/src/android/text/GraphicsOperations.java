// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

import android.graphics.Canvas;
import android.graphics.Paint;

/** What texts can do with a paint without making a String first. */
public interface GraphicsOperations extends CharSequence {
    void drawText(Canvas canvas, int start, int end, float x, float y, Paint paint);
    float measureText(int start, int end, Paint paint);
    int getTextWidths(int start, int end, float[] widths, Paint paint);
}
