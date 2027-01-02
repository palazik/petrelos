// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang.reflect;

import java.lang.annotation.Annotation;
import java.lang.annotation.Repeatable;
import java.util.ArrayList;

public interface AnnotatedElement {
    Annotation[] getAnnotations();
    Annotation[] getDeclaredAnnotations();
    <A extends Annotation> A getAnnotation(Class<A> type);
    default boolean isAnnotationPresent(Class<? extends Annotation> type) { return getAnnotation(type) != null; }
    default <A extends Annotation> A getDeclaredAnnotation(Class<A> type) { return petrelFind(getDeclaredAnnotations(), type); }
    default <A extends Annotation> A[] getAnnotationsByType(Class<A> type) { return petrelEach(getAnnotations(), type); }
    default <A extends Annotation> A[] getDeclaredAnnotationsByType(Class<A> type) { return petrelEach(getDeclaredAnnotations(), type); }

    @SuppressWarnings("unchecked") static <A extends Annotation> A petrelFind(Annotation[] all, Class<A> type) {
        java.util.Objects.requireNonNull(type);
        for (Annotation one : all) {
            if (one.annotationType() == type) return (A) one;
        }
        return null;
    }

    /** With those that are only there in the list of a container. */
    @SuppressWarnings("unchecked") static <A extends Annotation> A[] petrelEach(Annotation[] all, Class<A> type) {
        Repeatable repeats = type.getDeclaredAnnotation(Repeatable.class);
        ArrayList<Object> out = new ArrayList<>();
        for (Annotation one : all) {
            if (one.annotationType() == type) out.add(one);
            if (repeats == null || one.annotationType() != repeats.value()) continue;
            try {
                for (Object inner : (Object[]) one.annotationType().getMethod("value").invoke(one)) out.add(inner);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
        return out.toArray((A[]) Array.newInstance(type, out.size()));
    }
}
