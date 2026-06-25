package net.neoforged.camelot.module.scripting.engine;

import java.util.List;
import java.util.function.BiFunction;

public interface TypeDefiner<T> {
    <Z> void registerMethod(String name, String documentation, ConcreteType<Z> returnType, List<NamedParameter> parameters, TypeRegistry.Executable<T, Z> function);
    <Z> void registerField(String name, String documentation, ConcreteType<Z> fieldType, BiFunction<ScriptContext, T, Z> getter);
}
