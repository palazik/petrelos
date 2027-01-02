// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang.reflect;

import petrel.Members;

public final class Method extends Executable {
    public Method(int number) {
        super(number);
    }

    public Class<?> getReturnType() {
        return Members.type(shape.substring(shape.indexOf(')') + 1));
    }

    public Type getGenericReturnType() {
        Type[] all = Members.methodTypes(this, number);
        return all == null ? getReturnType() : all[all.length - 1];
    }

    public Object invoke(Object object, Object... args) throws IllegalAccessException, InvocationTargetException {
        if (!Modifier.isStatic(getModifiers()) && object == null) {
            throw new NullPointerException("null receiver for " + getName());
        }
        try {
            return Members.invoke(number, object, args, shape);
        } catch (Members.Refused refused) {
            throw new IllegalArgumentException(refused.getMessage());
        } catch (Throwable error) {
            throw new InvocationTargetException(error);
        }
    }

    public boolean replaces(Method other) {
        return other.getName().equals(getName()) && other.takes(types());
    }

    public boolean isBridge() { return (Members.methodFlags(number) & 0x40) != 0; }
    public boolean isDefault() { return getDeclaringClass().isInterface() && !Modifier.isAbstract(getModifiers()); }
    public Object getDefaultValue() { return petrel.Marks.byDefault(getDeclaringClass(), this); }
}
