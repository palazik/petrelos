// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

/** Turning out of the plane only makes things narrower here: there is no perspective. */
public class Camera {
    private Matrix now = new Matrix();
    private final java.util.ArrayList<Matrix> saved = new java.util.ArrayList<>();

    public void save() { saved.add(new Matrix(now)); }
    public void restore() { now = saved.remove(saved.size() - 1); }
    public void translate(float x, float y, float z) { now.preTranslate(x, -y); }
    public void rotateX(float degrees) { now.preScale(1, (float) Math.cos(Math.toRadians(degrees))); }
    public void rotateY(float degrees) { now.preScale((float) Math.cos(Math.toRadians(degrees)), 1); }
    public void rotateZ(float degrees) { now.preRotate(-degrees); }
    public void setLocation(float x, float y, float z) {}
    public void getMatrix(Matrix out) { out.set(now); }
    public void applyToCanvas(Canvas canvas) { canvas.concat(now); }

    public void rotate(float x, float y, float z) {
        rotateX(x);
        rotateY(y);
        rotateZ(z);
    }
}
