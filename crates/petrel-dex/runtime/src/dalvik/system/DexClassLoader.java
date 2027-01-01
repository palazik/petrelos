// SPDX-License-Identifier: GPL-3.0-or-later
package dalvik.system;

public class DexClassLoader extends BaseDexClassLoader {
    public DexClassLoader(String path, String made, String libraries, ClassLoader parent) {
        super(path, null, null, parent);
        throw new UnsupportedOperationException("dalvik/system/DexClassLoader is not supported");
    }
}
