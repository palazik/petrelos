// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.inputmethod;

import android.graphics.RectF;
import android.os.Parcel;
import android.os.Parcelable;
import java.util.Objects;

/** Where an editor is, and where a pen may write for it. */
public final class EditorBoundsInfo implements Parcelable {
    public static final Creator<EditorBoundsInfo> CREATOR = new Creator<EditorBoundsInfo>() {
        public EditorBoundsInfo createFromParcel(Parcel in) { return new EditorBoundsInfo((RectF) in.readValue(null), (RectF) in.readValue(null)); }
        public EditorBoundsInfo[] newArray(int size) { return new EditorBoundsInfo[size]; }
    };

    private final RectF editor, pen;
    private EditorBoundsInfo(RectF editor, RectF pen) { this.editor = editor; this.pen = pen; }
    public RectF getEditorBounds() { return editor; }
    public RectF getHandwritingBounds() { return pen; }
    public boolean equals(Object other) { return other instanceof EditorBoundsInfo && Objects.equals(((EditorBoundsInfo) other).editor, editor) && Objects.equals(((EditorBoundsInfo) other).pen, pen); }
    public int hashCode() { return Objects.hash(editor, pen); }
    public String toString() { return "EditorBoundsInfo{mEditorBounds=" + editor + " mHandwritingBounds=" + pen + "}"; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(editor); out.writeValue(pen); }

    public static final class Builder {
        private RectF editor, pen;
        public Builder setEditorBounds(RectF value) { editor = value; return this; }
        public Builder setHandwritingBounds(RectF value) { pen = value; return this; }
        public EditorBoundsInfo build() { return new EditorBoundsInfo(editor, pen); }
    }
}
