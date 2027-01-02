// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.transform.sax;

public interface TemplatesHandler extends org.xml.sax.ContentHandler {
    javax.xml.transform.Templates getTemplates();
    void setSystemId(String value);
    String getSystemId();
}
