// SPDX-License-Identifier: GPL-3.0-or-later
package org.w3c.dom;

public interface DOMConfiguration {
    void setParameter(String value, Object value2);
    Object getParameter(String name);
    boolean canSetParameter(String name, Object value);
    DOMStringList getParameterNames();
}
