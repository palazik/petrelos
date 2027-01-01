// SPDX-License-Identifier: GPL-3.0-or-later
package android.system;

public final class ErrnoException extends Exception {
    public final int errno;
    private final String call;

    public ErrnoException(String call, int errno) { this(call, errno, null); }

    public ErrnoException(String call, int errno, Throwable cause) {
        super(cause);
        this.call = call;
        this.errno = errno;
    }

    public String getMessage() {
        String name = OsConstants.errnoName(errno);
        return call + " failed: " + (name == null ? "errno " + errno : name);
    }

    public java.io.IOException rethrowAsIOException() throws java.io.IOException { throw new java.io.IOException(getMessage(), this); }
}
