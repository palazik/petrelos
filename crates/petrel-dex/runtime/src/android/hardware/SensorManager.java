// SPDX-License-Identifier: GPL-3.0-or-later
package android.hardware;

import android.os.Handler;
import java.util.Collections;
import java.util.List;

/** The sensors of the phone. PetrelOS does not start them yet, so the list is empty, as on a device without them. */
public class SensorManager {
    public static final int SENSOR_ORIENTATION = 1, SENSOR_ACCELEROMETER = 2, SENSOR_TEMPERATURE = 4,
        SENSOR_MAGNETIC_FIELD = 8, SENSOR_LIGHT = 16, SENSOR_PROXIMITY = 32, SENSOR_TRICORDER = 64,
        SENSOR_ORIENTATION_RAW = 128, SENSOR_ALL = 127, SENSOR_MIN = 1, SENSOR_MAX = 64, SENSOR_DELAY_FASTEST = 0,
        SENSOR_DELAY_GAME = 1, SENSOR_DELAY_UI = 2, SENSOR_DELAY_NORMAL = 3, SENSOR_STATUS_NO_CONTACT = -1,
        SENSOR_STATUS_UNRELIABLE = 0, SENSOR_STATUS_ACCURACY_LOW = 1, SENSOR_STATUS_ACCURACY_MEDIUM = 2,
        SENSOR_STATUS_ACCURACY_HIGH = 3, AXIS_X = 1, AXIS_Y = 2, AXIS_Z = 3, AXIS_MINUS_X = 129, AXIS_MINUS_Y = 130,
        AXIS_MINUS_Z = 131;
    public static final float STANDARD_GRAVITY = 9.80665f, GRAVITY_EARTH = 9.80665f, MAGNETIC_FIELD_EARTH_MAX = 60, MAGNETIC_FIELD_EARTH_MIN = 30, PRESSURE_STANDARD_ATMOSPHERE = 1013.25f;
    SensorManager() {}
    public List<Sensor> getSensorList(int type) { return Collections.emptyList(); }
    public List<Sensor> getDynamicSensorList(int type) { return Collections.emptyList(); }
    public Sensor getDefaultSensor(int type) { return null; }
    public Sensor getDefaultSensor(int type, boolean wakeUp) { return null; }

    public static float getAltitude(float base, float pressure) { return 44330 * (1 - (float) Math.pow(pressure / base, 1 / 5.255)); }

    public static float[] getOrientation(float[] r, float[] out) {
        int n = r.length == 9 ? 3 : 4;
        out[0] = (float) Math.atan2(r[1], r[n + 1]);
        out[1] = (float) Math.asin(-r[2 * n + 1]);
        out[2] = (float) Math.atan2(-r[2 * n], r[2 * n + 2]);
        return out;
    }

    /** From how the phone pulls down and where north is: a turn of the phone. */
    public static boolean getRotationMatrix(float[] r, float[] tilt, float[] gravity, float[] magnetic) {
        float ax = gravity[0], ay = gravity[1], az = gravity[2], ex = magnetic[0], ey = magnetic[1], ez = magnetic[2];
        float hx = ey * az - ez * ay, hy = ez * ax - ex * az, hz = ex * ay - ey * ax, h = (float) Math.sqrt(hx * hx + hy * hy + hz * hz), a = (float) Math.sqrt(ax * ax + ay * ay + az * az);
        if (h < 0.1f || a < 0.98f) return false;
        hx /= h; hy /= h; hz /= h;
        ax /= a; ay /= a; az /= a;
        float[] rows = {hx, hy, hz, ay * hz - az * hy, az * hx - ax * hz, ax * hy - ay * hx, ax, ay, az};
        fill(r, rows);
        return true;
    }

    private static void fill(float[] r, float[] rows) {
        if (r == null) return;
        if (r.length == 9) {
            System.arraycopy(rows, 0, r, 0, 9);
            return;
        }
        for (int i = 0; i < 16; i++) r[i] = i == 15 ? 1 : i % 4 == 3 || i > 11 ? 0 : rows[i / 4 * 3 + i % 4];
    }

    public static void getRotationMatrixFromVector(float[] r, float[] v) {
        float x = v[0], y = v[1], z = v[2], w = v.length > 3 ? v[3] : (float) Math.sqrt(Math.max(0, 1 - x * x - y * y - z * z));
        fill(r, new float[] {1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w), 2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w),
            2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)});
    }

    protected java.util.List<android.hardware.Sensor> getFullSensorList() { return null; }
    protected java.util.List<android.hardware.Sensor> getFullDynamicSensorList() { return null; }
    public int getSensors() { return 0; }
    public android.hardware.Sensor getSensorByHandle(int a) { return null; }
    public boolean isDynamicSensorDiscoverySupported() { return false; }
    public static float getInclination(float[] a) { return 0; }
    public static boolean remapCoordinateSystem(float[] a, int b, int c, float[] d) { return false; }
    public static void getAngleChange(float[] a, float[] b, float[] c) {}
    public static void getQuaternionFromVector(float[] a, float[] b) {}
    public boolean initDataInjection(boolean a) { return false; }
    public boolean initDataInjection(boolean a, int b) { return false; }
    protected boolean initDataInjectionImpl(boolean a, int b) { return false; }

    // There are no sensors, so nobody can listen to one.
    public boolean registerListener(SensorEventListener one, Sensor sensor, int every) { return false; }
    public boolean registerListener(SensorEventListener one, Sensor sensor, int every, int latest) { return false; }
    public boolean registerListener(SensorEventListener one, Sensor sensor, int every, android.os.Handler on) { return false; }
    public boolean registerListener(SensorEventListener one, Sensor sensor, int every, int latest, android.os.Handler on) { return false; }
    public void unregisterListener(SensorEventListener one) {}
    public void unregisterListener(SensorEventListener one, Sensor sensor) {}
    public boolean flush(SensorEventListener one) { return false; }
    public boolean requestTriggerSensor(TriggerEventListener one, Sensor sensor) { return false; }
    public boolean cancelTriggerSensor(TriggerEventListener one, Sensor sensor) { return false; }
}
