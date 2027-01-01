// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang.reflect;

import java.lang.annotation.Annotation;

public class AccessibleObject implements AnnotatedElement {
    private boolean open;

    protected AccessibleObject() {}

    public void setAccessible(boolean open) { this.open = open; }
    public static void setAccessible(AccessibleObject[] all, boolean open) {}
    public boolean isAccessible() { return open; }
    public Annotation[] getAnnotations() { return new Annotation[0]; }
    public Annotation[] getDeclaredAnnotations() { return new Annotation[0]; }
    public <A extends Annotation> A getAnnotation(Class<A> type) { return null; }
    public boolean isAnnotationPresent(Class<? extends Annotation> type) { return false; }
}
