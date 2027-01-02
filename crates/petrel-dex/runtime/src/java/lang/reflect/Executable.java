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

    java.lang.annotation.Annotation[] petrelMarks() { return petrel.Marks.of(Members.methodOwner(number), petrel.Marks.METHOD, number); }
    public Class<?> getDeclaringClass() { return Members.methodOwner(number); }
    public String getName() { return Members.methodName(number); }
    public int getModifiers() { return Members.methodFlags(number) & 0xffff & ~0xc0; }
    public boolean isSynthetic() { return (Members.methodFlags(number) & 0x1000) != 0; }
    public boolean isVarArgs() { return (Members.methodFlags(number) & 0x80) != 0; }
    public int getParameterCount() { return types().length; }
    public Class<?>[] getParameterTypes() { return types().clone(); }
    public Class<?>[] getExceptionTypes() { return petrel.Marks.thrown(Members.methodOwner(number), number); }
    public TypeVariable<?>[] getTypeParameters() { return new TypeVariable<?>[0]; }

    public java.lang.annotation.Annotation[][] getParameterAnnotations() {
        return petrel.Marks.parameters(Members.methodOwner(number), number, types().length);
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

    private static void names(StringBuilder out, Class<?>[] types) {
        for (int i = 0; i < types.length; i++) out.append(i > 0 ? "," : "").append(types[i].getTypeName());
    }

    public String toString() {
        int hidden = getDeclaringClass().isInterface() && !Modifier.isAbstract(getModifiers()) && !Modifier.isStatic(getModifiers()) ? 0 : Modifier.INTERFACE;
        String flags = Modifier.toString(getModifiers() & 0xfff & ~hidden & ~0xc0);
        StringBuilder out = new StringBuilder(flags).append(flags.isEmpty() ? "" : " ");
        if (this instanceof Method) {
            if (((Method) this).isDefault()) out.append("default ");
            out.append(((Method) this).getReturnType().getTypeName()).append(' ').append(getDeclaringClass().getTypeName()).append('.');
        }
        names(out.append(getName()).append('('), types());
        out.append(')');
        Class<?>[] thrown = getExceptionTypes();
        if (thrown.length > 0) names(out.append(" throws "), thrown);
        return out.toString();
    }
}
