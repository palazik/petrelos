// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

/** Only the first of the two is seen. */
public class ComposeShader extends Shader {
    private final Shader first;

    public ComposeShader(Shader a, Shader b, Xfermode mode) {
        first = a;
    }

    public ComposeShader(Shader a, Shader b, PorterDuff.Mode mode) {
        first = a;
    }

    int[] make() { return first.spec().clone(); }
    petrel.Peer picture() { return first.picture(); }
}
