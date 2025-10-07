package net.neoforged.camelot.api.config;

import net.neoforged.camelot.api.config.reactive.ReactiveValue;
import net.neoforged.camelot.api.config.type.OptionType;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

public interface ConfigOption<G, T> {
    T get(G target);

    void set(G target, @Nullable T value);

    String name();

    String description();

    OptionType<T> type();

    Bound<T> bindTo(G target);

    void addUpdateListener(UpdateListener<G, T> listener);

    interface Bound<T> extends Supplier<T>, ReactiveValue {
        @Override
        T get();
        void set(@Nullable T value);

        Supplier<T> cacheLocally();
    }

    @FunctionalInterface
    interface UpdateListener<G, T> {
        void onUpdate(G target, @Nullable T oldValue, @Nullable T newValue);
    }
}
