// SPDX-License-Identifier: GPL-3.0-or-later
package android.hardware;

public interface SensorEventListener {
    void onSensorChanged(SensorEvent event);
    void onAccuracyChanged(Sensor sensor, int accuracy);
}
