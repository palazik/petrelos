// SPDX-License-Identifier: GPL-3.0-or-later
package android.webkit;

/** A text, and maybe ends of channels, for the other side. */
public class WebMessage {
    private final String data;
    private final WebMessagePort[] ports;

    public WebMessage(String data) { this(data, null); }
    public WebMessage(String data, WebMessagePort[] ports) { this.data = data; this.ports = ports; }
    public String getData() { return data; }
    public WebMessagePort[] getPorts() { return ports; }
}
