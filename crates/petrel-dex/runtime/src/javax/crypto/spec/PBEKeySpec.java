// SPDX-License-Identifier: GPL-3.0-or-later
package javax.crypto.spec;

public class PBEKeySpec implements java.security.spec.KeySpec {
    private char[] password;
    private final byte[] salt;
    private final int rounds, bits;
    public PBEKeySpec(char[] password) { this(password, null, 0, 0); }
    public PBEKeySpec(char[] password, byte[] salt, int rounds) { this(password, salt, rounds, 0); }
    public PBEKeySpec(char[] password, byte[] salt, int rounds, int bits) { this.password = password == null ? new char[0] : password.clone(); this.salt = salt == null ? null : salt.clone(); this.rounds = rounds; this.bits = bits; }
    public char[] getPassword() { if (password == null) throw new IllegalStateException("password has been cleared"); return password.clone(); }
    public byte[] getSalt() { return salt == null ? null : salt.clone(); }
    public int getIterationCount() { return rounds; }
    public int getKeyLength() { return bits; }
    public void clearPassword() { if (password != null) java.util.Arrays.fill(password, ' '); password = null; }
}
