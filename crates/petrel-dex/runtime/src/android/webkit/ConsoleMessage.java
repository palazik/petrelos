// SPDX-License-Identifier: GPL-3.0-or-later
package android.webkit;

public class ConsoleMessage {
    public enum MessageLevel { TIP, LOG, WARNING, ERROR, DEBUG }
    private final String text, source;
    private final int line;
    private final MessageLevel level;
    public ConsoleMessage(String text, String source, int line, MessageLevel level) { this.text = text; this.source = source; this.line = line; this.level = level; }
    public MessageLevel messageLevel() { return level; }
    public String message() { return text; }
    public String sourceId() { return source; }
    public int lineNumber() { return line; }
}
