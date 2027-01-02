// SPDX-License-Identifier: GPL-3.0-or-later
package android.media;

public interface MediaDrmThrowable {
    default int getVendorError() { return 0; }
    default int getOemError() { return 0; }
    default int getErrorContext() { return 0; }
}
