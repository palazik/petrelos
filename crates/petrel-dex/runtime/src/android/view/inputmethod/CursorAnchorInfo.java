// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.inputmethod;

import android.graphics.Matrix;
import android.graphics.RectF;
import android.os.Parcel;
import android.os.Parcelable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.TreeMap;

/** Where the cursor of an editor is, and the signs around it. */
public final class CursorAnchorInfo implements Parcelable {
    public static final int FLAG_HAS_VISIBLE_REGION = 1, FLAG_HAS_INVISIBLE_REGION = 2, FLAG_IS_RTL = 4;
    public static final Creator<CursorAnchorInfo> CREATOR = new Creator<CursorAnchorInfo>() {
        public CursorAnchorInfo createFromParcel(Parcel in) { return new CursorAnchorInfo(in); }
        public CursorAnchorInfo[] newArray(int size) { return new CursorAnchorInfo[size]; }
    };

    /** It never changes after it is made, so a parcel can carry these as they are. */
    private final Object[] all;
    private CursorAnchorInfo(Object... all) { this.all = all; }
    public CursorAnchorInfo(Parcel in) { all = (Object[]) in.readValue(null); }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(all); }

    public int getSelectionStart() { return (int) all[0]; }
    public int getSelectionEnd() { return (int) all[1]; }
    public int getComposingTextStart() { return (int) all[2]; }
    public CharSequence getComposingText() { return (CharSequence) all[3]; }
    private float marker(int i) { return ((float[]) all[4])[i]; }
    public float getInsertionMarkerHorizontal() { return marker(0); }
    public float getInsertionMarkerTop() { return marker(1); }
    public float getInsertionMarkerBaseline() { return marker(2); }
    public float getInsertionMarkerBottom() { return marker(3); }
    public int getInsertionMarkerFlags() { return (int) all[5]; }
    private TreeMap<Integer, RectF> places() { return (TreeMap<Integer, RectF>) all[6]; }
    private TreeMap<Integer, Integer> flags() { return (TreeMap<Integer, Integer>) all[7]; }
    public RectF getCharacterBounds(int index) { return places().get(index); }
    public int getCharacterBoundsFlags(int index) { Integer out = flags().get(index); return out == null ? 0 : out; }
    public Matrix getMatrix() { return new Matrix((Matrix) all[8]); }
    public EditorBoundsInfo getEditorBoundsInfo() { return (EditorBoundsInfo) all[9]; }
    public List<RectF> getVisibleLineBounds() { return (List<RectF>) all[10]; }

    public boolean equals(Object other) {
        if (!(other instanceof CursorAnchorInfo)) return false;
        Object[] its = ((CursorAnchorInfo) other).all;
        for (int i = 0; i < all.length; i++) {
            if (i == 3 ? !Objects.equals(String.valueOf(all[3]), String.valueOf(its[3])) : !Objects.deepEquals(all[i], its[i])) return false;
        }
        return true;
    }

    public int hashCode() { return Objects.hash(all[0], all[1], all[2], String.valueOf(all[3]), Arrays.hashCode((float[]) all[4])); }
    public String toString() { return "CursorAnchorInfo{mSelection=" + all[0] + "," + all[1] + " mComposingTextStart=" + all[2] + " mComposingText=" + all[3] + " mInsertionMarker=" + Arrays.toString((float[]) all[4]) + "}"; }

    public static final class Builder {
        private int start, end, composing, flags;
        private CharSequence text;
        private float[] marker;
        private TreeMap<Integer, RectF> places;
        private TreeMap<Integer, Integer> marks;
        private Matrix matrix;
        private EditorBoundsInfo editor;
        private List<RectF> lines;
        public Builder() { reset(); }

        public void reset() {
            start = end = composing = -1;
            flags = 0;
            text = null;
            marker = new float[] {Float.NaN, Float.NaN, Float.NaN, Float.NaN};
            places = new TreeMap<>();
            marks = new TreeMap<>();
            matrix = null;
            editor = null;
            lines = new ArrayList<>();
        }

        public Builder setSelectionRange(int start, int end) { this.start = start; this.end = end; return this; }
        public Builder setComposingText(int start, CharSequence text) { composing = start; this.text = text == null ? null : new android.text.SpannedString(text); return this; }
        public Builder setInsertionMarkerLocation(float x, float top, float line, float bottom, int flags) { marker = new float[] {x, top, line, bottom}; this.flags = flags; return this; }
        public Builder setMatrix(Matrix matrix) { this.matrix = new Matrix(matrix); return this; }
        public Builder setEditorBoundsInfo(EditorBoundsInfo bounds) { editor = bounds; return this; }
        public Builder addVisibleLineBounds(float left, float top, float right, float bottom) { lines.add(new RectF(left, top, right, bottom)); return this; }
        public Builder clearVisibleLineBounds() { lines.clear(); return this; }

        public Builder addCharacterBounds(int index, float left, float top, float right, float bottom, int flags) {
            if (index < 0) throw new IllegalArgumentException("index must not be a negative integer.");
            places.put(index, new RectF(left, top, right, bottom));
            marks.put(index, flags);
            return this;
        }

        public CursorAnchorInfo build() {
            boolean placed = !places.isEmpty() || !lines.isEmpty();
            for (float one : marker) placed |= !Float.isNaN(one);
            if (matrix == null && placed) throw new IllegalArgumentException("Coordinate transformation matrix is required when positional parameters are specified.");
            return new CursorAnchorInfo(start, end, composing, text, marker.clone(), flags, new TreeMap<>(places), new TreeMap<>(marks),
                matrix == null ? new Matrix() : matrix, editor, Collections.unmodifiableList(new ArrayList<>(lines)));
        }
    }
}
