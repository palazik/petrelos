// SPDX-License-Identifier: GPL-3.0-or-later
package android.hardware;

public abstract class SensorEventCallback implements SensorEventListener2 {
    public void onSensorChanged(SensorEvent event) {}
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}
    public void onFlushCompleted(Sensor sensor) {}
}
