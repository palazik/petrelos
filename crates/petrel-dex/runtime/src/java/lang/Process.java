// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

public abstract class Process {
    public abstract java.io.InputStream getInputStream();
    public abstract java.io.InputStream getErrorStream();
    public abstract java.io.OutputStream getOutputStream();
    public abstract int waitFor() throws InterruptedException;
    public abstract int exitValue();
    public abstract void destroy();
    public boolean waitFor(long time, java.util.concurrent.TimeUnit unit) throws InterruptedException { waitFor(); return true; }
    public Process destroyForcibly() { destroy(); return this; }

    public boolean isAlive() {
        try {
            exitValue();
            return false;
        } catch (IllegalThreadStateException e) {
            return true;
        }
    }
}
