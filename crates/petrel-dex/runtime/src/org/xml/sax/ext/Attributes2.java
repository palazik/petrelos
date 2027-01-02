// SPDX-License-Identifier: GPL-3.0-or-later
package org.xml.sax.ext;

public interface Attributes2 extends org.xml.sax.Attributes {
    boolean isDeclared(int index);
    boolean isDeclared(String name);
    boolean isDeclared(String name, String value);
    boolean isSpecified(int index);
    boolean isSpecified(String name, String value);
    boolean isSpecified(String name);
}
