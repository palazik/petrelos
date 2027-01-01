// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

public abstract class Process {
    public abstract java.io.InputStream getInputStream();
    public abstract java.io.InputStream getErrorStream();
    public abstract java.io.OutputStream getOutputStream();
    public abstract int waitFor() throws InterruptedException;
    public abstract int exitValue();
    public abstract void destroy();
}
