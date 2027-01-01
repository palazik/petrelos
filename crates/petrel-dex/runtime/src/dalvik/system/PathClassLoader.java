// SPDX-License-Identifier: GPL-3.0-or-later
package dalvik.system;

public class PathClassLoader extends BaseDexClassLoader {
    public PathClassLoader(String path, ClassLoader parent) {
        super(path, null, null, parent);
    }
}
