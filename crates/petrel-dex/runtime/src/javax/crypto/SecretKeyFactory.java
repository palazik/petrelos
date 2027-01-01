// SPDX-License-Identifier: GPL-3.0-or-later
package javax.crypto;

import java.nio.charset.StandardCharsets;
import java.security.NoSuchAlgorithmException;
import java.security.spec.InvalidKeySpecException;
import java.security.spec.KeySpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

public class SecretKeyFactory {
    private final String name;
    private final int kind;
    private SecretKeyFactory(String name, int kind) { this.name = name; this.kind = kind; }

    public static SecretKeyFactory getInstance(String name) throws NoSuchAlgorithmException {
        String start = "PBKDF2WITHHMAC", big = name.toUpperCase();
        int kind = big.startsWith(start) ? petrel.Secret.kind(big.substring(start.length()).replace("AND8BIT", "")) : 0;
        if (kind == 0) throw new NoSuchAlgorithmException(name + " SecretKeyFactory not available");
        return new SecretKeyFactory(name, kind);
    }

    public static SecretKeyFactory getInstance(String name, String provider) throws NoSuchAlgorithmException { return getInstance(name); }
    public final String getAlgorithm() { return name; }

    public final SecretKey generateSecret(KeySpec spec) throws InvalidKeySpecException {
        if (!(spec instanceof PBEKeySpec)) throw new InvalidKeySpecException("Expected a PBEKeySpec");
        PBEKeySpec one = (PBEKeySpec) spec;
        if (one.getSalt() == null || one.getIterationCount() <= 0) throw new InvalidKeySpecException("Salt and iterations are needed");
        int length = one.getKeyLength() / 8;
        if (length == 0) length = kind == 1 ? 20 : kind / 8;
        return new SecretKeySpec(petrel.Secret.stretch(kind, new String(one.getPassword()).getBytes(StandardCharsets.UTF_8), one.getSalt(), one.getIterationCount(), length), name);
    }
}
