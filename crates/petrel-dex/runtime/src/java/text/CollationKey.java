// SPDX-License-Identifier: GPL-3.0-or-later
package java.text;

public abstract class CollationKey implements Comparable<CollationKey> {
    private final String source;
    protected CollationKey(String source) { this.source = java.util.Objects.requireNonNull(source); }
    public abstract int compareTo(CollationKey other);
    public abstract byte[] toByteArray();
    public String getSourceString() { return source; }
}
