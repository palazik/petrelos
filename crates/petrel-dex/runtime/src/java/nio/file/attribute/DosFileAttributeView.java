// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.file.attribute;

import java.io.IOException;

/** No file here has one. */
public interface DosFileAttributeView extends BasicFileAttributeView {
    String name();
    DosFileAttributes readAttributes() throws IOException;
    void setReadOnly(boolean on) throws IOException;
    void setHidden(boolean on) throws IOException;
    void setSystem(boolean on) throws IOException;
    void setArchive(boolean on) throws IOException;
}
