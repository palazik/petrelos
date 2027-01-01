// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

/** The only loader that there is: it knows the classes of the app and of the framework. */
public abstract class ClassLoader {
    private static ClassLoader all;

    private final ClassLoader parent;

    protected ClassLoader() {
        parent = all;
    }

    protected ClassLoader(ClassLoader parent) {
        this.parent = parent;
    }

    public static ClassLoader getSystemClassLoader() {
        if (all == null) all = new dalvik.system.PathClassLoader("", null);
        return all;
    }

    public final ClassLoader getParent() {
        return parent;
    }

    public Class<?> loadClass(String name) throws ClassNotFoundException {
        return loadClass(name, false);
    }

    protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        try {
            return Class.forName(name, false, null);
        } catch (ClassNotFoundException e) {
            return findClass(name);
        }
    }

    protected Class<?> findClass(String name) throws ClassNotFoundException {
        throw new ClassNotFoundException(name);
    }

    protected final Class<?> findLoadedClass(String name) {
        return null;
    }

    public java.net.URL getResource(String name) {
        return null;
    }

    public java.util.Enumeration<java.net.URL> getResources(String name) throws java.io.IOException {
        return java.util.Collections.emptyEnumeration();
    }

    public java.io.InputStream getResourceAsStream(String name) {
        byte[] data = petrel.Host.packed(name);
        return data == null ? null : new java.io.ByteArrayInputStream(data);
    }
}
