package com.spectest.web.generation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.spectest.web.parser.JavaAstInventoryService;
import com.spectest.web.persistence.Invariant;
import com.spectest.web.service.ValidationException;
import org.springframework.stereotype.Component;

@Component
public class NonNullReturnStrategy extends AbstractPropertyStrategy {

    public NonNullReturnStrategy(ObjectMapper objectMapper) {
        super(objectMapper);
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
        String targetCall = buildTargetCall(method);
        String body = "        String result = " + targetCall + ";\n"
            + "        Assertions.assertNotNull(result, \"Expected non-null return for "
            + method.methodName() + "\");\n";

        return renderPropertyTestClass(
            context,
            "",
            (idx, param) -> formatParam(param.type(), "p" + idx, minLength, maxLength, minInt, maxInt),
            body
        );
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
