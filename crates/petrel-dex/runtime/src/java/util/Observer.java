// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public interface Observer {
    void update(Observable observable, Object data);
}
