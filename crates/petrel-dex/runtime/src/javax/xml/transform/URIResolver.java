// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.transform;

public interface URIResolver {
    Source resolve(String name, String value) throws TransformerException;
}
