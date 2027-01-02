// SPDX-License-Identifier: GPL-3.0-or-later
package java.text;

public class FieldPosition {
    private final int field;
    private int begin, end;

    private final Format.Field attribute;

    public FieldPosition(int field) { this(null, field); }
    public FieldPosition(Format.Field attribute) { this(attribute, -1); }

    public FieldPosition(Format.Field attribute, int field) {
        this.attribute = attribute;
        this.field = field;
    }

    public Format.Field getFieldAttribute() { return attribute; }
    public int getField() { return field; }
    public int getBeginIndex() { return begin; }
    public int getEndIndex() { return end; }
    public void setBeginIndex(int begin) { this.begin = begin; }
    public void setEndIndex(int end) { this.end = end; }
}
