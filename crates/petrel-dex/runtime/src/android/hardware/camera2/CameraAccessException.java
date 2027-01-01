// SPDX-License-Identifier: GPL-3.0-or-later
package android.hardware.camera2;

public class CameraAccessException extends android.util.AndroidException {
    public static final int CAMERA_IN_USE = 4, MAX_CAMERAS_IN_USE = 5, CAMERA_DISABLED = 1, CAMERA_DISCONNECTED = 2,
        CAMERA_ERROR = 3, CAMERA_DEPRECATED_HAL = 1000;
    private final int reason;
    public CameraAccessException(int reason) { this.reason = reason; }
    public CameraAccessException(int reason, String text) { super(text); this.reason = reason; }
    public final int getReason() { return reason; }
}
