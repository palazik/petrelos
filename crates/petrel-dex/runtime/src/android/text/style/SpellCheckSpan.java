// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.os.Parcel;
import android.text.ParcelableSpan;

public class SpellCheckSpan implements ParcelableSpan {
    private boolean running;

    public SpellCheckSpan() {}

    public SpellCheckSpan(Parcel in) {
        running = in.readInt() != 0;
    }

    public void setSpellCheckInProgress(boolean on) { running = on; }
    public boolean isSpellCheckInProgress() { return running; }
    public int getSpanTypeId() { return 20; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeInt(running ? 1 : 0); }
}
