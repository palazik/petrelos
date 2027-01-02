// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.namespace;

public interface NamespaceContext {
    String getNamespaceURI(String name);
    String getPrefix(String name);
    java.util.Iterator<String> getPrefixes(String name);
}
