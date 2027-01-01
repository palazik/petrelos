// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang.reflect;

public class InvocationTargetException extends ReflectiveOperationException {
    private final Throwable target;

    public InvocationTargetException(Throwable target) {
        super(null, target);
        this.target = target;
    }

    public InvocationTargetException(Throwable target, String message) {
        super(message, target);
        this.target = target;
    }

    public Throwable getTargetException() {
        return target;
    }
}
