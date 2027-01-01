// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

public final class PointerIcon {
    public static final int TYPE_CUSTOM = -1, TYPE_NULL = 0, TYPE_NOT_SPECIFIED = 1, TYPE_ARROW = 1000,
        TYPE_SPOT_HOVER = 2000, TYPE_SPOT_TOUCH = 2001, TYPE_SPOT_ANCHOR = 2002, TYPE_CONTEXT_MENU = 1001, TYPE_HAND = 1002,
        TYPE_HELP = 1003, TYPE_WAIT = 1004, TYPE_CELL = 1006, TYPE_CROSSHAIR = 1007, TYPE_TEXT = 1008,
        TYPE_VERTICAL_TEXT = 1009, TYPE_ALIAS = 1010, TYPE_COPY = 1011, TYPE_NO_DROP = 1012, TYPE_ALL_SCROLL = 1013,
        TYPE_HORIZONTAL_DOUBLE_ARROW = 1014, TYPE_VERTICAL_DOUBLE_ARROW = 1015, TYPE_TOP_RIGHT_DIAGONAL_DOUBLE_ARROW = 1016,
        TYPE_TOP_LEFT_DIAGONAL_DOUBLE_ARROW = 1017, TYPE_ZOOM_IN = 1018, TYPE_ZOOM_OUT = 1019, TYPE_GRAB = 1020,
        TYPE_GRABBING = 1021, TYPE_HANDWRITING = 1022, TYPE_DEFAULT = 1000, POINTER_ICON_VECTOR_STYLE_FILL_BLACK = 0,
        POINTER_ICON_VECTOR_STYLE_FILL_GREEN = 1, POINTER_ICON_VECTOR_STYLE_FILL_RED = 2,
        POINTER_ICON_VECTOR_STYLE_FILL_PINK = 3, POINTER_ICON_VECTOR_STYLE_FILL_BLUE = 4,
        POINTER_ICON_VECTOR_STYLE_FILL_PURPLE = 5, POINTER_ICON_VECTOR_STYLE_FILL_BEGIN = 0,
        POINTER_ICON_VECTOR_STYLE_FILL_END = 5, POINTER_ICON_VECTOR_STYLE_STROKE_WHITE = 0,
        POINTER_ICON_VECTOR_STYLE_STROKE_BLACK = 1, POINTER_ICON_VECTOR_STYLE_STROKE_NONE = 2,
        POINTER_ICON_VECTOR_STYLE_STROKE_BEGIN = 0, POINTER_ICON_VECTOR_STYLE_STROKE_END = 2;
    private final int type;
    private PointerIcon(int type) { this.type = type; }
    public static PointerIcon getSystemIcon(android.content.Context context, int type) { return new PointerIcon(type); }
    public static PointerIcon create(android.graphics.Bitmap bitmap, float x, float y) { return new PointerIcon(-1); }
    public static PointerIcon load(android.content.res.Resources resources, int id) { return new PointerIcon(-1); }
    public boolean equals(Object other) { return other instanceof PointerIcon && ((PointerIcon) other).type == type; }
    public int hashCode() { return type; }
}
