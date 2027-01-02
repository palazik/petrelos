// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.xpath;

public abstract class XPathFactory {
    public static final String DEFAULT_PROPERTY_NAME = "javax.xml.xpath.XPathFactory", DEFAULT_OBJECT_MODEL_URI = "http://java.sun.com/jaxp/xpath/dom";

    protected XPathFactory() {}

    public static XPathFactory newInstance() {
        return new XPathFactory() {
            private XPathVariableResolver variables;
            private XPathFunctionResolver functions;

            public boolean isObjectModelSupported(String model) { return model.equals(DEFAULT_OBJECT_MODEL_URI); }
            public void setXPathVariableResolver(XPathVariableResolver one) { variables = one; }
            public void setXPathFunctionResolver(XPathFunctionResolver one) { functions = one; }

            public void setFeature(String name, boolean on) throws XPathFactoryConfigurationException {
                if (!name.equals(javax.xml.XMLConstants.FEATURE_SECURE_PROCESSING)) throw new XPathFactoryConfigurationException("unknown feature " + name);
            }

            public boolean getFeature(String name) throws XPathFactoryConfigurationException {
                if (!name.equals(javax.xml.XMLConstants.FEATURE_SECURE_PROCESSING)) throw new XPathFactoryConfigurationException("unknown feature " + name);
                return true;
            }

            public XPath newXPath() {
                XPath out = new petrel.Ways();
                if (variables != null) out.setXPathVariableResolver(variables);
                if (functions != null) out.setXPathFunctionResolver(functions);
                return out;
            }
        };
    }

    public static XPathFactory newInstance(String model) throws XPathFactoryConfigurationException {
        if (model.isEmpty()) throw new IllegalArgumentException("uri == \"\"");
        if (!model.equals(DEFAULT_OBJECT_MODEL_URI)) throw new XPathFactoryConfigurationException("No XPathFactory implementation found for the object model: " + model);
        return newInstance();
    }

    public static XPathFactory newInstance(String model, String name, ClassLoader from) throws XPathFactoryConfigurationException { return newInstance(model); }
    public abstract boolean isObjectModelSupported(String model);
    public abstract void setFeature(String name, boolean on) throws XPathFactoryConfigurationException;
    public abstract boolean getFeature(String name) throws XPathFactoryConfigurationException;
    public abstract void setXPathVariableResolver(XPathVariableResolver one);
    public abstract void setXPathFunctionResolver(XPathFunctionResolver one);
    public abstract XPath newXPath();
}
