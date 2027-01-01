// SPDX-License-Identifier: GPL-3.0-or-later
package android.media;

public final class PlaybackParams {
    private float speed = 1, pitch = 1;
    public PlaybackParams allowDefaults() { return this; }
    public PlaybackParams setSpeed(float speed) { this.speed = speed; return this; }
    public PlaybackParams setPitch(float pitch) { this.pitch = pitch; return this; }
    public PlaybackParams setAudioFallbackMode(int mode) { return this; }
    public float getSpeed() { return speed; }
    public float getPitch() { return pitch; }
}
