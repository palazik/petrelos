// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.logging;

@FunctionalInterface
public interface Filter {
    boolean isLoggable(LogRecord record);
}
