// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

public class Runtime {
    private static final Runtime ONLY = new Runtime();

    private Runtime() {}

    static native void collect();
    private static native long used();
    private static native long most();

    public static Runtime getRuntime() { return ONLY; }
    public int availableProcessors() { return 1; }
    public long maxMemory() { return most(); }
    public long totalMemory() { return most(); }
    public long freeMemory() { return most() - used(); }
    public void gc() { collect(); }
    public void exit(int code) { System.exit(code); }
    public void halt(int code) { System.exit(code); }
    public void addShutdownHook(Thread thread) {}

    public Process exec(String command) throws java.io.IOException {
        throw new java.io.IOException("Cannot run program \"" + command + "\": Permission denied");
    }

    public Process exec(String[] command) throws java.io.IOException {
        return exec(command[0]);
    }
    public boolean removeShutdownHook(Thread thread) { return false; }
    public Process exec(String command, String[] environment) throws java.io.IOException { return exec(command); }
    public Process exec(String command, String[] environment, java.io.File folder) throws java.io.IOException { return exec(command); }
    public Process exec(String[] command, String[] environment) throws java.io.IOException { return exec(command); }
    public Process exec(String[] command, String[] environment, java.io.File folder) throws java.io.IOException { return exec(command); }
    public void runFinalization() {}
    public void load(String path) { System.load(path); }
    public void loadLibrary(String name) { System.loadLibrary(name); }
}
