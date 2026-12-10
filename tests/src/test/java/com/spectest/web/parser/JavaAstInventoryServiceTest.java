package com.spectest.web.parser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.spectest.web.service.AstParseException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JavaAstInventoryServiceTest {

    private final JavaAstInventoryService service = new JavaAstInventoryService();

    @TempDir
    Path tempDir;

    @Test
    void scansEligibleClassesAndMethodsAndNormalizesString() throws Exception {
        Path pkg = tempDir.resolve("src/main/java/com/demo");
        Files.createDirectories(pkg);
        Files.writeString(pkg.resolve("Calculator.java"), """
            package com.demo;
            public class Calculator {
                public int calculateDiscount(int price, int percent) { return price; }
                public java.lang.String formatLabel(java.lang.String prefix, boolean active) { return prefix; }
                private int hidden(int x) { return x; }
                public int[] unsupportedArray(int x) { return new int[0]; }
            }
            """);
        Files.writeString(pkg.resolve("StaticUtils.java"), """
            package com.demo;
            public class StaticUtils {
                private StaticUtils() {}
                public static double clamp(double val, double max) { return Math.min(val, max); }
                public int instanceMethodNotEligible(int x) { return x; }
            }
            """);
        Files.writeString(pkg.resolve("HelperInterface.java"), """
            package com.demo;
            public interface HelperInterface {
                int compute(int x);
            }
            """);

        JavaAstInventoryService.InventoryResult result = service.scanProject(tempDir);
        assertEquals(3, result.totalFilesScanned());
        assertEquals(2, result.classes().size());

        JavaAstInventoryService.ClassInventory calc = result.classes().stream()
            .filter(c -> c.simpleName().equals("Calculator"))
            .findFirst().orElseThrow();
        assertEquals("com.demo.Calculator", calc.fullyQualifiedName());
        assertEquals(2, calc.eligibleMethods().size());
        assertEquals("calculateDiscount(int, int)", calc.eligibleMethods().get(0).signatureDisplay());
        assertEquals("formatLabel(String, boolean)", calc.eligibleMethods().get(1).signatureDisplay());
        assertEquals("String", calc.eligibleMethods().get(1).returnType());

        JavaAstInventoryService.ClassInventory utils = result.classes().stream()
            .filter(c -> c.simpleName().equals("StaticUtils"))
            .findFirst().orElseThrow();
        assertEquals(1, utils.eligibleMethods().size());
        assertTrue(utils.eligibleMethods().get(0).isStatic());
        assertFalse(utils.eligibleMethods().get(0).hasNoArgConstructor());
    }

    @Test
    void throwsAstParseExceptionOnSyntaxErrorWithRelativePath() throws Exception {
        Path pkg = tempDir.resolve("src/main/java/com/demo");
        Files.createDirectories(pkg);
        Files.writeString(pkg.resolve("Broken.java"), """
            package com.demo;
            public class Broken {
                public int bad( {
            }
            """);

        AstParseException ex = assertThrows(AstParseException.class, () -> service.scanProject(tempDir));
        assertTrue(ex.getMessage().contains("src/main/java/com/demo/Broken.java"));
    }

    @Test
    void throwsAstParseExceptionWhenSrcMainJavaMissing() {
        assertThrows(AstParseException.class, () -> service.scanProject(tempDir));
    }
}
