// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.pm;

public class FeatureInfo {
    public static final int GL_ES_VERSION_UNDEFINED = 0, FLAG_REQUIRED = 1;

    public String name;
    public int version, reqGlEsVersion, flags;

    public String getGlEsVersion() { return (reqGlEsVersion >> 16) + "." + (reqGlEsVersion & 0xffff); }
}
