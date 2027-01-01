// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.method;

public class SingleLineTransformationMethod extends ReplacementTransformationMethod {
    private static final char[] ORIGINAL = {'\n', '\r'}, REPLACEMENT = {' ', '\ufeff'};
    private static SingleLineTransformationMethod one;

    protected char[] getOriginal() { return ORIGINAL; }
    protected char[] getReplacement() { return REPLACEMENT; }

    public static SingleLineTransformationMethod getInstance() {
        if (one == null) one = new SingleLineTransformationMethod();
        return one;
    }
}
