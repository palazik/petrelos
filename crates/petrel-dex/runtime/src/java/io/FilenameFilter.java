// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public interface FilenameFilter {
    boolean accept(File folder, String name);
}
