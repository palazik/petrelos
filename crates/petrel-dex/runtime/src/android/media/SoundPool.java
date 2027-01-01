// SPDX-License-Identifier: GPL-3.0-or-later
package android.media;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import java.io.FileDescriptor;

/** Short sounds. Nothing is heard yet: loading gives 0, which means that it did not work. */
public class SoundPool {
    public interface OnLoadCompleteListener { void onLoadComplete(SoundPool pool, int id, int status); }

    public static class Builder {
        public SoundPool build() { return new SoundPool(1, AudioManager.STREAM_MUSIC, 0); }
        public Builder setMaxStreams(int most) { return this; }
        public Builder setAudioAttributes(AudioAttributes attributes) { return this; }
    }

    public SoundPool(int most, int stream, int quality) {}
    public int load(String path, int priority) { return 0; }
    public int load(Context context, int id, int priority) { return 0; }
    public int load(AssetFileDescriptor file, int priority) { return 0; }
    public int load(FileDescriptor file, long from, long length, int priority) { return 0; }
    public boolean unload(int id) { return false; }
    public int play(int id, float left, float right, int priority, int loop, float rate) { return 0; }
    public void pause(int stream) {}
    public void resume(int stream) {}
    public void stop(int stream) {}
    public void autoPause() {}
    public void autoResume() {}
    public void setVolume(int stream, float left, float right) {}
    public void setPriority(int stream, int priority) {}
    public void setLoop(int stream, int loop) {}
    public void setRate(int stream, float rate) {}
    public void setOnLoadCompleteListener(OnLoadCompleteListener one) {}
    public void release() {}
}
