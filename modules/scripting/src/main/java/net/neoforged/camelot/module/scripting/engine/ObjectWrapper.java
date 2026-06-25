package net.neoforged.camelot.module.scripting.engine;

import org.graalvm.polyglot.Value;
import org.graalvm.polyglot.proxy.ProxyExecutable;
import org.graalvm.polyglot.proxy.ProxyObject;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.stream.IntStream;

public class ObjectWrapper<T> implements ProxyObject, ProxyExecutable {
    private final ScriptContext context;
    private final TypeRegistry.TypeDefinition<T> type;
    private final T object;

    @SuppressWarnings("unchecked")
    public ObjectWrapper(ScriptContext context, T object) {
        this.context = context;
        this.type = (TypeRegistry.TypeDefinition<T>) context.getEngine().typeRegistry.getType(object.getClass());
        this.object = object;
    }

    @Override
    public Object execute(Value... arguments) {
        var exec = get("execute");
        if (exec == null || exec.field()) {
            throw new UnsupportedOperationException("Cannot execute on object");
        }
        return execute(exec, arguments);
    }

    @Override
    public Object getMember(String key) {
        var exec = get(key);
        if (exec == null) return null;
        if (exec.field()) {
            return context.convertToJS(exec.function().apply(context, object, List.of()));
        } else {
            return (ProxyExecutable) arguments -> execute(exec, arguments);
        }
    }

    private Object execute(TypeRegistry.ExecutableInformation<T> exec, Value[] arguments) {
        // check arguments - TODO
        return context.convertToJS(exec.function().apply(context, object, IntStream.range(0, exec.parameters().size())
                .<Object>mapToObj(i -> context.convertToJava(arguments[i], exec.parameters().get(i).type()))
                .toList()));
    }

    @Override
    public Object getMemberKeys() {
        var keys = new HashSet<>(type.executables.keySet());
        type.parents.forEach(p -> keys.addAll(p.executables.keySet()));
        return keys.toArray(String[]::new);
    }

    @Override
    public boolean hasMember(String key) {
        return get(key) != null;
    }

    @Override
    public void putMember(String key, Value value) {
        throw new UnsupportedOperationException("putMember not supported");
    }

    @Nullable
    @SuppressWarnings("unchecked")
    private TypeRegistry.ExecutableInformation<T> get(String key) {
        var exec = type.executables.get(key);
        if (exec != null) return exec;
        for (TypeRegistry.TypeDefinition<? super T> parent : type.parents) {
            var ex = parent.executables.get(key);
            if (ex != null) return (TypeRegistry.ExecutableInformation<T>) ex;
        }
        return null;
    }

    public T getWrappedObject() {
        return object;
    }

    @Override
    public String toString() {
        return "ObjectWrapper[" + object.getClass() + "]";
    }
}
