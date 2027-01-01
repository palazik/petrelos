// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.os.LocaleList;

public class LocaleManager {
    private LocaleList own = LocaleList.getEmptyLocaleList();

    private LocaleManager() {}

    public void setApplicationLocales(LocaleList locales) { own = locales; }
    public LocaleList getApplicationLocales() { return own; }
    public LocaleList getApplicationLocales(String pack) { return own; }
    public LocaleList getSystemLocales() { return LocaleList.getDefault(); }
}
