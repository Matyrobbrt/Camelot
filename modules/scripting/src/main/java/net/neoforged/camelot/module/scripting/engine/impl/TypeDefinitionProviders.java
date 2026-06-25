package net.neoforged.camelot.module.scripting.engine.impl;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.ServiceLoader;

public class TypeDefinitionProviders {
    public static final Map<Class<?>, TypeDefinitionProvider<?>> PROVIDERS;

    static {
        var prov = new IdentityHashMap<Class<?>, TypeDefinitionProvider<?>>();
        ServiceLoader.load(TypeDefinitionProvider.class)
                .forEach(pv -> prov.put(pv.getDefiningClass(), pv));
        PROVIDERS = Collections.unmodifiableMap(prov);
    }

    @SuppressWarnings("unchecked")
    public static <T> TypeDefinitionProvider<T> get(Class<T> type) {
        return (TypeDefinitionProvider<T>) PROVIDERS.get(type);
    }
}
