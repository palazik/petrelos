// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.file.attribute;

import java.io.IOException;

public interface PosixFileAttributeView extends BasicFileAttributeView, FileOwnerAttributeView {
    String name();
    PosixFileAttributes readAttributes() throws IOException;
    void setPermissions(java.util.Set<PosixFilePermission> all) throws IOException;
    void setGroup(GroupPrincipal group) throws IOException;
}
