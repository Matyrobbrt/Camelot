package net.neoforged.camelot.module.scripting.engine;

import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

public record ConcreteType<Z>(Class<? extends Z> type, List<ConcreteType<?>> generics) {
    public ConcreteType(Class<? extends Z> type) {
        this(type, List.of());
    }

    public ConcreteType<?> adaptToMethod(Method method) {
        return adapt(method.getGenericReturnType(), method.getReturnType());
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private ConcreteType<?> adapt(Type type, Class<?> fallback) {
        switch (type) {
            case TypeVariable<?> var -> {
                var typeParams = this.type.getTypeParameters();
                for (int i = 0; i < typeParams.length; i++) {
                    if (Objects.equals(typeParams[i].getName(), var.getName())) {
                        return generics.get(i);
                    }
                }
            }

            case ParameterizedType param -> {
                return new ConcreteType((Class)param.getRawType(), Arrays.stream(param.getActualTypeArguments())
                        .map(tp -> adapt(tp, Object.class))
                        .toList());
            }

            default -> {}
        }

        return new ConcreteType<>(fallback);
    }
}
