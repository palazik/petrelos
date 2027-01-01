// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.regex;

public class PatternSyntaxException extends IllegalArgumentException {
    private String pattern = "";
    private int index = -1;

    PatternSyntaxException(String message) {
        super(message);
    }

    public PatternSyntaxException(String message, String pattern, int index) {
        super(message);
        this.pattern = pattern;
        this.index = index;
    }

    public String getDescription() { return super.getMessage(); }
    public String getPattern() { return pattern; }
    public int getIndex() { return index; }
}
