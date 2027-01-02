// SPDX-License-Identifier: GPL-3.0-or-later
package org.w3c.dom;

public interface TypeInfo {
    int DERIVATION_RESTRICTION = 1, DERIVATION_EXTENSION = 2, DERIVATION_UNION = 4, DERIVATION_LIST = 8;
    String getTypeName();
    String getTypeNamespace();
    boolean isDerivedFrom(String name, String value, int index);
}
