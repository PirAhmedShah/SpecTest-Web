package com.spectest.web.execution;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.spectest.web.persistence.TestResult;
import com.spectest.web.service.SandboxExecutionException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SurefireXmlParserTest {

    private final SurefireXmlParser parser = new SurefireXmlParser();

    @TempDir
    Path tempDir;

    @Test
    void parsesAllSurefireOutcomes() throws Exception {
        Path report = tempDir.resolve("TEST-com.spectest.SampleTest.xml");
        Files.writeString(report, """
            <?xml version="1.0" encoding="UTF-8"?>
            <testsuite name="com.spectest.SampleTest" tests="5" failures="1" errors="2" skipped="1">
                <testcase name="passes" classname="com.spectest.SampleTest" time="0.125"/>
                <testcase name="fails" classname="com.spectest.SampleTest" time="0.050">
                    <failure message="expected &gt;= 0" type="AssertionError">details</failure>
                </testcase>
                <testcase name="errors" classname="com.spectest.SampleTest" time="0.010">
                    <error message="boom" type="RuntimeException">trace</error>
                </testcase>
                <testcase name="timesOut" classname="com.spectest.SampleTest" time="1.000">
                    <error message="timed out waiting" type="java.util.concurrent.TimeoutException">trace</error>
                </testcase>
                <testcase name="skips" classname="com.spectest.SampleTest" time="0.000">
                    <skipped message="disabled"/>
                </testcase>
            </testsuite>
            """);

        List<SurefireXmlParser.ParsedTestResult> results = parser.parseReports(tempDir);
        assertEquals(5, results.size());
        assertEquals(TestResult.Outcome.PASSED, results.get(0).outcome());
        assertEquals(125L, results.get(0).durationMs());
        assertEquals(TestResult.Outcome.FAILED, results.get(1).outcome());
        assertEquals(TestResult.Outcome.ERROR, results.get(2).outcome());
        assertEquals(TestResult.Outcome.TIMED_OUT, results.get(3).outcome());
        assertEquals(TestResult.Outcome.SKIPPED, results.get(4).outcome());
    }

    @Test
    void blocksXxeDoctypeDeclaration() throws Exception {
        Path xxe = tempDir.resolve("TEST-evil.xml");
        Files.writeString(xxe, """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE foo [ <!ENTITY xxe SYSTEM "file:///etc/passwd"> ]>
            <testsuite name="evil"><testcase name="&xxe;" classname="evil" time="0.1"/></testsuite>
            """);

        assertThrows(SandboxExecutionException.class, () -> parser.parseReports(tempDir));
    }

    @Test
    void returnsEmptyWhenDirectoryMissing() {
        assertTrue(parser.parseReports(tempDir.resolve("missing")).isEmpty());
    }
}
