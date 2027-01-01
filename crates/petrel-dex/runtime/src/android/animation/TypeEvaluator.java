// SPDX-License-Identifier: GPL-3.0-or-later
package android.animation;

public interface TypeEvaluator<T> {
    T evaluate(float part, T from, T to);
}
