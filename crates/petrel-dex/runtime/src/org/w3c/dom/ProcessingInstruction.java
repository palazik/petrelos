// SPDX-License-Identifier: GPL-3.0-or-later
package org.w3c.dom;

public interface ProcessingInstruction extends Node {
    String getTarget();
    String getData();
    void setData(String value);
}
