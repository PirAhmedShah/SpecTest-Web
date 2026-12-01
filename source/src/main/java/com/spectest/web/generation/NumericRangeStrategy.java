package com.spectest.web.generation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.spectest.web.parser.JavaAstInventoryService;
import com.spectest.web.persistence.Invariant;
import com.spectest.web.service.ValidationException;
import org.springframework.stereotype.Component;

@Component
public class NumericRangeStrategy extends AbstractPropertyStrategy {

    public NumericRangeStrategy(ObjectMapper objectMapper) {
        super(objectMapper);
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

        String targetCall = buildTargetCall(method);
        String body = "        " + method.returnType() + " result = " + targetCall + ";\n"
            + "        Assertions.assertTrue(result >= " + minLiteral
            + " && result <= " + maxLiteral
            + ", \"Expected result within [" + minLiteral + ", " + maxLiteral
            + "] but got: \" + result);\n";

        return renderPropertyTestClass(
            context,
            "",
            (idx, param) -> formatParam(param.type(), "p" + idx, paramMin, paramMax),
            body
        );
    }

    private String formatParam(String type, String varName, long paramMin, long paramMax) {
        return switch (type) {
            case "int" -> "@ForAll @IntRange(min = " + (int) paramMin + ", max = " + (int) paramMax + ") int " + varName;
            case "long" -> "@ForAll @LongRange(min = " + paramMin + "L, max = " + paramMax + "L) long " + varName;
            case "double" -> "@ForAll @DoubleRange(min = " + paramMin + ".0, max = " + paramMax + ".0) double " + varName;
            case "boolean" -> "@ForAll boolean " + varName;
            default -> formatValidParam(type, varName);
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
}
