// SPDX-License-Identifier: GPL-3.0-or-later
package android.hardware.camera2;

import android.os.Handler;

/** There is no camera yet. */
public final class CameraManager {
    public abstract static class TorchCallback {
        public void onTorchModeUnavailable(String id) {}
        public void onTorchModeChanged(String id, boolean on) {}
    }

    public abstract static class AvailabilityCallback {
        public void onCameraAvailable(String id) {}
        public void onCameraUnavailable(String id) {}
    }

    CameraManager() {}
    public String[] getCameraIdList() throws CameraAccessException { return new String[0]; }
    public void setTorchMode(String id, boolean on) throws CameraAccessException { throw new IllegalArgumentException("There is no camera here"); }
    public void registerTorchCallback(TorchCallback one, Handler handler) {}
    public void unregisterTorchCallback(TorchCallback one) {}
    public void registerAvailabilityCallback(AvailabilityCallback one, Handler handler) {}
    public void unregisterAvailabilityCallback(AvailabilityCallback one) {}
}
