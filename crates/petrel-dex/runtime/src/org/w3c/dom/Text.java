// SPDX-License-Identifier: GPL-3.0-or-later
package org.w3c.dom;

public interface Text extends CharacterData {
    Text splitText(int index);
    boolean isElementContentWhitespace();
    String getWholeText();
    Text replaceWholeText(String name);
}
