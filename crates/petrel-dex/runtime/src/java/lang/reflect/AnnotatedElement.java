// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang.reflect;

public interface AnnotatedElement { <A extends java.lang.annotation.Annotation> A getAnnotation(Class<A> type); java.lang.annotation.Annotation[] getAnnotations(); java.lang.annotation.Annotation[] getDeclaredAnnotations(); boolean isAnnotationPresent(Class<? extends java.lang.annotation.Annotation> type); }
