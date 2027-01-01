// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

/** The marks in a stream of objects, as the "Java Object Serialization Specification" has them. */
public interface ObjectStreamConstants {
    short STREAM_MAGIC = (short) 0xaced, STREAM_VERSION = 5;
    byte TC_BASE = 0x70, TC_NULL = 0x70, TC_REFERENCE = 0x71, TC_CLASSDESC = 0x72, TC_OBJECT = 0x73, TC_STRING = 0x74, TC_ARRAY = 0x75, TC_CLASS = 0x76, TC_BLOCKDATA = 0x77, TC_ENDBLOCKDATA = 0x78,
        TC_RESET = 0x79, TC_BLOCKDATALONG = 0x7a, TC_EXCEPTION = 0x7b, TC_LONGSTRING = 0x7c, TC_PROXYCLASSDESC = 0x7d, TC_ENUM = 0x7e, TC_MAX = 0x7e;
    byte SC_WRITE_METHOD = 1, SC_SERIALIZABLE = 2, SC_EXTERNALIZABLE = 4, SC_BLOCK_DATA = 8, SC_ENUM = 16;
    int baseWireHandle = 0x7e0000, PROTOCOL_VERSION_1 = 1, PROTOCOL_VERSION_2 = 2;
}
