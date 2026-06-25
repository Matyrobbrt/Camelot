package net.neoforged.camelot.module.scripting.engine;

import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.EnvironmentAccess;
import org.graalvm.polyglot.PolyglotException;
import org.graalvm.polyglot.Source;
import org.graalvm.polyglot.TypeLiteral;
import org.graalvm.polyglot.Value;
import org.graalvm.polyglot.io.IOAccess;
import org.intellij.lang.annotations.Language;

import java.io.IOException;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.stream.Collectors;

public class ScriptContext implements AutoCloseable {
    private final ScriptingEngine engine;
    private final Context context;
    private final Value bindings;

    private int scriptCount;

    ScriptContext(ScriptingEngine engine) {
        this.engine = engine;
        this.context = Context.newBuilder("js", "regex")
                .allowNativeAccess(false)
                .allowCreateProcess(false)
                .allowEnvironmentAccess(EnvironmentAccess.NONE)
                .allowHostClassLoading(false)
                .allowValueSharing(true)
                .allowHostAccess(engine.hostAccess)
                .engine(engine.engine)
                .allowIO(IOAccess.NONE)
                .build();
        this.bindings = context.getBindings("js");
    }

    public void addParameter(String name, Object parameter) {
        bindings.putMember(name, convertToJS(parameter));
    }

    public ScriptingEngine getEngine() {
        return engine;
    }

    public Object convertToJS(Object object) {
        if (object == null) return null;
        if (object instanceof Number || object instanceof String || object instanceof Boolean) {
            return object;
        } else if (object instanceof List<?> lst) {
            //noinspection SimplifyStreamApiCallChains
            return lst.stream().map(this::convertToJS).collect(Collectors.toUnmodifiableList());
        }
        return wrap(object);
    }

    @SuppressWarnings("unchecked")
    public <Z> Z convertToJava(Value value, ConcreteType<Z> expectedType) {
        if (expectedType.type() == List.class) {
            var elementType = expectedType.generics().getFirst();
            return (Z) value.as(new TypeLiteral<List<Value>>() {})
                    .stream().map(v -> convertToJava(v, elementType))
                    .toList();
        } else if (expectedType.type().getAnnotation(FunctionalInterface.class) != null && value.canExecute()) {
            return (Z) Proxy.newProxyInstance(ScriptingEngine.class.getClassLoader(), new Class[] {expectedType.type()}, (proxy, method, args) -> {
                if (method.isDefault()) {
                    // if it's a default method, invoke it
                    return InvocationHandler.invokeDefault(proxy, method, args);
                }

                if (args == null) args = new Object[0];
                for (int i = 0; i < args.length; i++) {
                    args[i] = convertToJS(args[i]);
                }
                if (method.getReturnType() == void.class) {
                    value.executeVoid(args);
                    return null;
                }
                return convertToJava(value.execute(args), expectedType.adaptToMethod(method));
            });
        }

        var asObject = value.as(Object.class);
        if (asObject instanceof ObjectWrapper<?> wp) {
            return (Z) wp.getWrappedObject();
        }
        return (Z) asObject;
    }

    public void evaluate(@Language("js") String script) throws PolyglotException {
        evaluate(script, Object.class);
    }

    public <Z> Z evaluate(@Language("js") String script, Class<Z> returnType) throws PolyglotException {
        return evaluate(script, new ConcreteType<>(returnType));
    }

    public <Z> Z evaluate(@Language("js") String script, ConcreteType<Z> returnType) throws PolyglotException {
        try {
            final Source source = Source.newBuilder("js", script, "_evaluated_script_ " + (scriptCount++) + ".js")
                    .mimeType("application/javascript+module")
                    .build();
            final Value result = context.eval(source);

            if (result.isNull()) {
                return null;
            }

            return convertToJava(result, returnType);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private <T> ObjectWrapper<T> wrap(T toWrap) {
        return new ObjectWrapper<>(this, toWrap);
    }

    @Override
    public void close() {
        context.close();
    }
}
