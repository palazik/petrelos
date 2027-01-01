// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.content.ClipData;
import android.content.ClipDescription;
import android.os.Parcel;
import android.os.Parcelable;

public class DragEvent implements Parcelable {
    public static final int ACTION_DRAG_STARTED = 1, ACTION_DRAG_LOCATION = 2, ACTION_DROP = 3, ACTION_DRAG_ENDED = 4,
        ACTION_DRAG_ENTERED = 5, ACTION_DRAG_EXITED = 6;
    public static final Creator<DragEvent> CREATOR = new Creator<DragEvent>() {
        public DragEvent createFromParcel(Parcel in) { return new DragEvent(0, 0, 0, null, null, false); }
        public DragEvent[] newArray(int size) { return new DragEvent[size]; }
    };

    private final int action;
    private float x, y;
    private final ClipData data;
    private final Object local;
    private final boolean result;

    public DragEvent(int action, float x, float y, ClipData data, Object local, boolean result) {
        this.action = action;
        this.x = x;
        this.y = y;
        this.data = data;
        this.local = local;
        this.result = result;
    }

    void petrelMove(float dx, float dy) {
        x += dx;
        y += dy;
    }

    public int getAction() { return action; }
    public float getX() { return x; }
    public float getY() { return y; }
    public ClipData getClipData() { return action == ACTION_DROP ? data : null; }
    public ClipDescription getClipDescription() { return data == null ? null : data.getDescription(); }
    public Object getLocalState() { return local; }
    public boolean getResult() { return result; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) {}
}
