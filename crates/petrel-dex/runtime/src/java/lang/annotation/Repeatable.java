// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang.annotation;

@Retention(RetentionPolicy.RUNTIME) public @interface Repeatable { Class<? extends Annotation> value(); }
