// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.animation;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

public class GridLayoutAnimationController extends LayoutAnimationController {
    public static final int DIRECTION_LEFT_TO_RIGHT = 0, DIRECTION_RIGHT_TO_LEFT = 1, DIRECTION_TOP_TO_BOTTOM = 0, DIRECTION_BOTTOM_TO_TOP = 2,
        DIRECTION_HORIZONTAL_MASK = 1, DIRECTION_VERTICAL_MASK = 2, PRIORITY_NONE = 0, PRIORITY_COLUMN = 1, PRIORITY_ROW = 2;

    public static class AnimationParameters extends LayoutAnimationController.AnimationParameters {
        public int column, row, columnsCount, rowsCount;
    }

    private static final int[] LOOK = {android.R.attr.columnDelay, android.R.attr.rowDelay, android.R.attr.direction, android.R.attr.directionPriority};

    private float columnDelay, rowDelay;
    private int direction, priority;

    public GridLayoutAnimationController(Context context, AttributeSet set) {
        super(context, set);
        TypedArray a = context.obtainStyledAttributes(set, LOOK);
        columnDelay = Animation.Description.parseValue(a.peekValue(0), context).value;
        rowDelay = Animation.Description.parseValue(a.peekValue(1), context).value;
        direction = a.getInt(2, 0);
        priority = a.getInt(3, PRIORITY_NONE);
        a.recycle();
    }

    public GridLayoutAnimationController(Animation animation) {
        this(animation, 0.5f, 0.5f);
    }

    public GridLayoutAnimationController(Animation animation, float columnDelay, float rowDelay) {
        super(animation);
        this.columnDelay = columnDelay;
        this.rowDelay = rowDelay;
    }

    public float getColumnDelay() { return columnDelay; }
    public void setColumnDelay(float delay) { columnDelay = delay; }
    public float getRowDelay() { return rowDelay; }
    public void setRowDelay(float delay) { rowDelay = delay; }
    public int getDirection() { return direction; }
    public void setDirection(int direction) { this.direction = direction; }
    public int getDirectionPriority() { return priority; }
    public void setDirectionPriority(int priority) { this.priority = priority; }
    public boolean willOverlap() { return columnDelay < 1 || rowDelay < 1; }

    protected long getDelayForView(View view) {
        ViewGroup.LayoutParams params = view.getLayoutParams();
        if (params == null || !(params.layoutAnimationParameters instanceof AnimationParameters)) return 0;
        AnimationParameters at = (AnimationParameters) params.layoutAnimationParameters;
        int index = getTransformedIndex(at), column = index % at.columnsCount, row = index / at.columnsCount;
        if (getOrder() == ORDER_NORMAL) {
            column = at.column;
            row = at.row;
        }
        if ((direction & DIRECTION_HORIZONTAL_MASK) != 0) column = at.columnsCount - 1 - column;
        if ((direction & DIRECTION_VERTICAL_MASK) != 0) row = at.rowsCount - 1 - row;
        float time = mAnimation.getDuration(), x = columnDelay * time, y = rowDelay * time;
        if (priority == PRIORITY_COLUMN) return paced(row * y + column * at.rowsCount * y, at.rowsCount * y + at.columnsCount * at.rowsCount * y, 0);
        if (priority == PRIORITY_ROW) return paced(column * x + row * at.columnsCount * x, at.columnsCount * x + at.rowsCount * at.columnsCount * x, 0);
        return paced(column * x + row * y, at.columnsCount * x + at.rowsCount * y, 0);
    }
}
