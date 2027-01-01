// SPDX-License-Identifier: GPL-3.0-or-later
package java.security;

/** There are no signatures yet, and nobody is told that one is right. */
public abstract class Signature {
    protected Signature(String name) {}
    public static Signature getInstance(String name) throws NoSuchAlgorithmException { throw new NoSuchAlgorithmException(name + " Signature not available"); }
}
