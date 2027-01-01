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
        petrelRun(made, args);
        return (T) made;
    }

    /** Runs it on an object that is there already. */
    public void petrelRun(Object made, Object... args) throws InvocationTargetException {
        try {
            Members.invoke(number, made, args, shape);
        } catch (Members.Refused refused) {
            throw new IllegalArgumentException(refused.getMessage());
        } catch (Throwable error) {
            throw new InvocationTargetException(error);
        }
    }
}
