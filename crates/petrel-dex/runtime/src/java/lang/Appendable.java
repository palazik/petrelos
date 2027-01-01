// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

public interface Appendable {
    Appendable append(CharSequence text) throws java.io.IOException;
    Appendable append(CharSequence text, int start, int end) throws java.io.IOException;
    Appendable append(char letter) throws java.io.IOException;
}
