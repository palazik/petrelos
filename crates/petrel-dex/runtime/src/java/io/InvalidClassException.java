// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public class InvalidClassException extends ObjectStreamException {
    public String classname;
    public InvalidClassException(String reason) { super(reason); }

    public InvalidClassException(String type, String reason) {
        super(reason);
        classname = type;
    }

    public String getMessage() { return classname == null ? super.getMessage() : classname + "; " + super.getMessage(); }
}
