// SPDX-License-Identifier: GPL-3.0-or-later
package android.hardware;

/** The camera does not work in PetrelOS yet. Apps are told that there is none. */
public class Camera {
    Camera() {}
    public static int getNumberOfCameras() { return 0; }
    public static Camera open() { return null; }
    public static Camera open(int id) { throw new RuntimeException("Fail to connect to camera service"); }
}
