// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.transform;

public abstract class TransformerFactory {
    protected TransformerFactory() {}
    public static TransformerFactory newInstance() throws TransformerFactoryConfigurationError { return new petrel.Transforms(); }
    public static TransformerFactory newInstance(String name, ClassLoader from) throws TransformerFactoryConfigurationError { return newInstance(); }
    public abstract Transformer newTransformer(Source sheet) throws TransformerConfigurationException;
    public abstract Transformer newTransformer() throws TransformerConfigurationException;
    public abstract Templates newTemplates(Source sheet) throws TransformerConfigurationException;
    public abstract Source getAssociatedStylesheet(Source from, String media, String title, String charset) throws TransformerConfigurationException;
    public abstract void setURIResolver(URIResolver one);
    public abstract URIResolver getURIResolver();
    public abstract void setFeature(String name, boolean on) throws TransformerConfigurationException;
    public abstract boolean getFeature(String name);
    public abstract void setAttribute(String name, Object value);
    public abstract Object getAttribute(String name);
    public abstract void setErrorListener(ErrorListener one);
    public abstract ErrorListener getErrorListener();
}
