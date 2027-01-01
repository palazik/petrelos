// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

public final class StackTraceElement implements java.io.Serializable {
    private final String owner;
    private final String method;
    private final String file;
    private final int line;

    public StackTraceElement(String owner, String method, String file, int line) {
        this.owner = owner;
        this.method = method;
        this.file = file;
        this.line = line;
    }

    public String getClassName() { return owner; }
    public String getMethodName() { return method; }
    public String getFileName() { return file; }
    public int getLineNumber() { return line; }
    public boolean isNativeMethod() { return false; }

    public String toString() {
        return owner + "." + method + "(" + (file == null ? "Unknown Source" : file) + ":" + line + ")";
    }

    public boolean equals(Object other) {
        return other instanceof StackTraceElement && other.toString().equals(toString());
    }

    public int hashCode() {
        return toString().hashCode();
    }
}
