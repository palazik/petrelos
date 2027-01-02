// SPDX-License-Identifier: GPL-3.0-or-later
package javax.xml.transform;

public interface Result {
    String PI_DISABLE_OUTPUT_ESCAPING = "javax.xml.transform.disable-output-escaping",
        PI_ENABLE_OUTPUT_ESCAPING = "javax.xml.transform.enable-output-escaping";
    void setSystemId(String value);
    String getSystemId();
}
