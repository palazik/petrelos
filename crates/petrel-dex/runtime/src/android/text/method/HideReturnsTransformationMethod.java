// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.method;

public class HideReturnsTransformationMethod extends ReplacementTransformationMethod {
    private static final char[] ORIGINAL = {'\r'}, REPLACEMENT = {'\ufeff'};
    private static HideReturnsTransformationMethod one;

    protected char[] getOriginal() { return ORIGINAL; }
    protected char[] getReplacement() { return REPLACEMENT; }

    public static HideReturnsTransformationMethod getInstance() {
        if (one == null) one = new HideReturnsTransformationMethod();
        return one;
    }
}
