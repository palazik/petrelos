// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.transform;

import java.util.Properties;

public abstract class Transformer {
    protected Transformer() {}
    public void reset() { throw new UnsupportedOperationException(); }
    public abstract void transform(Source from, Result to) throws TransformerException;
    public abstract void setParameter(String name, Object value);
    public abstract Object getParameter(String name);
    public abstract void clearParameters();
    public abstract void setURIResolver(URIResolver one);
    public abstract URIResolver getURIResolver();
    public abstract void setOutputProperties(Properties all) throws IllegalArgumentException;
    public abstract Properties getOutputProperties();
    public abstract void setOutputProperty(String name, String value) throws IllegalArgumentException;
    public abstract String getOutputProperty(String name) throws IllegalArgumentException;
    public abstract void setErrorListener(ErrorListener one) throws IllegalArgumentException;
    public abstract ErrorListener getErrorListener();
}
