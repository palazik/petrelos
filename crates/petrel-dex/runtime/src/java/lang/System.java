// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

import java.io.InputStream;
import java.io.PrintStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import petrel.Host;

public final class System {
    public static PrintStream out = new PrintStream(new petrel.Nowhere());
    public static PrintStream err = out;
    public static InputStream in = new java.io.ByteArrayInputStream(new byte[0]);

    private static Properties properties;

    private System() {}

    public static native void arraycopy(Object from, int at, Object to, int start, int count);
    public static native int identityHashCode(Object object);

    public static long currentTimeMillis() { return Host.epoch(); }
    public static long nanoTime() { return Host.nanos(); }
    public static void gc() { Runtime.collect(); }
    public static void runFinalization() {}
    public static void setOut(PrintStream stream) { out = stream; }
    public static void setErr(PrintStream stream) { err = stream; }
    public static String lineSeparator() { return "\n"; }
    public static String getenv(String name) { return null; }
    public static Map<String, String> getenv() { return new HashMap<>(); }
    public static SecurityManager getSecurityManager() { return null; }

    public static void exit(int code) {
        Host.finish();
    }

    public static Properties getProperties() {
        if (properties == null) {
            properties = new Properties();
            String[] known = {
                "line.separator", "\n", "file.separator", "/", "path.separator", ":", "java.version", "0",
                "java.vm.name", "Petrel", "java.vm.version", "2.1.0", "java.vendor", "PetrelOS",
                "java.specification.version", "0.9", "os.name", "Linux", "os.arch", "aarch64", "os.version", "6",
                "user.name", "", "user.home", "/", "user.dir", "/", "user.language", "en", "user.region", "US",
                "file.encoding", "UTF-8", "java.io.tmpdir", petrel.Files.CACHE, "http.agent", "PetrelOS",
            };
            for (int i = 0; i < known.length; i += 2) properties.setProperty(known[i], known[i + 1]);
        }
        return properties;
    }

    public static String getProperty(String name) { return getProperties().getProperty(name); }
    public static String getProperty(String name, String or) { return getProperties().getProperty(name, or); }
    public static String setProperty(String name, String value) { return (String) getProperties().setProperty(name, value); }

    public static void loadLibrary(String name) {
        if (name.indexOf('/') >= 0) throw new UnsatisfiedLinkError("Directory separator should not appear in library name: " + name);
        petrel.Jni.load(mapLibraryName(name));
    }

    /** All libraries are in the package, wherever an app believes that they are. */
    public static void load(String path) { petrel.Jni.load(path.substring(path.lastIndexOf('/') + 1)); }
    public static void setIn(InputStream stream) { in = stream; }
    public static java.io.Console console() { return null; }
    public static void setProperties(Properties now) { properties = now; }
    public static String clearProperty(String name) { return (String) getProperties().remove(name); }
    public static String mapLibraryName(String name) { return "lib" + name + ".so"; }
}
