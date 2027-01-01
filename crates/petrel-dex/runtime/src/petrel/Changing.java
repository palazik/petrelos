// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

/** A text that tells when it or its spans have changed, so that a layout need not look each time. */
public interface Changing {
    int petrelEdition();
}
