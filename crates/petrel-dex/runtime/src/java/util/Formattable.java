// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public interface Formattable {
    void formatTo(Formatter out, int flags, int width, int places);
}
