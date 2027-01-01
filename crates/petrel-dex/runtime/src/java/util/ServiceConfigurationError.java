// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public class ServiceConfigurationError extends Error {
    public ServiceConfigurationError(String text) { super(text); }
    public ServiceConfigurationError(String text, Throwable cause) { super(text, cause); }
}
