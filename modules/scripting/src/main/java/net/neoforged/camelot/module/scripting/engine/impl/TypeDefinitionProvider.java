package net.neoforged.camelot.module.scripting.engine.impl;

import net.neoforged.camelot.module.scripting.engine.ScriptingEngine;

public interface TypeDefinitionProvider<Z> {
    Class<Z> getDefiningClass();

    default void registerTypes(ScriptingEngine engine) {}

    default void registerStaticExtensions(ScriptingEngine engine) {}

    default void registerExtensions(ScriptingEngine engine, Z owner) {}
}
