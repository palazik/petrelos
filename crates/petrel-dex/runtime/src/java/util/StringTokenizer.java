// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public class StringTokenizer implements Enumeration<Object> {
    private final String text;
    private String marks;
    private final boolean withMarks;
    private int at;

    public StringTokenizer(String text) {
        this(text, " \t\n\r\f", false);
    }

    public StringTokenizer(String text, String marks) {
        this(text, marks, false);
    }

    public StringTokenizer(String text, String marks, boolean withMarks) {
        this.text = Objects.requireNonNull(text);
        this.marks = marks;
        this.withMarks = withMarks;
    }

    private boolean mark(int i) {
        return marks.indexOf(text.charAt(i)) >= 0;
    }

    private void skip() {
        while (!withMarks && at < text.length() && mark(at)) at++;
    }

    public boolean hasMoreTokens() {
        skip();
        return at < text.length();
    }

    public String nextToken() {
        if (!hasMoreTokens()) throw new NoSuchElementException();
        int start = at;
        if (withMarks && mark(at)) at++;
        else while (at < text.length() && !mark(at)) at++;
        return text.substring(start, at);
    }

    public String nextToken(String marks) {
        this.marks = marks;
        return nextToken();
    }

    public boolean hasMoreElements() { return hasMoreTokens(); }
    public Object nextElement() { return nextToken(); }

    public int countTokens() {
        int before = at, count = 0;
        while (hasMoreTokens()) {
            nextToken();
            count++;
        }
        at = before;
        return count;
    }

}
