// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

/** Runs what an app's own libraries bring. They ask for things meanwhile, and the machine does most of that. */
public final class Jni {
    private Jni() {}

    /** Makes a library ready: what it does first, and its `JNI_OnLoad`. Empty if it was ready before. */
    private static native long[] open(String name);
    private static native void startPlain(long code, boolean entry);
    private static native void start(int method, long[] args);
    /** Does what the library asks for. True if it wants Java code to run, false if the function is over. */
    private static native boolean next();
    /** Runs that code. What it gives back may be anything. */
    private static native long invoke();
    private static native void answer(long value);
    private static native void fail(Throwable error);
    /** What a function gave back, or what it threw. */
    private static native long result(int method);
    private static native Object lock(int method, long[] args);
    private static native void guest(long number);
    /** Memory that a library has given to Java. */
    public static native void peek(long address, byte[] out, int from, int count);
    public static native void poke(long address, byte[] in, int from, int count);

    public static synchronized void load(String name) {
        long[] all = open(name);
        for (int i = 0; i < all.length; i++) {
            boolean entry = i == all.length - 1;
            if (all[i] == 0) continue;
            startPlain(all[i], entry);
            serve();
            long version = result(-1);
            if (entry && (version < 0x10001 || version > 0x10006)) throw new UnsatisfiedLinkError("Bad JNI version returned from JNI_OnLoad in \"" + name + "\": " + version);
        }
    }

    private static void serve() {
        while (next()) {
            try {
                answer(invoke());
            } catch (Throwable error) {
                fail(error);
            }
        }
    }

    /** The machine comes here for a native method. */
    private static long run(int method, long[] args) {
        Object lock = lock(method, args);
        if (lock == null) return go(method, args);
        synchronized (lock) {
            return go(method, args);
        }
    }

    private static long go(int method, long[] args) {
        start(method, args);
        args = null;
        serve();
        return result(method);
    }

    /** What a library asks for by these names. */
    private static Object exit() {
        System.exit(0);
        return null;
    }

    // Files, for which libraries have no other way. Nothing comes back if it does not work.
    private static Object fileLook(Object path) {
        java.io.File file = new java.io.File((String) path);
        return file.exists() ? (file.isDirectory() ? 1 : 0) + " " + file.length() + " " + file.lastModified() : null;
    }

    private static Object fileRead(Object path) throws java.io.IOException {
        return java.nio.file.Files.readAllBytes(java.nio.file.Paths.get((String) path));
    }

    private static Object fileWrite(Object path, Object bytes) throws java.io.IOException {
        try (java.io.FileOutputStream out = new java.io.FileOutputStream((String) path)) {
            out.write((byte[]) bytes);
        }
        return path;
    }

    private static Object fileMake(Object path) { return new java.io.File((String) path).mkdir() ? path : null; }
    private static Object fileRemove(Object path) { return new java.io.File((String) path).delete() ? path : null; }
    private static Object fileMove(Object from, Object to) { return new java.io.File((String) from).renameTo(new java.io.File((String) to)) ? to : null; }

    /** The names in a folder, each with a letter for its kind before it and a slash behind it. */
    private static Object fileList(Object path) {
        java.io.File[] all = new java.io.File((String) path).listFiles();
        if (all == null) return null;
        StringBuilder out = new StringBuilder();
        for (java.io.File one : all) out.append(one.isDirectory() ? 'd' : 'f').append(one.getName()).append('/');
        return out.toString();
    }

    private static Object property(Object name) {
        switch ((String) name) {
            case "ro.build.version.sdk": return String.valueOf(android.os.Build.VERSION.SDK_INT);
            case "ro.build.version.release": return android.os.Build.VERSION.RELEASE;
            case "ro.build.version.codename": return android.os.Build.VERSION.CODENAME;
            case "ro.build.fingerprint": return android.os.Build.FINGERPRINT;
            case "ro.build.type": return android.os.Build.TYPE;
            case "ro.build.tags": return android.os.Build.TAGS;
            case "ro.product.manufacturer": return android.os.Build.MANUFACTURER;
            case "ro.product.brand": return android.os.Build.BRAND;
            case "ro.product.model": return android.os.Build.MODEL;
            case "ro.product.device": return android.os.Build.DEVICE;
            case "ro.product.name": return android.os.Build.PRODUCT;
            case "ro.product.board": return android.os.Build.BOARD;
            case "ro.hardware": return android.os.Build.HARDWARE;
            case "ro.product.cpu.abi": return android.os.Build.SUPPORTED_ABIS[0];
            case "ro.debuggable": return "0";
            default: return "";
        }
    }

    /** A thread that a library has made and that wants to talk to Java. */
    private static void guest(Thread self, String name, long number) {
        self.petrelGuest(name);
        guest(number);
        serve();
        self.petrelOver();
    }
}
