package net.neoforged.camelot.module.scripting.engine;

import net.neoforged.camelot.module.scripting.engine.impl.TypeDefinitionProvider;
import net.neoforged.camelot.module.scripting.engine.impl.TypeDefinitionProviders;
import org.graalvm.polyglot.Engine;
import org.graalvm.polyglot.HostAccess;

public class ScriptingEngine {
    final TypeRegistry typeRegistry = new TypeRegistry();
    final Engine engine = Engine.newBuilder()
            .allowExperimentalOptions(true)
            .option("js.console", "false")
            // .option("js.nashorn-compat", "true") // - nashorn compat breaks destructuring
            .option("js.disable-eval", "true")
            .option("js.load", "false")
            .option("log.level", "OFF")
            .build();
    final HostAccess hostAccess = HostAccess.newBuilder()
            .allowAccessAnnotatedBy(HostAccess.Export.class)
            .allowImplementationsAnnotatedBy(HostAccess.Implementable.class)
            .allowImplementationsAnnotatedBy(FunctionalInterface.class)
            .allowListAccess(true)
            .allowMapAccess(true)
            .allowArrayAccess(true)
            .build();

    public ScriptContext newContext() {
        return new ScriptContext(this);
    }

    public <T> TypeDefiner<T> defineType(Class<T> type) {
        return typeRegistry.getType(type);
    }

    public void registerTypes(Class<?>... types) {
        for (Class<?> type : types) {
            var provider = TypeDefinitionProviders.get(type);
            if (provider == null) {
                throw new IllegalArgumentException("Found no type definition provider for type " + type + ". Did you forget the annotation processor?");
            }
            provider.registerTypes(this);
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public void registerExtensionFunctions(Object extensionContainer) {
        if (extensionContainer instanceof Class<?> cls) {
            var provider = TypeDefinitionProviders.get(cls);
            if (provider == null) {
                throw new IllegalArgumentException("Found no type definition provider for extensions contained in " + cls + ". Did you forget the annotation processor?");
            }
            provider.registerStaticExtensions(this);
        } else {
            var provider = (TypeDefinitionProvider) TypeDefinitionProviders.get(extensionContainer.getClass());
            if (provider == null) {
                throw new IllegalArgumentException("Found no type definition provider for extensions contained in " + extensionContainer.getClass() + ". Did you forget the annotation processor?");
            }
            provider.registerExtensions(this, extensionContainer);
        }
    }

    public String generateTypeDefinition() {
        return typeRegistry.generateTypeDefinition();
    }
}
