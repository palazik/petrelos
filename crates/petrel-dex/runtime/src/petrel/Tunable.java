// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

/** Something whose values an animation can set by name without looking for methods. */
public interface Tunable {
    void petrelTune(String name, float value);
    void petrelTune(String name, int value);
    void petrelTune(String name, Object value);
    /** What it is now, or null if there is no such value. */
    Object petrelTuned(String name);
}
