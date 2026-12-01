package com.spectest.web.generation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.spectest.web.parser.JavaAstInventoryService;
import com.spectest.web.persistence.Invariant;
import com.spectest.web.service.ValidationException;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class ExceptionOnInvalidInputStrategy extends AbstractPropertyStrategy {

    private static final Pattern SAFE_EXCEPTION_PATTERN = Pattern.compile(
        "^(IllegalArgumentException|IllegalStateException|NullPointerException|"
            + "ArithmeticException|IndexOutOfBoundsException|UnsupportedOperationException|"
            + "java\\.lang\\.[A-Z][A-Za-z0-9_]*|java\\.util\\.[A-Z][A-Za-z0-9_]*)$"
    );

    private static final Set<String> VALID_MODES = Set.of("NEGATIVE", "ZERO_OR_NEGATIVE", "NULL_OR_BLANK", "RANGE");

    public ExceptionOnInvalidInputStrategy(ObjectMapper objectMapper) {
        super(objectMapper);
    }

    @Override
    public Invariant.PropertyType supportedType() {
        return Invariant.PropertyType.EXCEPTION_ON_INVALID_INPUT;
    }

    @Override
    public void validateConfig(String configJson, JavaAstInventoryService.MethodSignature method) {
        JsonNode root = parseObject(configJson);
        String exceptionClass = getRequiredText(root, "exceptionClass");
        if (!SAFE_EXCEPTION_PATTERN.matcher(exceptionClass).matches()) {
            throw new ValidationException("Unsupported or unsafe exceptionClass: " + exceptionClass);
        }

        String invalidMode = resolveInvalidMode(root);
        if (!VALID_MODES.contains(invalidMode)) {
            throw new ValidationException("Unsupported invalidMode: " + invalidMode);
        }
        if ("RANGE".equals(invalidMode)) {
            JsonNode minNode = root.get("paramMin");
            JsonNode maxNode = root.get("paramMax");
            if (minNode == null || !minNode.isNumber() || maxNode == null || !maxNode.isNumber()) {
                throw new ValidationException("RANGE invalidMode requires numeric paramMin and paramMax.");
            }
            if (minNode.asDouble() > maxNode.asDouble()) {
                throw new ValidationException("paramMin must be <= paramMax.");
            }
        }

        if (method != null) {
            if (method.parameters().isEmpty()) {
                throw new ValidationException("EXCEPTION_ON_INVALID_INPUT requires a method with at least one parameter.");
            }
            int targetIdx = resolveTargetParamIndex(root, method);
            String targetType = method.parameters().get(targetIdx).type();
            validateModeCompatibility(invalidMode, targetType);
        }
    }

    @Override
    public String generateTestClassSource(GeneratedTestContext context) {
        validateConfig(context.invariant().getConfigJson(), context.method());
        JsonNode root = parseObject(context.invariant().getConfigJson());
        String exceptionClass = getRequiredText(root, "exceptionClass");
        String invalidMode = resolveInvalidMode(root);
        JavaAstInventoryService.MethodSignature method = context.method();
        int targetIdx = resolveTargetParamIndex(root, method);

        String extraBody = "NULL_OR_BLANK".equals(invalidMode)
            ? "    @Provide\n"
                + "    Arbitrary<String> blankOrNullStrings() {\n"
                + "        return Arbitraries.of(null, \"\", \" \", \"\\t\", \"   \");\n"
                + "    }\n\n"
            : "";

        String targetCall = buildTargetCall(method);
        String body = "        Assertions.assertThrows(" + exceptionClass
            + ".class, () -> " + targetCall + ");\n";

        return renderPropertyTestClass(
            context,
            extraBody,
            (idx, param) -> idx == targetIdx
                ? formatInvalidParam(param.type(), "p" + idx, invalidMode, root)
                : formatValidParam(param.type(), "p" + idx),
            body
        );
    }

    private int resolveTargetParamIndex(JsonNode root, JavaAstInventoryService.MethodSignature method) {
        List<JavaAstInventoryService.ParamInfo> params = method.parameters();
        JsonNode nameNode = root.get("targetParamName");
        if (nameNode != null && !nameNode.isNull()) {
            if (!nameNode.isTextual() || nameNode.asText().isBlank()) {
                throw new ValidationException("targetParamName must be a non-blank string.");
            }
            String targetName = nameNode.asText().trim();
            for (int i = 0; i < params.size(); i++) {
                if (targetName.equals(params.get(i).name())) {
                    return i;
                }
            }
            throw new ValidationException("Unknown targetParamName: " + targetName);
        }
        JsonNode idxNode = root.get("targetParamIndex");
        if (idxNode != null && !idxNode.isNull()) {
            if (!idxNode.isIntegralNumber()) {
                throw new ValidationException("targetParamIndex must be an integer.");
            }
            int idx = idxNode.asInt();
            if (idx < 0 || idx >= params.size()) {
                throw new ValidationException("targetParamIndex out of bounds: " + idx);
            }
            return idx;
        }
        return 0;
    }

    private String resolveInvalidMode(JsonNode root) {
        JsonNode modeNode = root.get("invalidMode");
        if (modeNode != null && !modeNode.isNull()) {
            if (!modeNode.isTextual() || modeNode.asText().isBlank()) {
                throw new ValidationException("invalidMode must be a non-blank string.");
            }
            return modeNode.asText().trim().toUpperCase();
        }
        if (root.has("paramMin") || root.has("paramMax")) {
            return "RANGE";
        }
        throw new ValidationException("EXCEPTION_ON_INVALID_INPUT requires 'invalidMode' or 'paramMin'/'paramMax'.");
    }

    private void validateModeCompatibility(String invalidMode, String paramType) {
        if ("NULL_OR_BLANK".equals(invalidMode)) {
            if (!"String".equals(paramType) && !"java.lang.String".equals(paramType)) {
                throw new ValidationException("NULL_OR_BLANK mode requires a String target parameter, found: " + paramType);
            }
        } else if (!"int".equals(paramType) && !"long".equals(paramType) && !"double".equals(paramType)) {
            throw new ValidationException(invalidMode + " mode requires a numeric target parameter, found: " + paramType);
        }
    }

    private String formatInvalidParam(String type, String varName, String invalidMode, JsonNode root) {
        if ("NULL_OR_BLANK".equals(invalidMode)) {
            return "@ForAll(\"blankOrNullStrings\") String " + varName;
        }
        if ("RANGE".equals(invalidMode)) {
            JsonNode minNode = root.get("paramMin");
            JsonNode maxNode = root.get("paramMax");
            return switch (type) {
                case "long" -> "@ForAll @LongRange(min = " + minNode.asLong() + "L, max = " + maxNode.asLong() + "L) long " + varName;
                case "double" -> "@ForAll @DoubleRange(min = " + minNode.asDouble() + ", max = "
                    + maxNode.asDouble() + ") double " + varName;
                default -> "@ForAll @IntRange(min = " + minNode.asInt() + ", max = " + maxNode.asInt() + ") int " + varName;
            };
        }
        if ("ZERO_OR_NEGATIVE".equals(invalidMode)) {
            return switch (type) {
                case "long" -> "@ForAll @LongRange(min = -10000L, max = 0L) long " + varName;
                case "double" -> "@ForAll @DoubleRange(min = -10000.0, max = 0.0) double " + varName;
                default -> "@ForAll @IntRange(min = -10000, max = 0) int " + varName;
            };
        }
        return switch (type) {
            case "long" -> "@ForAll @LongRange(min = -10000L, max = -1L) long " + varName;
            case "double" -> "@ForAll @DoubleRange(min = -10000.0, max = -0.01) double " + varName;
            default -> "@ForAll @IntRange(min = -10000, max = -1) int " + varName;
        };
    }

    private String getRequiredText(JsonNode root, String field) {
        JsonNode node = root.get(field);
        if (node == null || !node.isTextual() || node.asText().isBlank()) {
            throw new ValidationException("Field '" + field + "' is required.");
        }
        return node.asText().trim();
    }
}
