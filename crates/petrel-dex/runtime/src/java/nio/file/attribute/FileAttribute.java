// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.file.attribute;

public interface FileAttribute<T> {
    String name();
    T value();
}
