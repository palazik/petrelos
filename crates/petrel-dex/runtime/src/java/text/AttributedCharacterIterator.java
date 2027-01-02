// SPDX-License-Identifier: GPL-3.0-or-later
package java.text;

import java.util.Map;
import java.util.Set;

/** Goes through a text whose parts have attributes. */
public interface AttributedCharacterIterator extends CharacterIterator {
    class Attribute implements java.io.Serializable {
        public static final Attribute LANGUAGE = new Attribute("language"), READING = new Attribute("reading"),
            INPUT_METHOD_SEGMENT = new Attribute("input_method_segment");
        private final String name;

        protected Attribute(String name) {
            this.name = name;
        }

        public final boolean equals(Object other) { return super.equals(other); }
        public final int hashCode() { return super.hashCode(); }
        public String toString() { return getClass().getName() + "(" + name + ")"; }
        protected String getName() { return name; }
    }

    int getRunStart();
    int getRunStart(Attribute one);
    int getRunStart(Set<? extends Attribute> some);
    int getRunLimit();
    int getRunLimit(Attribute one);
    int getRunLimit(Set<? extends Attribute> some);
    Map<Attribute, Object> getAttributes();
    Object getAttribute(Attribute one);
    Set<Attribute> getAllAttributeKeys();
}
