// SPDX-License-Identifier: GPL-3.0-or-later
package android.media;

public class Ringtone {
    Ringtone() {}
    public void play() {}
    public void stop() {}
    public boolean isPlaying() { return false; }
    public String getTitle(android.content.Context context) { return "Silent"; }
    public void setStreamType(int type) {}
    public void setAudioAttributes(AudioAttributes attributes) {}
    public void setLooping(boolean on) {}
    public void setVolume(float volume) {}
}
