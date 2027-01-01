// SPDX-License-Identifier: GPL-3.0-or-later
package android.media;

public class ToneGenerator {
    public static final int MAX_VOLUME = 100, MIN_VOLUME = 0, TONE_DTMF_0 = 0, TONE_DTMF_1 = 1, TONE_DTMF_9 = 9, TONE_SUP_DIAL = 16, TONE_PROP_BEEP = 24, TONE_PROP_ACK = 25, TONE_PROP_NACK = 26, TONE_PROP_PROMPT = 27,
        TONE_PROP_BEEP2 = 28, TONE_CDMA_ALERT_CALL_GUARD = 93, TONE_CDMA_ABBR_ALERT = 97, TONE_CDMA_PIP = 44;
    public ToneGenerator(int stream, int volume) {}
    public boolean startTone(int tone) { return false; }
    public boolean startTone(int tone, int millis) { return false; }
    public void stopTone() {}
    public void release() {}
    public final int getAudioSessionId() { return 1; }
}
