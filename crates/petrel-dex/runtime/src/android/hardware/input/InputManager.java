// SPDX-License-Identifier: GPL-3.0-or-later
package android.hardware.input;

import android.os.Handler;
import android.view.InputDevice;

public final class InputManager {
    public interface InputDeviceListener {
        void onInputDeviceAdded(int id);
        void onInputDeviceRemoved(int id);
        void onInputDeviceChanged(int id);
    }

    InputManager() {}
    public InputDevice getInputDevice(int id) { return InputDevice.getDevice(id); }
    public int[] getInputDeviceIds() { return InputDevice.getDeviceIds(); }
    public void registerInputDeviceListener(InputDeviceListener one, Handler handler) {}
    public void unregisterInputDeviceListener(InputDeviceListener one) {}
    public boolean isStylusPointerIconEnabled() { return false; }
    public float getMaximumObscuringOpacityForTouch() { return 0.8f; }
}
