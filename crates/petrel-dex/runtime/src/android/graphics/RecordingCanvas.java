// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

/** What a {@link RenderNode} is drawn with. */
public final class RecordingCanvas extends Canvas {
    RecordingCanvas(int width, int height) {
        petrelStart(width, height);
    }

    public void setBitmap(Bitmap bitmap) { throw new UnsupportedOperationException(); }
    public boolean isHardwareAccelerated() { return true; }
    public boolean isOpaque() { return false; }
    public void setDensity(int density) {}
}
