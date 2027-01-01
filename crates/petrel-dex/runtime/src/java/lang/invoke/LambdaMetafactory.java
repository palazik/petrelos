// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang.invoke;

/** Only for the compiler: `d8` makes ordinary classes of lambdas. */
public class LambdaMetafactory {
    public static CallSite metafactory(MethodHandles.Lookup lookup, String name, MethodType type, MethodType shape, MethodHandle body, MethodType bound) { return null; }
    public static CallSite altMetafactory(MethodHandles.Lookup lookup, String name, MethodType type, Object... rest) { return null; }
}
