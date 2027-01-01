// SPDX-License-Identifier: GPL-3.0-or-later
package android.media;

public abstract class VolumeProvider {
    public static final int VOLUME_CONTROL_FIXED = 0, VOLUME_CONTROL_RELATIVE = 1, VOLUME_CONTROL_ABSOLUTE = 2;
    private final int control, most;
    private int now;
    public VolumeProvider(int control, int most, int now) { this.control = control; this.most = most; this.now = now; }
    public VolumeProvider(int control, int most, int now, String id) { this(control, most, now); }
    public final int getVolumeControl() { return control; }
    public final int getMaxVolume() { return most; }
    public final int getCurrentVolume() { return now; }
    public final void setCurrentVolume(int volume) { now = volume; }
    public void onSetVolumeTo(int volume) {}
    public void onAdjustVolume(int way) {}
}
