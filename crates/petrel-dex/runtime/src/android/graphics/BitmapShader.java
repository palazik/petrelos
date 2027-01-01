// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

public class BitmapShader extends Shader {
    private final Bitmap bitmap;
    private final TileMode x, y;

    public BitmapShader(Bitmap bitmap, TileMode x, TileMode y) {
        this.bitmap = bitmap;
        this.x = x;
        this.y = y;
    }

    int[] make() { return build(4, x, y, 0, 0, 0, 0, new int[0], null); }
    petrel.Peer picture() { return bitmap.petrel; }
}
