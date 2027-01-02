// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public class CookieManager extends CookieHandler {
    private final CookieStore store;
    private CookiePolicy policy;

    /** Keeps them until the app ends. */
    private static final class Kept implements CookieStore {
        private final ArrayList<HttpCookie> all = new ArrayList<>();
        private final ArrayList<URI> places = new ArrayList<>();

        public synchronized void add(URI uri, HttpCookie cookie) {
            if (cookie == null) throw new NullPointerException("cookie == null");
            remove(uri, cookie);
            if (cookie.getMaxAge() == 0) return;
            all.add(cookie);
            places.add(uri);
        }

        private void clean() {
            for (int i = all.size() - 1; i >= 0; i--) if (all.get(i).hasExpired()) cut(i);
        }

        private void cut(int i) {
            all.remove(i);
            places.remove(i);
        }

        public synchronized List<HttpCookie> get(URI uri) {
            clean();
            ArrayList<HttpCookie> out = new ArrayList<>();
            for (int i = 0; i < all.size(); i++) {
                HttpCookie one = all.get(i);
                boolean same = one.getDomain() != null ? HttpCookie.domainMatches(one.getDomain(), uri.getHost()) : places.get(i) != null && String.valueOf(places.get(i).getHost()).equalsIgnoreCase(uri.getHost());
                if (same) out.add(one);
            }
            return Collections.unmodifiableList(out);
        }

        public synchronized List<HttpCookie> getCookies() {
            clean();
            return Collections.unmodifiableList(new ArrayList<>(all));
        }

        public synchronized List<URI> getURIs() {
            ArrayList<URI> out = new ArrayList<>();
            for (URI one : places) if (one != null && !out.contains(one)) out.add(one);
            return out;
        }

        public synchronized boolean remove(URI uri, HttpCookie cookie) {
            int i = all.indexOf(cookie);
            if (i >= 0) cut(i);
            return i >= 0;
        }

        public synchronized boolean removeAll() {
            boolean some = !all.isEmpty();
            all.clear();
            places.clear();
            return some;
        }
    }

    public CookieManager() { this(null, null); }

    public CookieManager(CookieStore store, CookiePolicy policy) {
        this.store = store == null ? new Kept() : store;
        this.policy = policy == null ? CookiePolicy.ACCEPT_ORIGINAL_SERVER : policy;
    }

    public void setCookiePolicy(CookiePolicy policy) { if (policy != null) this.policy = policy; }
    public CookieStore getCookieStore() { return store; }

    private static String folder(URI uri) { return uri.getPath() == null || uri.getPath().isEmpty() ? "/" : uri.getPath(); }

    private static boolean below(HttpCookie cookie, String path) {
        String own = cookie.getPath();
        return own == null || path.equals(own) || path.startsWith(own) && (own.endsWith("/") || path.charAt(own.length()) == '/');
    }

    public Map<String, List<String>> get(URI uri, Map<String, List<String>> asked) throws IOException {
        boolean safe = "https".equalsIgnoreCase(uri.getScheme());
        ArrayList<HttpCookie> fit = new ArrayList<>();
        for (HttpCookie one : store.get(uri)) if (below(one, folder(uri)) && (safe || !one.getSecure())) fit.add(one);
        if (fit.isEmpty()) return Collections.emptyMap();
        fit.sort((a, b) -> Integer.compare(String.valueOf(b.getPath()).length(), String.valueOf(a.getPath()).length()));
        ArrayList<String> texts = new ArrayList<>();
        for (HttpCookie one : fit) texts.add(one.getName() + "=" + one.getValue());
        return Collections.singletonMap("Cookie", Collections.singletonList(String.join("; ", texts)));
    }

    public void put(URI uri, Map<String, List<String>> answered) throws IOException {
        for (Map.Entry<String, List<String>> field : answered.entrySet()) {
            if (!"Set-Cookie".equalsIgnoreCase(field.getKey()) && !"Set-Cookie2".equalsIgnoreCase(field.getKey())) continue;
            for (String text : field.getValue()) {
                List<HttpCookie> all;
                try {
                    all = HttpCookie.parse(text);
                } catch (IllegalArgumentException e) {
                    continue;
                }
                for (HttpCookie one : all) {
                    if (one.getDomain() == null) one.setDomain(uri.getHost());
                    if (one.getPath() == null) one.setPath(folder(uri).substring(0, folder(uri).lastIndexOf('/') + 1));
                    if (policy.shouldAccept(uri, one)) store.add(uri, one);
                }
            }
        }
    }
}
