// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import java.lang.reflect.GenericArrayType;
import java.lang.reflect.GenericDeclaration;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.lang.reflect.WildcardType;
import java.util.ArrayList;
import java.util.Arrays;

/** Reads types as the compiler writes them for generic code. */
final class Signature {
    private final String text;
    private final GenericDeclaration owner;
    private int at;

    Signature(String text, GenericDeclaration owner) {
        this.text = text;
        this.owner = owner;
    }

    private static final class Filled implements ParameterizedType {
        final Class<?> raw;
        final Type[] args;

        Filled(Class<?> raw, Type[] args) {
            this.raw = raw;
            this.args = args;
        }

        public Type[] getActualTypeArguments() { return args.clone(); }
        public Type getRawType() { return raw; }
        public Type getOwnerType() { return raw.getDeclaringClass(); }
        public int hashCode() { return Arrays.hashCode(args) ^ raw.hashCode(); }

        public boolean equals(Object other) {
            if (!(other instanceof ParameterizedType)) return false;
            ParameterizedType type = (ParameterizedType) other;
            return type.getRawType() == raw && Arrays.equals(type.getActualTypeArguments(), args);
        }

        public String toString() {
            StringBuilder out = new StringBuilder(raw.getName()).append('<');
            for (int i = 0; i < args.length; i++) out.append(i > 0 ? ", " : "").append(args[i].getTypeName());
            return out.append('>').toString();
        }
    }

    private static final class List implements GenericArrayType {
        final Type part;

        List(Type part) {
            this.part = part;
        }

        public Type getGenericComponentType() { return part; }
        public int hashCode() { return part.hashCode(); }
        public String toString() { return part.getTypeName() + "[]"; }

        public boolean equals(Object other) {
            return other instanceof GenericArrayType && ((GenericArrayType) other).getGenericComponentType().equals(part);
        }
    }

    private static final class Any implements WildcardType {
        final Type[] upper, lower;

        Any(Type upper, Type lower) {
            this.upper = new Type[] {upper};
            this.lower = lower == null ? new Type[0] : new Type[] {lower};
        }

        public Type[] getUpperBounds() { return upper.clone(); }
        public Type[] getLowerBounds() { return lower.clone(); }
        public int hashCode() { return Arrays.hashCode(upper) ^ Arrays.hashCode(lower); }

        public boolean equals(Object other) {
            return other instanceof WildcardType && Arrays.equals(((WildcardType) other).getUpperBounds(), upper)
                && Arrays.equals(((WildcardType) other).getLowerBounds(), lower);
        }

        public String toString() {
            if (lower.length > 0) return "? super " + lower[0].getTypeName();
            return upper[0] == Object.class ? "?" : "? extends " + upper[0].getTypeName();
        }
    }

    private static final class Variable implements TypeVariable<GenericDeclaration> {
        final String name;
        final GenericDeclaration owner;
        Type[] bounds = {Object.class};

        Variable(String name, GenericDeclaration owner) {
            this.name = name;
            this.owner = owner;
        }

        public Type[] getBounds() { return bounds.clone(); }
        public GenericDeclaration getGenericDeclaration() { return owner; }
        public String getName() { return name; }
        public String toString() { return name; }
        public int hashCode() { return name.hashCode(); }

        public boolean equals(Object other) {
            return other instanceof TypeVariable && ((TypeVariable<?>) other).getName().equals(name)
                && ((TypeVariable<?>) other).getGenericDeclaration().equals(owner);
        }
    }

    Type type() {
        char c = text.charAt(at++);
        if (c == '[') {
            Type part = type();
            return part instanceof Class ? Members.newArray((Class<?>) part, 0).getClass() : new List(part);
        }
        if (c == 'T') {
            int end = text.indexOf(';', at);
            String name = text.substring(at, end);
            at = end + 1;
            return new Variable(name, owner);
        }
        if (c != 'L') return Members.type(String.valueOf(c));
        StringBuilder name = new StringBuilder("L");
        Type[] args = null;
        while ((c = text.charAt(at++)) != ';') {
            if (c == '<') args = arguments();
            else name.append(c == '.' ? '$' : c);
        }
        Class<?> raw = Members.type(name.append(';').toString());
        return args == null ? raw : new Filled(raw, args);
    }

    private Type[] arguments() {
        ArrayList<Type> out = new ArrayList<>();
        while (text.charAt(at) != '>') {
            char c = text.charAt(at);
            if (c == '*') {
                at++;
                out.add(new Any(Object.class, null));
            } else if (c == '+') {
                at++;
                out.add(new Any(type(), null));
            } else if (c == '-') {
                at++;
                out.add(new Any(Object.class, type()));
            } else {
                out.add(type());
            }
        }
        at++;
        return out.toArray(new Type[0]);
    }

    TypeVariable<?>[] variables() {
        ArrayList<TypeVariable<?>> out = new ArrayList<>();
        if (text.charAt(0) != '<') return new TypeVariable<?>[0];
        at = 1;
        while (text.charAt(at) != '>') {
            int end = text.indexOf(':', at);
            Variable one = new Variable(text.substring(at, end), owner);
            at = end;
            ArrayList<Type> bounds = new ArrayList<>();
            while (text.charAt(at) == ':') {
                at++;
                if (text.charAt(at) != ':') bounds.add(type());
            }
            one.bounds = bounds.toArray(new Type[0]);
            out.add(one);
        }
        at++;
        return out.toArray(new TypeVariable<?>[0]);
    }

    Type[] supertypes() {
        variables();
        ArrayList<Type> out = new ArrayList<>();
        while (at < text.length()) out.add(type());
        return out.toArray(new Type[0]);
    }

    Type[] method() {
        variables();
        ArrayList<Type> out = new ArrayList<>();
        at++;
        while (text.charAt(at) != ')') out.add(type());
        at++;
        out.add(type());
        return out.toArray(new Type[0]);
    }
}
