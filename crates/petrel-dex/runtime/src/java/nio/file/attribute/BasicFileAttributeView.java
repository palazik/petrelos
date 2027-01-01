// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.file.attribute;

import java.io.IOException;

public interface BasicFileAttributeView extends FileAttributeView {
    BasicFileAttributes readAttributes() throws IOException;
    void setTimes(FileTime changed, FileTime read, FileTime made) throws IOException;
}
