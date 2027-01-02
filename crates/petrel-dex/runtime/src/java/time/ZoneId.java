// SPDX-License-Identifier: GPL-3.0-or-later
package java.time;

import java.time.format.TextStyle;
import java.time.temporal.*;
import java.time.zone.ZoneRules;
import java.time.zone.ZoneRulesException;
import java.util.*;

public abstract class ZoneId implements java.io.Serializable {
    public static final Map<String, String> SHORT_IDS;

    static {
        String[] all = ("ACT Australia/Darwin AET Australia/Sydney AGT America/Argentina/Buenos_Aires ART Africa/Cairo AST America/Anchorage "
                + "BET America/Sao_Paulo BST Asia/Dhaka CAT Africa/Harare CNT America/St_Johns CST America/Chicago CTT Asia/Shanghai "
                + "EAT Africa/Addis_Ababa ECT Europe/Paris IET America/Indiana/Indianapolis IST Asia/Kolkata JST Asia/Tokyo MIT Pacific/Apia "
                + "NET Asia/Yerevan NST Pacific/Auckland PLT Asia/Karachi PNT America/Phoenix PRT America/Puerto_Rico PST America/Los_Angeles "
                + "SST Pacific/Guadalcanal VST Asia/Ho_Chi_Minh EST -05:00 MST -07:00 HST -10:00").split(" ");
        Map<String, String> ids = new HashMap<>();
        for (int i = 0; i < all.length; i += 2) ids.put(all[i], all[i + 1]);
        SHORT_IDS = Collections.unmodifiableMap(ids);
    }

    ZoneId() {}

    public static ZoneId systemDefault() { return TimeZone.getDefault().toZoneId(); }
    public static Set<String> getAvailableZoneIds() { return new HashSet<>(Arrays.asList(ZoneRules.petrelNames())); }

    public static ZoneId of(String id, Map<String, String> more) {
        String other = more.get(id);
        return of(other == null ? id : other);
    }

    public static ZoneId of(String id) {
        if (id.length() < 2 || id.startsWith("+") || id.startsWith("-")) return ZoneOffset.of(id);
        int start = id.startsWith("UTC") || id.startsWith("GMT") ? 3 : id.startsWith("UT") ? 2 : 0;
        if (start > 0 && id.length() == start) return new Region(id, ZoneOffset.UTC.getRules());
        if (start > 0 && (id.charAt(start) == '+' || id.charAt(start) == '-')) {
            try {
                return ofOffset(id.substring(0, start), ZoneOffset.of(id.substring(start)));
            } catch (DateTimeException e) {
                throw new DateTimeException("Invalid ID for offset-based ZoneId: " + id, e);
            }
        }
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            if (!(c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || i > 0 && (c >= '0' && c <= '9' || "/._+-~".indexOf(c) >= 0))) {
                throw new DateTimeException("Invalid ID for region-based ZoneId, invalid format: " + id);
            }
        }
        ZoneRules rules = ZoneRules.petrelNamed(id);
        if (rules == null) throw new ZoneRulesException("Unknown time-zone ID: " + id);
        return new Region(id, rules);
    }

    public static ZoneId ofOffset(String prefix, ZoneOffset offset) {
        if (prefix.isEmpty()) return offset;
        if (!prefix.equals("GMT") && !prefix.equals("UTC") && !prefix.equals("UT")) throw new IllegalArgumentException("prefix should be GMT, UTC or UT, is: " + prefix);
        return new Region(offset.getTotalSeconds() == 0 ? prefix : prefix + offset.getId(), offset.getRules());
    }

    public static ZoneId from(TemporalAccessor temporal) {
        ZoneId zone = temporal.query(TemporalQueries.zone());
        if (zone == null) throw Month.cannot("ZoneId", temporal, null);
        return zone;
    }

    public abstract String getId();
    public abstract ZoneRules getRules();

    public String getDisplayName(TextStyle style, Locale locale) {
        return new java.time.format.DateTimeFormatterBuilder().appendZoneText(style).toFormatter(locale).format(new TemporalAccessor() {
            public boolean isSupported(TemporalField field) { return false; }
            public long getLong(TemporalField field) { throw new UnsupportedTemporalTypeException("Unsupported field: " + field); }

            @SuppressWarnings("unchecked") public <R> R query(TemporalQuery<R> query) {
                return query == TemporalQueries.zoneId() ? (R) ZoneId.this : TemporalAccessor.super.query(query);
            }
        });
    }

    public ZoneId normalized() {
        ZoneRules rules = getRules();
        return rules.isFixedOffset() ? rules.getOffset(Instant.EPOCH) : this;
    }

    public boolean equals(Object other) { return other instanceof ZoneId && getId().equals(((ZoneId) other).getId()); }
    public int hashCode() { return getId().hashCode(); }
    public String toString() { return getId(); }

    private static final class Region extends ZoneId {
        private final String id;
        private final ZoneRules rules;

        Region(String id, ZoneRules rules) {
            this.id = id;
            this.rules = rules;
        }

        public String getId() { return id; }
        public ZoneRules getRules() { return rules; }
    }
}
