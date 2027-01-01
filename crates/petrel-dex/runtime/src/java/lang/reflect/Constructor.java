// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang.reflect;

import petrel.Members;

public final class Constructor<T> extends Executable {
    public Constructor(int number) {
        super(number);
    }

    @SuppressWarnings("unchecked")
    public Class<T> getDeclaringClass() {
        return (Class<T>) super.getDeclaringClass();
    }

    public String getName() {
        return getDeclaringClass().getName();
    }

    @SuppressWarnings("unchecked")
    public T newInstance(Object... args) throws InstantiationException, IllegalAccessException, InvocationTargetException {
        Object made = Members.allocate(getDeclaringClass());
        try {
            Members.invoke(number, made, args, shape);
        } catch (Members.Refused refused) {
            throw new IllegalArgumentException(refused.getMessage());
        } catch (Throwable error) {
            throw new InvocationTargetException(error);
        }
        return (T) made;
    }
}
