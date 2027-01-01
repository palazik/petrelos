// SPDX-License-Identifier: GPL-3.0-or-later
package java.text;

public class ParsePosition {
    int index, error = -1;

    public ParsePosition(int index) {
        this.index = index;
    }

    public int getIndex() { return index; }
    public void setIndex(int index) { this.index = index; }
    public int getErrorIndex() { return error; }
    public void setErrorIndex(int index) { error = index; }
}
