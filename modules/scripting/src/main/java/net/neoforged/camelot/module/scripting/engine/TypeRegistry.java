package net.neoforged.camelot.module.scripting.engine;

import net.neoforged.camelot.module.scripting.engine.impl.IndentingWriter;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public final class TypeRegistry {
    private final Map<Class<?>, TypeDefinition<?>> types = new IdentityHashMap<>();

    TypeRegistry() {}

    @SuppressWarnings("unchecked")
    public <T> TypeDefinition<T> getType(Class<T> type) {
        var def = types.get(type);
        if (def == null) {
            def = new TypeDefinition<>(type);
            types.put(type, def);
        }
        return (TypeDefinition<T>) def;
    }

    public String generateTypeDefinition() {
        var writer = new IndentingWriter();
        for (var type : types.values()) {
            if (!type.isEmpty()) {
                type.appendTypeDefinition(writer);
            }
        }
        return writer.toString();
    }

    private String writeConcreteType(ConcreteType<?> concrete) {
        var type = concrete.type();
        if (type == boolean.class || type == Boolean.class) {
            return "boolean";
        } else if (Number.class.isAssignableFrom(type) || type.isPrimitive()) {
            return "number";
        } else if (type == String.class) {
            return "string";
        } else if (type == List.class) {
            return writeConcreteType(concrete.generics().getFirst()) + "[]";
        }
        return type.getSimpleName();
    }

    public final class TypeDefinition<T> implements TypeDefiner<T> {
        private final Class<?> type;
        final List<TypeDefinition<? super T>> parents = new ArrayList<>(1);

        final Map<String, ExecutableInformation<T>> executables = new HashMap<>();

        public TypeDefinition(Class<?> type) {
            this.type = type;

            var parentSet = new HashSet<Class<?>>();
            if (type.getSuperclass() != null) {
                addParent(type.getSuperclass(), parentSet);
            }
            for (Class<?> iface : type.getInterfaces()) {
                addParent(iface, parentSet);
            }
        }

        public String getSimpleName() {
            return type.getSimpleName();
        }

        public void appendTypeDefinition(IndentingWriter writer) {
            writer.append("export interface ").append(getSimpleName());

            var nonEmptyParents = parents.stream().filter(Predicate.not(TypeDefinition::isEmpty))
                    .map(TypeDefinition::getSimpleName).collect(Collectors.joining(", "));
            if (!nonEmptyParents.isEmpty()) {
                writer.append(" extends ").append(nonEmptyParents);
            }

            writer.appendln(" {").indent();

            executables.forEach((name, exec) -> {
                if (!exec.documentation().isBlank()) {
                    writer.appendln("/**");
                    for (String line : exec.documentation().split("\n")) {
                        writer.appendln(" * " + line);
                    }
                    writer.appendln(" */");
                }
                if (exec.field()) {
                    writer.append(name).append(": ").append(writeConcreteType(exec.returnType)).appendln(";");
                } else {
                    if (!name.equals("execute")) writer.append(name);
                    writer.append("(");
                    for (int i = 0; i < exec.parameters().size(); i++) {
                        writer.append(exec.parameters().get(i).name()).append(": ").append(writeConcreteType(exec.parameters().get(i).type()));
                        if (i < exec.parameters.size() - 1) writer.append(", ");
                    }
                    writer.append(")");
                    writer.append(": ").append(writeConcreteType(exec.returnType()));

                    writer.appendln(";");
                }
            });

            writer.outdent().appendln("}");
        }

        public boolean isEmpty() {
            return executables.isEmpty() && parents.stream().allMatch(TypeDefinition::isEmpty);
        }

        public <Z> void registerMethod(String name, String documentation, ConcreteType<Z> returnType, List<NamedParameter> parameters, Executable<T, Z> function) {
            executables.put(name, new ExecutableInformation<>(
                    documentation, returnType, parameters, function, false
            ));
        }

        public <Z> void registerField(String name, String documentation, ConcreteType<Z> fieldType, BiFunction<ScriptContext, T, Z> function) {
            executables.put(name, new ExecutableInformation<>(documentation, fieldType, List.of(), (context, object, _) -> function.apply(context, object), true));
        }

        public <Z> void registerProperty(String name, String documentation, ConcreteType<Z> fieldType, BiFunction<ScriptContext, T, Z> function) {
            registerField(name, documentation, fieldType, function);
            registerMethod("get" + Character.toUpperCase(name.charAt(0)) + name.substring(1), documentation, fieldType, List.of(), (context, object, _) -> function.apply(context, object));
        }

        @SuppressWarnings("unchecked")
        private void addParent(Class<?> cls, Set<Class<?>> set) {
            if (set.add(cls)) {
                var definition = getType(cls);
                parents.add((TypeDefinition<? super T>) definition);
                definition.parents.forEach(t -> {
                    if (set.add(t.type)) parents.add((TypeDefinition<? super T>) t);
                });
            }
        }
    }

    public record ExecutableInformation<T>(
            String documentation,
            ConcreteType<?> returnType,
            List<NamedParameter> parameters,
            Executable<T, ?> function,
            boolean field
    ) {
    }

    @FunctionalInterface
    public interface Executable<T, R> {
        R apply(ScriptContext context, T object, List<Object> parameters);
    }
}
