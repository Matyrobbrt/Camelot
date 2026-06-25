package net.neoforged.camelot.module.scripting.ap;

import com.sun.source.doctree.DocCommentTree;
import com.sun.source.util.DocTrees;
import org.intellij.lang.annotations.Language;
import org.jetbrains.annotations.Nullable;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.annotation.processing.SupportedSourceVersion;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.PackageElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.tools.StandardLocation;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@SupportedSourceVersion(SourceVersion.RELEASE_25)
@SupportedAnnotationTypes({"net.neoforged.camelot.module.scripting.ap.ScriptExtensionFunction", "net.neoforged.camelot.module.scripting.ap.ScriptFunction"})
public class ScriptingAnnotationProcessor extends AbstractProcessor {
    public static final String SCRIPT_CONTEXT = "net.neoforged.camelot.module.scripting.ScriptContext";

    private DocTrees docTrees;

    @Override
    public synchronized void init(ProcessingEnvironment processingEnv) {
        super.init(processingEnv);
        docTrees = DocTrees.instance(processingEnv);
    }

    @Override
    public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment roundEnv) {
        try {
            Map<TypeElement, Definitions> definitionsPerClass = new HashMap<>();
            for (Element element : roundEnv.getElementsAnnotatedWith(ScriptFunction.class)) {
                var method = (ExecutableElement) element;
                definitionsPerClass.computeIfAbsent((TypeElement) element.getEnclosingElement(), Definitions::new).functions.add(method);
            }

            for (Element element : roundEnv.getElementsAnnotatedWith(ScriptExtensionFunction.class)) {
                var method = (ExecutableElement) element;
                var def = definitionsPerClass.computeIfAbsent((TypeElement) element.getEnclosingElement(), Definitions::new);
                if (method.getModifiers().contains(Modifier.STATIC)) {
                    def.staticExtensions.add(method);
                } else {
                    def.instanceExtensions.add(method);
                }
            }

            var providerNames = new ArrayList<String>();

            for (var entry : definitionsPerClass.entrySet()) {
                var clazz = entry.getKey();
                // TODO - we should use $ for inner classes
                var name = getPackageName(clazz) + "." + clazz.getSimpleName() + "_TypeDefinitionProvider";
                providerNames.add(name);
                var file = processingEnv.getFiler().createSourceFile(name);
                try (var writer = file.openWriter()) {
                    writer.append(createClass(clazz, entry.getValue(), clazz.getSimpleName() + "_TypeDefinitionProvider"));
                }
            }

            if (!providerNames.isEmpty()) {
                try (var writer = processingEnv.getFiler().createResource(StandardLocation.CLASS_OUTPUT, "", "META-INF/services/net.neoforged.camelot.module.scripting.engine.impl.TypeDefinitionProvider").openWriter()) {
                    for (String providerName : providerNames) {
                        writer.append(providerName).append('\n');
                    }
                }
            }

            return true;
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private String createClass(TypeElement defining, Definitions definitions, String providerName) {
        @Language("JAVA")
        String str = """
                package $pkg;
                
                import net.neoforged.camelot.module.scripting.engine.*;
                import net.neoforged.camelot.module.scripting.engine.impl.*;
                
                import java.util.List;
                
                @SuppressWarnings({"unchecked", "rawtypes"})
                public class $name implements TypeDefinitionProvider<$defining> {
                    @Override
                    public Class<$defining> getDefiningClass() {
                        return $defining.class;
                    }
                
                    @Override
                    public void registerTypes(ScriptingEngine engine) {
                        $typeFunctions
                    }

                    @Override
                    public void registerStaticExtensions(ScriptingEngine engine) {
                        $staticExt
                    }

                    @Override
                    public void registerExtensions(ScriptingEngine engine, $defining owner) {
                        $instanceExt
                    }
                }""";
        return str.replace("$name", providerName)
                .replace("$pkg", getPackageName(defining))
                .replace("$defining", defining.getQualifiedName())
                .replace("$typeFunctions", definitions.functions().stream()
                        .map(method -> definition(
                                method, defining.asType(), method.getParameters().stream(), invoke(method, "object", false)
                        ))
                        .collect(Collectors.joining("\n        ")))
                .replace("$staticExt", definitions.staticExtensions().stream()
                        .map(method -> definition(
                                method, method.getParameters().getFirst().asType(), method.getParameters().stream().skip(1), invoke(method, null, true)
                        ))
                        .collect(Collectors.joining("\n        ")))
                .replace("$instanceExt", definitions.instanceExtensions().stream()
                        .map(method -> definition(
                                method, method.getParameters().getFirst().asType(), method.getParameters().stream().skip(1), invoke(method, "owner", true)
                        ))
                        .collect(Collectors.joining("\n        ")))
                ;
    }

    private String definition(ExecutableElement method, TypeMirror target, Stream<? extends VariableElement> parameters, String invocation) {
        boolean isField = (method.getAnnotation(ScriptExtensionFunction.class) != null && method.getAnnotation(ScriptExtensionFunction.class).field())
                || (method.getAnnotation(ScriptFunction.class) != null && method.getAnnotation(ScriptFunction.class).field());
        if (isField) {
            return "engine.defineType(" + getQualifiedName(target) + ".class).registerField(\"" +
                    method.getSimpleName() + "\", \"" + extractDocumentation(method) + "\", " + convertToConcreteType(method.getReturnType()) +
                    ", " + "(context, object) -> {\n" + invocation + "\n});";
        }

        return "engine.defineType(" + getQualifiedName(target) + ".class).registerMethod(\"" +
                method.getSimpleName() + "\", \"" + extractDocumentation(method) + "\", " + convertToConcreteType(method.getReturnType()) +
                ", java.util.List.of(" + parameters
                    .filter(t -> !is(t.asType(), SCRIPT_CONTEXT))
                    .map(p -> "new NamedParameter(\"" + p.getSimpleName() + "\", " + convertToConcreteType(p.asType()) + ")")
                    .collect(Collectors.joining(", ")) + "), " +
                "(context, object, parameters) -> {\n" + invocation + "\n});";
    }

    private String invoke(ExecutableElement method, @Nullable String targetVar, boolean withObjectAsArgument) {
        var invocation = new StringBuilder();
        invocation.append(targetVar == null ? ((TypeElement) method.getEnclosingElement()).getQualifiedName() : targetVar)
                .append(".")
                .append(method.getSimpleName())
                .append("(");

        List<String> arguments = new ArrayList<>(1);
        if (withObjectAsArgument) {
            arguments.add("object");
        }

        int paramIndex = 0;
        for (int i = withObjectAsArgument ? 1 : 0; i < method.getParameters().size(); i++) {
            var qualified = getQualifiedName(method.getParameters().get(i).asType());
            if (qualified.equals(SCRIPT_CONTEXT)) {
                arguments.add("context");
            } else {
                arguments.add("(" + qualified + ") parameters.get(" + paramIndex + ")");
                paramIndex++;
            }
        }

        invocation.append(String.join(", ", arguments));
        invocation.append(")");

        if (method.getReturnType().getKind() == TypeKind.VOID) {
            return invocation + ";\n return null;";
        } else {
            return "return " + invocation + ";";
        }
    }

    private static String getQualifiedName(TypeMirror typeMirror) {
        if (typeMirror instanceof DeclaredType dt) {
            Element element = dt.asElement();
            if (element instanceof TypeElement tp) {
                return tp.getQualifiedName().toString();
            }
        }
        // For primitives, arrays, or other types, fallback to toString()
        return typeMirror.toString();
    }

    private String convertToConcreteType(TypeMirror typeMirror) {
        if (typeMirror instanceof DeclaredType declared && !declared.getTypeArguments().isEmpty()) {
            return "new ConcreteType<>(" + getQualifiedName(typeMirror) + ".class, List.of(" + declared.getTypeArguments().stream()
                    .map(this::convertToConcreteType).collect(Collectors.joining(", ")) + "))";
        }
        return "new ConcreteType<>(" + getQualifiedName(typeMirror) + ".class" + ")";
    }

    private String extractDocumentation(Element element) {
        DocCommentTree docComment = docTrees.getDocCommentTree(element);
        if (docComment != null) {
            return docComment.toString()
                    .replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                    .replace("\n", "\\n")
                    .replace("\r", "\\r")
                    .replace("\t", "\\t");
        }

        return "";
    }

    private static boolean is(TypeMirror mirror, String fqn) {
        return getQualifiedName(mirror).equals(fqn);
    }

    private static String getPackageName(TypeElement tp) {
        while (tp.getEnclosingElement() instanceof TypeElement parent) {
            tp = parent;
        }
        return ((PackageElement) tp.getEnclosingElement()).getQualifiedName().toString();
    }

    record Definitions(List<ExecutableElement> functions, List<ExecutableElement> staticExtensions, List<ExecutableElement> instanceExtensions) {
        Definitions(TypeElement el) {
            this(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        }
    }
}
