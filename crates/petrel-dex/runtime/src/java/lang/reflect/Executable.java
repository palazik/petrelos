// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang.reflect;

import petrel.Members;

/** A method or a constructor, by the number that the machine has for it. */
public abstract class Executable extends AccessibleObject implements Member, GenericDeclaration {
    protected final int number;
    final String shape;
    private Class<?>[] types;

    Executable(int number) {
        this.number = number;
        shape = Members.methodShape(number);
    }

    public Class<?> getDeclaringClass() { return Members.methodOwner(number); }
    public String getName() { return Members.methodName(number); }
    public int getModifiers() { return Members.methodFlags(number) & 0xffff & ~0xc0; }
    public boolean isSynthetic() { return (Members.methodFlags(number) & 0x1000) != 0; }
    public boolean isVarArgs() { return (Members.methodFlags(number) & 0x80) != 0; }
    public int getParameterCount() { return types().length; }
    public Class<?>[] getParameterTypes() { return types().clone(); }
    public Class<?>[] getExceptionTypes() { return new Class<?>[0]; }
    public TypeVariable<?>[] getTypeParameters() { return new TypeVariable<?>[0]; }

    public java.lang.annotation.Annotation[][] getParameterAnnotations() {
        return new java.lang.annotation.Annotation[types().length][0];
    }

    public Type[] getGenericParameterTypes() {
        Type[] all = Members.methodTypes(this, number);
        if (all == null) return getParameterTypes();
        Type[] out = new Type[all.length - 1];
        System.arraycopy(all, 0, out, 0, out.length);
        return out;
    }

    Class<?>[] types() {
        if (types == null) types = Members.parameters(shape);
        return types;
    }

    public boolean takes(Class<?>[] wanted) {
        Class<?>[] own = types();
        int count = wanted == null ? 0 : wanted.length;
        if (own.length != count) return false;
        for (int i = 0; i < count; i++) {
            if (own[i] != wanted[i]) return false;
        }
        return true;
    }

    public boolean equals(Object other) {
        return other instanceof Executable && ((Executable) other).number == number;
    }

    public int hashCode() {
        return number;
    }

    public String toString() {
        StringBuilder out = new StringBuilder(getDeclaringClass().getName()).append('.').append(getName()).append('(');
        for (int i = 0; i < types().length; i++) out.append(i > 0 ? "," : "").append(types[i].getName());
        return out.append(')').toString();
    }
}
