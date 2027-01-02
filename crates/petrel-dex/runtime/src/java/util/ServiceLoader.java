// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

import java.util.function.Supplier;

/** Finds the makers that an APK lists below `META-INF/services`. */
public final class ServiceLoader<S> implements Iterable<S> {
    private final Class<S> service;
    private final ArrayList<S> all = new ArrayList<>();
    private boolean loaded;

    private ServiceLoader(Class<S> service) { this.service = service; }
    public static <S> ServiceLoader<S> load(Class<S> service) { return new ServiceLoader<>(service); }
    public static <S> ServiceLoader<S> load(Class<S> service, ClassLoader loader) { return new ServiceLoader<>(service); }
    public static <S> ServiceLoader<S> loadInstalled(Class<S> service) { return new ServiceLoader<>(service); }

    public synchronized void reload() {
        all.clear();
        loaded = false;
    }

    /** A maker that is known, and that makes its thing when it is asked. */
    public interface Provider<S> extends Supplier<S> {
        Class<? extends S> type();
        S get();
    }

    public java.util.stream.Stream<Provider<S>> stream() {
        return found().stream().map(one -> new Provider<S>() {
            @SuppressWarnings("unchecked") public Class<? extends S> type() { return (Class<? extends S>) one.getClass(); }
            public S get() { return one; }
        });
    }

    private synchronized List<S> found() {
        if (loaded) return all;
        loaded = true;
        byte[] list = petrel.Host.packed("META-INF/services/" + service.getName());
        if (list == null) return all;
        for (String line : new String(list, java.nio.charset.StandardCharsets.UTF_8).split("\n")) {
            int note = line.indexOf('#');
            String name = (note < 0 ? line : line.substring(0, note)).trim();
            if (name.isEmpty()) continue;
            try {
                all.add(service.cast(Class.forName(name).getDeclaredConstructor().newInstance()));
            } catch (Throwable e) {
                throw new ServiceConfigurationError(service.getName() + ": Provider " + name + " could not be instantiated", e);
            }
        }
        return all;
    }

    public Iterator<S> iterator() { return Collections.unmodifiableList(found()).iterator(); }
    public Optional<S> findFirst() { return found().isEmpty() ? Optional.<S>empty() : Optional.of(found().get(0)); }
    public String toString() { return "java.util.ServiceLoader[" + service.getName() + "]"; }
}
