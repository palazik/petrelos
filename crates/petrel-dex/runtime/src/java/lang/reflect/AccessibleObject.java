// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang.reflect;

import java.lang.annotation.Annotation;

public class AccessibleObject implements AnnotatedElement {
    private boolean open;
    private Annotation[] marks;

    protected AccessibleObject() {}

    Annotation[] petrelMarks() { return new Annotation[0]; }

    private Annotation[] marks() {
        if (marks == null) marks = petrelMarks();
        return marks;
    }

    public void setAccessible(boolean open) { this.open = open; }
    public final boolean trySetAccessible() { return open = true; }
    public static void setAccessible(AccessibleObject[] all, boolean open) { for (AccessibleObject one : all) one.setAccessible(open); }
    public boolean isAccessible() { return open; }
    public Annotation[] getAnnotations() { return getDeclaredAnnotations(); }
    public Annotation[] getDeclaredAnnotations() { return marks().clone(); }
    public <A extends Annotation> A getAnnotation(Class<A> type) { return AnnotatedElement.petrelFind(marks(), type); }
    public boolean isAnnotationPresent(Class<? extends Annotation> type) { return getAnnotation(type) != null; }
}
