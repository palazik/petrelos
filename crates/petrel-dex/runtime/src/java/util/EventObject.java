// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public class EventObject implements java.io.Serializable {
    protected transient Object source;

    public EventObject(Object source) {
        this.source = source;
    }

    public Object getSource() { return source; }
}
