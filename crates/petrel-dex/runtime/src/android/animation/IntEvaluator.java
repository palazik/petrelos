// SPDX-License-Identifier: GPL-3.0-or-later
package android.animation;

public class IntEvaluator implements TypeEvaluator<Integer> {
    public Integer evaluate(float part, Integer from, Integer to) { return (int) (from + part * (to - from)); }
}
