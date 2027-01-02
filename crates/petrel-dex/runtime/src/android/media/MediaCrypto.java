// SPDX-License-Identifier: GPL-3.0-or-later
package android.media;

import java.util.UUID;

/** Plays locked films together with `MediaDrm`. Nothing here can unlock any. */
public final class MediaCrypto {
    public static boolean isCryptoSchemeSupported(UUID scheme) { return false; }
    public MediaCrypto(UUID scheme, byte[] data) throws MediaCryptoException { throw new MediaCryptoException("Failed to instantiate crypto object."); }
    public boolean requiresSecureDecoderComponent(String type) { return false; }
    public void setMediaDrmSession(byte[] session) throws MediaCryptoException { throw new MediaCryptoException("There are no sessions here"); }
    public void release() {}
}
