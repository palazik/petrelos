// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.pm;

/** PetrelOS does not hand out who signed a package. */
public final class SigningInfo {
    public boolean hasMultipleSigners() { return false; }
    public boolean hasPastSigningCertificates() { return false; }
    public Signature[] getSigningCertificateHistory() { return new Signature[0]; }
    public Signature[] getApkContentsSigners() { return new Signature[0]; }
}
