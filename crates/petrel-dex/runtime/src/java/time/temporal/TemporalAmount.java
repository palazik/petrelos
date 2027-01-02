// SPDX-License-Identifier: GPL-3.0-or-later
package java.time.temporal;

import java.util.List;

public interface TemporalAmount {
    long get(TemporalUnit unit);
    List<TemporalUnit> getUnits();
    Temporal addTo(Temporal temporal);
    Temporal subtractFrom(Temporal temporal);
}
