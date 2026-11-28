package com.spectest.web.generation;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.spectest.web.parser.JavaAstInventoryService;
import com.spectest.web.persistence.Invariant;
import com.spectest.web.service.ValidationException;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class NumericRangeStrategy implements PropertyTemplateStrategy {

    private final ObjectMapper objectMapper;

    public NumericRangeStrategy(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public Invariant.PropertyType supportedType() {
        return Invariant.PropertyType.NUMERIC_RANGE;
    }

    @Override
    public void validateConfig(String configJson, JavaAstInventoryService.MethodSignature method) {
        if (method != null && !isNumericType(method.returnType())) {
            throw new ValidationException(
                "NUMERIC_RANGE requires a numeric return type (int, long, double), found: " + method.returnType());
        }
        JsonNode root = parseObject(configJson);
        JsonNode minNode = root.get("min");
        JsonNode maxNode = root.get("max");
        if (minNode == null || !minNode.isNumber() || maxNode == null || !maxNode.isNumber()) {
            throw new ValidationException("NUMERIC_RANGE requires numeric 'min' and 'max' fields in config_json.");
        }
        if (minNode.asDouble() > maxNode.asDouble()) {
            throw new ValidationException("NUMERIC_RANGE requires min <= max.");
        }
        JsonNode paramMin = root.get("paramMin");
        JsonNode paramMax = root.get("paramMax");
        if ((paramMin != null && !paramMin.isNumber()) || (paramMax != null && !paramMax.isNumber())) {
            throw new ValidationException("NUMERIC_RANGE 'paramMin' and 'paramMax' must be numbers.");
        }
        if (paramMin != null && paramMax != null && paramMin.asDouble() > paramMax.asDouble()) {
            throw new ValidationException("NUMERIC_RANGE requires paramMin <= paramMax.");
        }
    }

    @Override
    public String generateTestClassSource(GeneratedTestContext context) {
        validateConfig(context.invariant().getConfigJson(), context.method());
        JsonNode root = parseObject(context.invariant().getConfigJson());
        JavaAstInventoryService.MethodSignature method = context.method();

        String minLiteral = formatBoundLiteral(root.get("min"), method.returnType());
        String maxLiteral = formatBoundLiteral(root.get("max"), method.returnType());
        long paramMin = root.has("paramMin") ? root.get("paramMin").asLong() : -1000L;
        long paramMax = root.has("paramMax") ? root.get("paramMax").asLong() : 1000L;

        String fqcn = method.className();
        String simpleClass = fqcn.contains(".") ? fqcn.substring(fqcn.lastIndexOf('.') + 1) : fqcn;

        StringBuilder sb = new StringBuilder();
        sb.append("package ").append(context.generatedPackage()).append(";\n\n");
        if (fqcn.contains(".")) {
            sb.append("import ").append(fqcn).append(";\n");
        }
        sb.append("import net.jqwik.api.*;\n");
        sb.append("import net.jqwik.api.constraints.*;\n");
        sb.append("import org.junit.jupiter.api.Assertions;\n\n");
        sb.append("public class ").append(context.generatedClassName()).append(" {\n\n");
        sb.append("    @Property(tries = ").append(context.sampleCount()).append(")\n");
        sb.append("    void propertyHolds(");

        List<JavaAstInventoryService.ParamInfo> params = method.parameters();
        StringBuilder args = new StringBuilder();
        for (int i = 0; i < params.size(); i++) {
            JavaAstInventoryService.ParamInfo param = params.get(i);
            String varName = "p" + i;
            if (i > 0) {
                sb.append(", ");
                args.append(", ");
            }
            sb.append(formatParam(param.type(), varName, paramMin, paramMax));
            args.append(varName);
        }
        sb.append(") {\n");
        String targetCall = method.isStatic()
            ? simpleClass + "." + method.methodName() + "(" + args + ")"
            : "new " + simpleClass + "()." + method.methodName() + "(" + args + ")";
        sb.append("        ").append(method.returnType()).append(" result = ").append(targetCall).append(";\n");
        sb.append("        Assertions.assertTrue(result >= ").append(minLiteral)
            .append(" && result <= ").append(maxLiteral)
            .append(", \"Expected result within [").append(minLiteral).append(", ").append(maxLiteral)
            .append("] but got: \" + result);\n");
        sb.append("    }\n");
        sb.append("}\n");
        return sb.toString();
    }

    private String formatParam(String type, String varName, long paramMin, long paramMax) {
        return switch (type) {
            case "int" -> "@ForAll @IntRange(min = " + (int) paramMin + ", max = " + (int) paramMax + ") int " + varName;
            case "long" -> "@ForAll @LongRange(min = " + paramMin + "L, max = " + paramMax + "L) long " + varName;
            case "double" -> "@ForAll @DoubleRange(min = " + paramMin + ".0, max = " + paramMax + ".0) double " + varName;
            case "boolean" -> "@ForAll boolean " + varName;
            default -> "@ForAll @StringLength(min = 1, max = 30) @AlphaChars String " + varName;
        };
    }

    private String formatBoundLiteral(JsonNode node, String returnType) {
        return switch (returnType) {
            case "long" -> node.asLong() + "L";
            case "double" -> Double.toString(node.asDouble());
            default -> Integer.toString(node.asInt());
        };
    }

    private boolean isNumericType(String type) {
        return "int".equals(type) || "long".equals(type) || "double".equals(type);
    }

    private JsonNode parseObject(String configJson) {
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
}
