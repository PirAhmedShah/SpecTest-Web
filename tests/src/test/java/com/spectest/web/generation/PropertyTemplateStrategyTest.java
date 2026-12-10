package com.spectest.web.generation;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.spectest.web.parser.JavaAstInventoryService;
import com.spectest.web.persistence.Invariant;
import com.spectest.web.persistence.Requirement;
import com.spectest.web.service.ValidationException;
import java.util.List;
import org.junit.jupiter.api.Test;

class PropertyTemplateStrategyTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final NonNullReturnStrategy nonNullStrategy = new NonNullReturnStrategy(objectMapper);
    private final NumericRangeStrategy numericRangeStrategy = new NumericRangeStrategy(objectMapper);
    private final ExceptionOnInvalidInputStrategy exceptionStrategy = new ExceptionOnInvalidInputStrategy(objectMapper);

    private Requirement req(String cls, String sig) {
        Requirement r = new Requirement();
        r.setExternalKey("REQ-001");
        r.setTitle("Test");
        r.setStatement("Test statement");
        r.setTargetClass(cls);
        r.setTargetMethod(sig);
        return r;
    }

    private Invariant inv(Invariant.PropertyType type, String configJson) {
        Invariant i = new Invariant();
        i.setPropertyType(type);
        i.setConfigJson(configJson);
        i.setRationale("Test rationale");
        return i;
    }

    @Test
    void nonNullReturnRejectsPrimitiveAndGeneratesForString() {
        JavaAstInventoryService.MethodSignature intMethod = new JavaAstInventoryService.MethodSignature(
            "com.demo.Calc", "add", "add(int, int)", "int",
            List.of(new JavaAstInventoryService.ParamInfo("a", "int"),
                new JavaAstInventoryService.ParamInfo("b", "int")),
            false, true);
        assertThrows(ValidationException.class, () -> nonNullStrategy.validateConfig("{}", intMethod));

        JavaAstInventoryService.MethodSignature strMethod = new JavaAstInventoryService.MethodSignature(
            "com.demo.Formatter", "format", "format(String, int)", "String",
            List.of(new JavaAstInventoryService.ParamInfo("label", "String"),
                new JavaAstInventoryService.ParamInfo("count", "int")),
            false, true);
        String source = nonNullStrategy.generateTestClassSource(new GeneratedTestContext(
            req("com.demo.Formatter", "format(String, int)"),
            inv(Invariant.PropertyType.NON_NULL_RETURN, "{\"minLength\": 1, \"maxLength\": 20}"),
            strMethod,
            50,
            "com.spectest.generated",
            "Req001Inv1Test"
        ));
        assertTrue(source.contains("@Property(tries = 50)"));
        assertTrue(source.contains("Assertions.assertNotNull(result"));
    }

    @Test
    void numericRangeValidatesBoundsAndGeneratesRangeAssertions() {
        JavaAstInventoryService.MethodSignature method = new JavaAstInventoryService.MethodSignature(
            "com.demo.Calc", "calculateDiscount", "calculateDiscount(int, int)", "int",
            List.of(new JavaAstInventoryService.ParamInfo("price", "int"),
                new JavaAstInventoryService.ParamInfo("percent", "int")),
            false, true);

        assertThrows(ValidationException.class,
            () -> numericRangeStrategy.validateConfig("{\"min\": 100, \"max\": 10}", method));

        String source = numericRangeStrategy.generateTestClassSource(new GeneratedTestContext(
            req("com.demo.Calc", "calculateDiscount(int, int)"),
            inv(Invariant.PropertyType.NUMERIC_RANGE, "{\"min\": 0, \"max\": 1000, \"paramMin\": 1, \"paramMax\": 100}"),
            method,
            120,
            "com.spectest.generated",
            "Req001Inv2Test"
        ));
        assertTrue(source.contains("@Property(tries = 120)"));
        assertTrue(source.contains("@IntRange(min = 1, max = 100)"));
        assertTrue(source.contains("result >= 0 && result <= 1000"));
    }

    @Test
    void exceptionStrategyHandlesMultiParamSelectionAndRejectsInjectionOrMismatch() {
        JavaAstInventoryService.MethodSignature mixedMethod = new JavaAstInventoryService.MethodSignature(
            "com.demo.Billing", "applyCoupon", "applyCoupon(String, int, boolean)", "double",
            List.of(
                new JavaAstInventoryService.ParamInfo("code", "String"),
                new JavaAstInventoryService.ParamInfo("amount", "int"),
                new JavaAstInventoryService.ParamInfo("vip", "boolean")
            ),
            true, false);

        assertThrows(ValidationException.class, () -> exceptionStrategy.validateConfig(
            "{\"exceptionClass\": \"RuntimeException; System.exit(0)\", \"invalidMode\": \"NEGATIVE\"}",
            mixedMethod));
        assertThrows(ValidationException.class, () -> exceptionStrategy.validateConfig(
            "{\"exceptionClass\": \"IllegalArgumentException\", \"invalidMode\": \"NEGATIVE\", \"targetParamIndex\": 0}",
            mixedMethod));
        assertThrows(ValidationException.class, () -> exceptionStrategy.validateConfig(
            "{\"exceptionClass\": \"IllegalArgumentException\", \"invalidMode\": \"NEGATIVE\", \"targetParamName\": \"unknown\"}",
            mixedMethod));
        assertThrows(ValidationException.class, () -> exceptionStrategy.validateConfig(
            "{\"exceptionClass\": \"IllegalArgumentException\", \"invalidMode\": \"NEGATIVE\", \"targetParamIndex\": 5}",
            mixedMethod));

        String sourceByName = exceptionStrategy.generateTestClassSource(new GeneratedTestContext(
            req("com.demo.Billing", "applyCoupon(String, int, boolean)"),
            inv(Invariant.PropertyType.EXCEPTION_ON_INVALID_INPUT,
                "{\"exceptionClass\": \"IllegalArgumentException\", \"invalidMode\": \"NEGATIVE\", \"targetParamName\": \"amount\"}"),
            mixedMethod,
            80,
            "com.spectest.generated",
            "Req001Inv3Test"
        ));
        assertTrue(sourceByName.contains("Billing.applyCoupon(p0, p1, p2)"));
        assertTrue(sourceByName.contains("@IntRange(min = -10000, max = -1) int p1"));
        assertTrue(sourceByName.contains("@AlphaChars String p0"));
        assertTrue(sourceByName.contains("Assertions.assertThrows(IllegalArgumentException.class"));

        String sourceNullOrBlank = exceptionStrategy.generateTestClassSource(new GeneratedTestContext(
            req("com.demo.Billing", "applyCoupon(String, int, boolean)"),
            inv(Invariant.PropertyType.EXCEPTION_ON_INVALID_INPUT,
                "{\"exceptionClass\": \"IllegalArgumentException\", \"invalidMode\": \"NULL_OR_BLANK\", \"targetParamIndex\": 0}"),
            mixedMethod,
            40,
            "com.spectest.generated",
            "Req001Inv4Test"
        ));
        assertTrue(sourceNullOrBlank.contains("blankOrNullStrings"));
        assertTrue(sourceNullOrBlank.contains("@IntRange(min = 1, max = 1000) int p1"));
    }
}
