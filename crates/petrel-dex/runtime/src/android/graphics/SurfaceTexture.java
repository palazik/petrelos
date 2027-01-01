// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

public class SurfaceTexture {
    public interface OnFrameAvailableListener {
        void onFrameAvailable(SurfaceTexture texture);
    }

    public SurfaceTexture(int name) {}

    public void setDefaultBufferSize(int width, int height) {}
    public void setOnFrameAvailableListener(OnFrameAvailableListener listener) {}
    public void release() {}
}
