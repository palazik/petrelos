// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang.reflect;

public interface ParameterizedType extends Type { Type[] getActualTypeArguments(); Type getRawType(); Type getOwnerType(); }
