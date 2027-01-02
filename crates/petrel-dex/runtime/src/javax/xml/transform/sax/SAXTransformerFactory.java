// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.transform.sax;

import javax.xml.transform.Source;
import javax.xml.transform.Templates;
import javax.xml.transform.TransformerConfigurationException;
import org.xml.sax.XMLFilter;

public abstract class SAXTransformerFactory extends javax.xml.transform.TransformerFactory {
    public static final String FEATURE = "http://javax.xml.transform.sax.SAXTransformerFactory/feature",
        FEATURE_XMLFILTER = "http://javax.xml.transform.sax.SAXTransformerFactory/feature/xmlfilter";

    protected SAXTransformerFactory() {}
    public abstract TransformerHandler newTransformerHandler(Source sheet) throws TransformerConfigurationException;
    public abstract TransformerHandler newTransformerHandler(Templates sheet) throws TransformerConfigurationException;
    public abstract TransformerHandler newTransformerHandler() throws TransformerConfigurationException;
    public abstract TemplatesHandler newTemplatesHandler() throws TransformerConfigurationException;
    public abstract XMLFilter newXMLFilter(Source sheet) throws TransformerConfigurationException;
    public abstract XMLFilter newXMLFilter(Templates sheet) throws TransformerConfigurationException;
}
