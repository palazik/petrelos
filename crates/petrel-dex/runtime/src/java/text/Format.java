// SPDX-License-Identifier: GPL-3.0-or-later
package java.text;

public abstract class Format implements java.io.Serializable, Cloneable {
    public static class Field extends AttributedCharacterIterator.Attribute { protected Field(String name) { super(name); } }

    protected Format() {}

    public AttributedCharacterIterator formatToCharacterIterator(Object value) { return new AttributedString(format(value)).getIterator(); }

    public abstract StringBuffer format(Object value, StringBuffer out, FieldPosition place);
    public abstract Object parseObject(String text, ParsePosition place);
    public final String format(Object value) { return format(value, new StringBuffer(), new FieldPosition(0)).toString(); }

    public Object parseObject(String text) throws ParseException {
        ParsePosition place = new ParsePosition(0);
        Object value = parseObject(text, place);
        if (place.index == 0) throw new ParseException("Unparseable: \"" + text + "\"", place.error);
        return value;
    }

    public Object clone() {
        try {
            return super.clone();
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e);
        }
    }
}
