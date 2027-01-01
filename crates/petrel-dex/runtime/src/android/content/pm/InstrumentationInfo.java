// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.pm;

public class InstrumentationInfo extends PackageItemInfo {
    public String targetPackage, targetProcesses, sourceDir, publicSourceDir, dataDir;
    public boolean handleProfiling, functionalTest;
}
