// SPDX-License-Identifier: GPL-3.0-or-later
package java.security;

/** There is one way for everything, and it cannot be exchanged. */
public final class Security {
    private static final java.util.Properties VALUES = new java.util.Properties();
    private static final Provider ONE = new Provider("PetrelOS", 1.0, "What PetrelOS can do") {};
    private Security() {}
    public static Provider[] getProviders() { return new Provider[] {ONE}; }
    public static Provider getProvider(String name) { return ONE.getName().equals(name) ? ONE : null; }
    public static int addProvider(Provider one) { return -1; }
    public static int insertProviderAt(Provider one, int place) { return -1; }
    public static void removeProvider(String name) {}
    public static String getProperty(String key) { return VALUES.getProperty(key); }
    public static void setProperty(String key, String value) { VALUES.setProperty(key, value); }
}
