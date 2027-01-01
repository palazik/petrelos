// SPDX-License-Identifier: GPL-3.0-or-later
package dalvik.system;

public class BaseDexClassLoader extends ClassLoader {
    public BaseDexClassLoader(String path, java.io.File made, String libraries, ClassLoader parent) {
        super(parent);
    }
}
