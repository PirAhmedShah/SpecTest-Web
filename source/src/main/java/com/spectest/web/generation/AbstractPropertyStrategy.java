package com.spectest.web.generation;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.spectest.web.parser.JavaAstInventoryService;
import com.spectest.web.service.ValidationException;
import java.util.List;
import java.util.function.BiFunction;

/**
 * Shared base class for jqwik property template strategies (Pull Up Method refactoring).
 */
public abstract class AbstractPropertyStrategy implements PropertyTemplateStrategy {

    protected final ObjectMapper objectMapper;

    protected AbstractPropertyStrategy(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    protected JsonNode parseObject(String configJson) {
        if (configJson == null || configJson.isBlank()) {
            throw new ValidationException("Invariant config_json must be a valid JSON object.");
        }
        try {
            JsonNode node = objectMapper.readTree(configJson);
            if (!node.isObject()) {
                throw new ValidationException("Invariant config_json must be a JSON object.");
            }
            return node;
        } catch (JsonProcessingException ex) {
            throw new ValidationException("Invariant config_json is not valid JSON.");
        }
    }

    protected String renderPropertyTestClass(
            GeneratedTestContext context,
            String extraClassBody,
            BiFunction<Integer, JavaAstInventoryService.ParamInfo, String> paramFormatter,
            String bodyStatement) {
        JavaAstInventoryService.MethodSignature method = context.method();
        String fqcn = method.className();

        StringBuilder sb = new StringBuilder();
        sb.append("package ").append(sanitizeIdentifier(context.generatedPackage(), true)).append(";\n\n");
        if (fqcn.contains(".")) {
            sb.append("import ").append(fqcn).append(";\n");
        }
        sb.append("import net.jqwik.api.*;\n");
        sb.append("import net.jqwik.api.constraints.*;\n");
        sb.append("import org.junit.jupiter.api.Assertions;\n\n");
        sb.append("public class ").append(sanitizeIdentifier(context.generatedClassName(), false)).append(" {\n\n");

        if (extraClassBody != null && !extraClassBody.isBlank()) {
            sb.append(extraClassBody);
        }

        sb.append("    @Property(tries = ").append(context.sampleCount()).append(")\n");
        sb.append("    void propertyHolds(");

        List<JavaAstInventoryService.ParamInfo> params = method.parameters();
        for (int i = 0; i < params.size(); i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(paramFormatter.apply(i, params.get(i)));
        }
        sb.append(") {\n");
        sb.append(bodyStatement);
        sb.append("    }\n");
        sb.append("}\n");
        return sb.toString();
    }

    protected String buildArgumentList(int paramCount) {
        StringBuilder args = new StringBuilder();
        for (int i = 0; i < paramCount; i++) {
            if (i > 0) {
                args.append(", ");
            }
            args.append("p").append(i);
        }
        return args.toString();
    }

    protected String buildTargetCall(JavaAstInventoryService.MethodSignature method) {
        String fqcn = method.className();
        String simpleClass = fqcn.contains(".") ? fqcn.substring(fqcn.lastIndexOf('.') + 1) : fqcn;
        String args = buildArgumentList(method.parameters().size());
        return method.isStatic()
            ? simpleClass + "." + method.methodName() + "(" + args + ")"
            : "new " + simpleClass + "()." + method.methodName() + "(" + args + ")";
    }

    protected String formatValidParam(String type, String varName) {
        return switch (type) {
            case "int" -> "@ForAll @IntRange(min = 1, max = 1000) int " + varName;
            case "long" -> "@ForAll @LongRange(min = 1L, max = 1000L) long " + varName;
            case "double" -> "@ForAll @DoubleRange(min = 1.0, max = 1000.0) double " + varName;
            case "boolean" -> "@ForAll boolean " + varName;
            default -> "@ForAll @StringLength(min = 1, max = 30) @AlphaChars String " + varName;
        };
    }

    private String sanitizeIdentifier(String value, boolean allowDots) {
        String pattern = allowDots ? "[^A-Za-z0-9_.]" : "[^A-Za-z0-9_]";
        return value == null ? "Generated" : value.replaceAll(pattern, "");
    }
}
