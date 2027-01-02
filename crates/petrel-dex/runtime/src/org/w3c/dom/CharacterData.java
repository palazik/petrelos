// SPDX-License-Identifier: GPL-3.0-or-later
package org.w3c.dom;

public interface CharacterData extends Node {
    String getData();
    void setData(String value);
    int getLength();
    String substringData(int index, int count);
    void appendData(String name);
    void insertData(int index, String name);
    void deleteData(int index, int count);
    void replaceData(int index, int count, String name);
}
