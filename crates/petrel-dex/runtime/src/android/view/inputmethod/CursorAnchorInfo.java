// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.inputmethod;

public final class CursorAnchorInfo {
    public static final int FLAG_HAS_VISIBLE_REGION = 1, FLAG_HAS_INVISIBLE_REGION = 2, FLAG_IS_RTL = 4;
    private CursorAnchorInfo() {}

    /** Nobody asks where the cursor is, so this is only there to be made. */
    public static final class Builder {
        public Builder setSelectionRange(int start, int end) { return this; }
        public Builder setComposingText(int start, CharSequence text) { return this; }
        public Builder setInsertionMarkerLocation(float x, float top, float line, float bottom, int flags) { return this; }
        public Builder addCharacterBounds(int index, float left, float top, float right, float bottom, int flags) { return this; }
        public Builder setMatrix(android.graphics.Matrix matrix) { return this; }
        public CursorAnchorInfo build() { return new CursorAnchorInfo(); }
        public void reset() {}
    }
}
