// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.transform;

public interface SourceLocator {
    String getPublicId();
    String getSystemId();
    int getLineNumber();
    int getColumnNumber();
}
