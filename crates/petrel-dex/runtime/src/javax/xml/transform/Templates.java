// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.transform;

public interface Templates {
    Transformer newTransformer() throws TransformerConfigurationException;
    java.util.Properties getOutputProperties();
}
