package net.neoforged.camelot.module.scripting.test;

import net.neoforged.camelot.module.scripting.engine.ConcreteType;
import net.neoforged.camelot.module.scripting.engine.ScriptingEngine;
import net.neoforged.camelot.module.scripting.ap.ScriptExtensionFunction;
import net.neoforged.camelot.module.scripting.ap.ScriptFunction;

import java.util.List;

public class Tester {
    static void main() {
        var engine = new ScriptingEngine();

        engine.registerTypes(Interfaceable.class, Thingy.class);
        engine.registerExtensionFunctions(Tester.class);

        @FunctionalInterface
        interface Summer {
            int sum(int a, int b);
        }
        Summer func = null;

        try (var context = engine.newContext()) {
            context.addParameter("thingy", new Thingy(4, 5, 6));
            System.out.println(context.evaluate("thingy.log(); thingy.sum(20) + thingy.a", Integer.class));

            @FunctionalInterface
            interface Adapter<T> {
                List<T> ret();
            }

            context.evaluate("((a, b) => a+b)", new ConcreteType<>(Adapter.class, List.of(
                    new ConcreteType<>(Integer.class)
            ))).ret();

            func = context.evaluate("((a, b) => a + b)", Summer.class);

            System.out.println(func.sum(13, 14));
            System.out.println(func.sum(1000, 10));
        }

        System.out.println(func.sum(10, 20));
    }

    record Thingy(@ScriptFunction(field = true) int a, int b, int c) implements Interfaceable {
        @Override
        public int sum(int multiplier) {
            return (a+b+c)*multiplier;
        }
    }

    interface Interfaceable {
        @ScriptFunction
        int sum(int multiplier);
    }

    @ScriptExtensionFunction
    public static void log(Thingy thingy) {
        System.out.println(thingy);
    }
}
