// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

@java.lang.annotation.Retention(java.lang.annotation.RetentionPolicy.RUNTIME) public @interface Deprecated {
    boolean forRemoval() default false;
    String since() default "";
}
