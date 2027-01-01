// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

public class URISyntaxException extends Exception {
    private final String input, reason;
    private final int index;

    public URISyntaxException(String input, String reason, int index) {
        super(reason);
        if (input == null || reason == null) throw new NullPointerException();
        if (index < -1) throw new IllegalArgumentException();
        this.input = input;
        this.reason = reason;
        this.index = index;
    }

    public URISyntaxException(String input, String reason) { this(input, reason, -1); }
    public String getInput() { return input; }
    public String getReason() { return reason; }
    public int getIndex() { return index; }
    public String getMessage() { return reason + (index >= 0 ? " at index " + index : "") + ": " + input; }
}
