// SPDX-License-Identifier: GPL-3.0-or-later
package android.animation;

public class FloatEvaluator implements TypeEvaluator<Number> {
    public Float evaluate(float part, Number from, Number to) { return from.floatValue() + part * (to.floatValue() - from.floatValue()); }
}
