// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.regex;

public class PatternSyntaxException extends IllegalArgumentException {
    private final String pattern;
    private final int index;

    public PatternSyntaxException(String message, String pattern, int index) {
        super(message);
        this.pattern = pattern;
        this.index = index;
    }

    public String getDescription() { return super.getMessage(); }
    public String getPattern() { return pattern; }
    public int getIndex() { return index; }

    public String getMessage() {
        StringBuilder out = new StringBuilder(getDescription());
        if (index >= 0) out.append(" near index ").append(index);
        if (pattern != null) out.append('\n').append(pattern);
        if (index >= 0 && pattern != null && index < pattern.length()) {
            out.append('\n');
            for (int i = 0; i < index; i++) out.append(' ');
            out.append('^');
        }
        return out.toString();
    }
}
