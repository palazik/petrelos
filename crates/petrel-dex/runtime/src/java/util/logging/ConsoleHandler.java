// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.logging;

public class ConsoleHandler extends StreamHandler {
    public ConsoleHandler() {
        setOutputStream(System.err);
    }

    public void publish(LogRecord record) {
        super.publish(record);
        flush();
    }

    public void close() { flush(); }
}
