// SPDX-License-Identifier: GPL-3.0-or-later
package android.media;

import android.os.Handler;

public final class AudioFocusRequest {
    public static final class Builder {
        private int gain;
        private AudioManager.OnAudioFocusChangeListener listener;
        private AudioAttributes attributes = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build();
        private boolean ducks, delayed;
        public Builder(int gain) { this.gain = gain; }
        public Builder(AudioFocusRequest from) { gain = from.gain; listener = from.listener; attributes = from.attributes; ducks = from.ducks; delayed = from.delayed; }
        public Builder setFocusGain(int gain) { this.gain = gain; return this; }
        public Builder setOnAudioFocusChangeListener(AudioManager.OnAudioFocusChangeListener one) { listener = one; return this; }
        public Builder setOnAudioFocusChangeListener(AudioManager.OnAudioFocusChangeListener one, Handler handler) { listener = one; return this; }
        public Builder setAudioAttributes(AudioAttributes one) { attributes = one; return this; }
        public Builder setWillPauseWhenDucked(boolean on) { ducks = on; return this; }
        public Builder setAcceptsDelayedFocusGain(boolean on) { delayed = on; return this; }
        public Builder setForceDucking(boolean on) { return this; }
        public AudioFocusRequest build() { return new AudioFocusRequest(this); }
    }

    final AudioManager.OnAudioFocusChangeListener listener;
    private final int gain;
    private final AudioAttributes attributes;
    private final boolean ducks, delayed;
    AudioFocusRequest(Builder from) { gain = from.gain; listener = from.listener; attributes = from.attributes; ducks = from.ducks; delayed = from.delayed; }
    public int getFocusGain() { return gain; }
    public AudioAttributes getAudioAttributes() { return attributes; }
    public boolean willPauseWhenDucked() { return ducks; }
    public boolean acceptsDelayedFocusGain() { return delayed; }
}
