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
public class NonNullReturnStrategy implements PropertyTemplateStrategy {

    private final ObjectMapper objectMapper;

    public NonNullReturnStrategy(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public Invariant.PropertyType supportedType() {
        return Invariant.PropertyType.NON_NULL_RETURN;
    }

    @Override
    public void validateConfig(String configJson, JavaAstInventoryService.MethodSignature method) {
        if (method != null && !"String".equals(method.returnType()) && !"java.lang.String".equals(method.returnType())) {
            throw new ValidationException(
                "NON_NULL_RETURN requires a non-primitive String return type, found: " + method.returnType());
        }
        JsonNode root = parseObject(configJson);
        int minLength = getOptionalInt(root, "minLength", 0);
        int maxLength = getOptionalInt(root, "maxLength", 50);
        if (minLength < 0 || minLength > maxLength) {
            throw new ValidationException("NON_NULL_RETURN requires 0 <= minLength <= maxLength.");
        }
        int minInt = getOptionalInt(root, "minInt", -1000);
        int maxInt = getOptionalInt(root, "maxInt", 1000);
        if (minInt > maxInt) {
            throw new ValidationException("NON_NULL_RETURN requires minInt <= maxInt.");
        }
    }

    @Override
    public String generateTestClassSource(GeneratedTestContext context) {
        validateConfig(context.invariant().getConfigJson(), context.method());
        JsonNode root = parseObject(context.invariant().getConfigJson());
        int minLength = getOptionalInt(root, "minLength", 0);
        int maxLength = getOptionalInt(root, "maxLength", 50);
        int minInt = getOptionalInt(root, "minInt", -1000);
        int maxInt = getOptionalInt(root, "maxInt", 1000);

        JavaAstInventoryService.MethodSignature method = context.method();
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
            sb.append(formatParam(param.type(), varName, minLength, maxLength, minInt, maxInt));
            args.append(varName);
        }
        sb.append(") {\n");
        String targetCall = method.isStatic()
            ? simpleClass + "." + method.methodName() + "(" + args + ")"
            : "new " + simpleClass + "()." + method.methodName() + "(" + args + ")";
        sb.append("        String result = ").append(targetCall).append(";\n");
        sb.append("        Assertions.assertNotNull(result, \"Expected non-null return for ")
            .append(method.methodName()).append("\");\n");
        sb.append("    }\n");
        sb.append("}\n");
        return sb.toString();
    }

    private String formatParam(String type, String varName, int minLen, int maxLen, int minInt, int maxInt) {
        return switch (type) {
            case "int" -> "@ForAll @IntRange(min = " + minInt + ", max = " + maxInt + ") int " + varName;
            case "long" -> "@ForAll @LongRange(min = " + minInt + "L, max = " + maxInt + "L) long " + varName;
            case "double" -> "@ForAll @DoubleRange(min = " + minInt + ".0, max = " + maxInt + ".0) double " + varName;
            case "boolean" -> "@ForAll boolean " + varName;
            default -> "@ForAll @StringLength(min = " + minLen + ", max = " + maxLen + ") String " + varName;
        };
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

    private int getOptionalInt(JsonNode root, String field, int defaultVal) {
        JsonNode node = root.get(field);
        if (node == null || node.isNull()) {
            return defaultVal;
        }
        if (!node.isIntegralNumber()) {
            throw new ValidationException("Field '" + field + "' must be an integer.");
        }
        return node.asInt();
    }
}
