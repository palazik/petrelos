// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

import java.io.PrintStream;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;

/** What can be thrown. The machine makes some of these by itself and only fills the first two fields. */
public class Throwable implements java.io.Serializable {
    private String message;
    private int[] trace;
    private Throwable cause;
    private boolean caused;
    private List<Throwable> suppressed;
    private StackTraceElement[] elements;

    public Throwable() {
        trace = trail();
    }

    public Throwable(String message) {
        this();
        this.message = message;
    }

    public Throwable(String message, Throwable cause) {
        this(message);
        this.cause = cause;
        caused = true;
    }

    public Throwable(Throwable cause) {
        this(cause == null ? null : cause.toString(), cause);
    }

    protected Throwable(String message, Throwable cause, boolean suppression, boolean writable) {
        this(message, cause);
    }

    /** The methods that are running, as pairs of a method and a place in it. */
    private static native int[] trail();
    private static native String place(int method);

    public String getMessage() {
        return message;
    }

    public String getLocalizedMessage() {
        return getMessage();
    }

    public Throwable getCause() {
        return cause == this ? null : cause;
    }

    public Throwable initCause(Throwable cause) {
        if (caused) throw new IllegalStateException("Can't overwrite cause");
        this.cause = cause;
        caused = true;
        return this;
    }

    public String toString() {
        String text = getLocalizedMessage();
        String name = getClass().getName();
        return text == null ? name : name + ": " + text;
    }

    public Throwable fillInStackTrace() {
        return this;
    }

    public StackTraceElement[] getStackTrace() {
        if (elements != null) return elements;
        elements = elements(trace, true);
        return elements;
    }

    /** What a trail says. `made`: it begins where an exception was made. */
    static StackTraceElement[] elements(int[] trace, boolean made) {
        ArrayList<StackTraceElement> list = new ArrayList<>();
        boolean first = made;
        for (int i = 0; trace != null && i < trace.length; i += 2) {
            String name = place(trace[i]);
            if (name == null) continue;
            int dot = name.lastIndexOf('.');
            String method = name.substring(dot + 1);
            // The methods that made the exception are no part of the way to it.
            if (first && method.equals("<init>")) continue;
            first = false;
            list.add(new StackTraceElement(name.substring(0, dot), method, null, trace[i + 1]));
        }
        return list.toArray(new StackTraceElement[0]);
    }

    public void setStackTrace(StackTraceElement[] elements) {
        this.elements = elements.clone();
    }

    public final void addSuppressed(Throwable other) {
        if (suppressed == null) suppressed = new ArrayList<>();
        suppressed.add(other);
    }

    public final Throwable[] getSuppressed() {
        return suppressed == null ? new Throwable[0] : suppressed.toArray(new Throwable[0]);
    }

    private String described() {
        StringBuilder out = new StringBuilder();
        Throwable next = this;
        for (int depth = 0; next != null && depth < 8; depth++) {
            out.append(depth == 0 ? "" : "Caused by: ").append(next).append('\n');
            for (StackTraceElement element : next.getStackTrace()) {
                out.append("\tat ").append(element).append('\n');
            }
            next = next.getCause();
        }
        return out.toString();
    }

    public void printStackTrace() {
        System.err.print(described());
    }

    public void printStackTrace(PrintStream out) {
        out.print(described());
    }

    public void printStackTrace(PrintWriter out) {
        out.print(described());
    }
}
