// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public class FileReader extends InputStreamReader {
    public FileReader(File file) throws FileNotFoundException {
        super(new FileInputStream(file));
    }

    public FileReader(String path) throws FileNotFoundException {
        super(new FileInputStream(path));
    }

    public FileReader(FileDescriptor file) {
        super(new FileInputStream(file));
    }
}
