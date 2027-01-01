// SPDX-License-Identifier: GPL-3.0-or-later
package android.media;

public abstract class AudioDeviceCallback {
    public void onAudioDevicesAdded(AudioDeviceInfo[] all) {}
    public void onAudioDevicesRemoved(AudioDeviceInfo[] all) {}
}
