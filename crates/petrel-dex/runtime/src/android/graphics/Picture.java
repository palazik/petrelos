// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

import petrel.Draw;
import petrel.Peer;

/** Remembers what was drawn. */
public class Picture {
    private Peer peer;
    private int width, height;

    public Picture() {}

    public Picture(Picture other) {
        peer = other.peer;
        width = other.width;
        height = other.height;
    }

    public Canvas beginRecording(int width, int height) {
        this.width = width;
        this.height = height;
        peer = Draw.tape(width, height);
        return Canvas.petrelOn(peer, width, height);
    }

    public void endRecording() {}
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public void draw(Canvas canvas) {
        RenderNode.petrelSettle();
        if (peer != null) Draw.play(canvas.petrel, peer);
    }
}
