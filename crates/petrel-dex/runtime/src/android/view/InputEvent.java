// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.os.Parcel;
import android.os.Parcelable;

public abstract class InputEvent implements Parcelable {
    InputEvent() {}
    public abstract int getDeviceId();
    public abstract int getSource();
    public abstract long getEventTime();
    public final InputDevice getDevice() { return InputDevice.getDevice(getDeviceId()); }
    public boolean isFromSource(int source) { return (getSource() & source) == source; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) {}
}
