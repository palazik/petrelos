// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

/** There is none: `System.console()` is always null. */
public class Console implements Flushable {
    private Console() {}
    public PrintWriter writer() { return new PrintWriter(System.out); }
    public Reader reader() { return new InputStreamReader(System.in); }
    public Console format(String format, Object... parts) { return this; }
    public Console printf(String format, Object... parts) { return this; }
    public String readLine() { return null; }
    public String readLine(String format, Object... parts) { return null; }
    public char[] readPassword() { return null; }
    public char[] readPassword(String format, Object... parts) { return null; }
    public void flush() {}
}
