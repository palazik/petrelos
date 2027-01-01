// SPDX-License-Identifier: GPL-3.0-or-later
package android.content;

import android.net.Uri;
import java.util.ArrayList;
import java.util.List;

/** Gives each kind of address a number. `#` stands for a number in it and `*` for any text. */
public class UriMatcher {
    public static final int NO_MATCH = -1;

    private final int root;
    private final ArrayList<String[]> patterns = new ArrayList<>();
    private final ArrayList<Integer> codes = new ArrayList<>();

    public UriMatcher(int code) {
        root = code;
    }

    public void addURI(String authority, String path, int code) {
        if (code < 0) throw new IllegalArgumentException("code " + code + " is invalid: it must be positive");
        if (path != null && path.startsWith("/")) path = path.substring(1);
        String[] parts = path == null || path.isEmpty() ? new String[0] : path.split("/");
        String[] all = new String[parts.length + 1];
        all[0] = authority;
        System.arraycopy(parts, 0, all, 1, parts.length);
        patterns.add(all);
        codes.add(code);
    }

    public int match(Uri uri) {
        List<String> parts = uri.getPathSegments();
        if (parts.isEmpty() && uri.getAuthority() == null) return root;
        // A text that fits exactly is better than a number, and a number is better than anything.
        int best = -1, points = -1;
        for (int i = 0; i < patterns.size(); i++) {
            String[] own = patterns.get(i);
            if (own.length != parts.size() + 1 || !own[0].equals(uri.getAuthority())) continue;
            int sum = 0;
            for (int j = 1; j < own.length && sum >= 0; j++) {
                String part = parts.get(j - 1);
                int point = own[j].equals(part) ? 2 : own[j].equals("#") && digits(part) ? 1 : own[j].equals("*") ? 0 : -1;
                sum = point < 0 ? -1 : sum * 3 + point;
            }
            if (sum > points) {
                points = sum;
                best = codes.get(i);
            }
        }
        return best;
    }

    private static boolean digits(String text) {
        for (int i = 0; i < text.length(); i++) if (text.charAt(i) < '0' || text.charAt(i) > '9') return false;
        return !text.isEmpty();
    }
}
