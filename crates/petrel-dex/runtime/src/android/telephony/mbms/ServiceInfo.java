// SPDX-License-Identifier: GPL-3.0-or-later
package android.telephony.mbms;

import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Something that mobile networks send to everybody at once. Only such a network can tell of one. */
public class ServiceInfo {
    private ServiceInfo() {}
    public Set<Locale> getNamedContentLocales() { return Collections.emptySet(); }
    public CharSequence getNameForLocale(Locale locale) { throw new java.util.NoSuchElementException("Locale not supported"); }
    public List<Locale> getLocales() { return Collections.emptyList(); }
    public String getServiceClassName() { return null; }
    public String getServiceId() { return null; }
    public Date getSessionStartTime() { return null; }
    public Date getSessionEndTime() { return null; }
}
