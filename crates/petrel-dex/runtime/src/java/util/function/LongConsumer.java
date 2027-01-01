// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.function;

@FunctionalInterface
public interface LongConsumer {
    void accept(long value);

    default LongConsumer andThen(LongConsumer next) {
        return value -> {
            accept(value);
            next.accept(value);
        };
    }
}
