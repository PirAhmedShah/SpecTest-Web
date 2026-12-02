package com.spectest.web.execution;

import com.spectest.web.persistence.TestResult;
import com.spectest.web.service.SandboxExecutionException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/**
 * XXE-hardened parser for Maven Surefire XML reports (target/surefire-reports/TEST-*.xml).
 */
@Component
public class SurefireXmlParser {

    private static final int MAX_TEST_NAME_LENGTH = 300;

    public List<ParsedTestResult> parseReports(Path surefireReportsDir) {
        if (surefireReportsDir == null || !Files.isDirectory(surefireReportsDir)) {
            return List.of();
        }
        List<Path> xmlFiles = listReportFiles(surefireReportsDir);
        if (xmlFiles.isEmpty()) {
            return List.of();
        }

        try {
            DocumentBuilder builder = createSecureDocumentBuilder();
            List<ParsedTestResult> results = new ArrayList<>();
            for (Path xmlFile : xmlFiles) {
                Document doc = builder.parse(xmlFile.toFile());
                NodeList testCases = doc.getElementsByTagName("testcase");
                for (int i = 0; i < testCases.getLength(); i++) {
                    results.add(classifyTestCase((Element) testCases.item(i)));
                }
            }
            return results;
        } catch (ParserConfigurationException | SAXException | IOException ex) {
            throw new SandboxExecutionException("Failed to parse Surefire XML report safely.", ex);
        }
    }

    private List<Path> listReportFiles(Path surefireReportsDir) {
        try (var stream = Files.list(surefireReportsDir)) {
            return stream
                .filter(Files::isRegularFile)
                .filter(p -> {
                    String name = p.getFileName().toString();
                    return name.startsWith("TEST-") && name.endsWith(".xml");
                })
                .sorted(Comparator.comparing(Path::toString))
                .toList();
        } catch (IOException ex) {
            throw new SandboxExecutionException("Failed to list Surefire report files.", ex);
        }
    }

    DocumentBuilder createSecureDocumentBuilder() throws ParserConfigurationException {
        DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
        dbf.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        dbf.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        dbf.setXIncludeAware(false);
        dbf.setExpandEntityReferences(false);
        return dbf.newDocumentBuilder();
    }

    ParsedTestResult classifyTestCase(Element tc) {
        String className = tc.getAttribute("classname");
        String name = tc.getAttribute("name");
        String fullName = (className == null || className.isBlank()) ? name : className + "#" + name;
        if (fullName.length() > MAX_TEST_NAME_LENGTH) {
            fullName = fullName.substring(0, MAX_TEST_NAME_LENGTH);
        }
        long durationMs = parseDurationMs(tc.getAttribute("time"));

        Element skipped = firstChildElement(tc, "skipped");
        if (skipped != null) {
            return new ParsedTestResult(fullName, TestResult.Outcome.SKIPPED, durationMs, extractDetail(skipped));
        }
        Element failure = firstChildElement(tc, "failure");
        if (failure != null) {
            return new ParsedTestResult(fullName, TestResult.Outcome.FAILED, durationMs, extractDetail(failure));
        }
        Element error = firstChildElement(tc, "error");
        if (error != null) {
            String detail = extractDetail(error);
            String type = error.getAttribute("type");
            boolean isTimeout = (type != null && type.toLowerCase(Locale.ROOT).contains("timeout"))
                || (detail != null && detail.toLowerCase(Locale.ROOT).contains("timed out"));
            TestResult.Outcome outcome = isTimeout ? TestResult.Outcome.TIMED_OUT : TestResult.Outcome.ERROR;
            return new ParsedTestResult(fullName, outcome, durationMs, detail);
        }
        return new ParsedTestResult(fullName, TestResult.Outcome.PASSED, durationMs, null);
    }

    private Element firstChildElement(Element parent, String tagName) {
        NodeList nodes = parent.getElementsByTagName(tagName);
        if (nodes.getLength() == 0) {
            return null;
        }
        return (Element) nodes.item(0);
    }

    private String extractDetail(Element element) {
        String message = element.getAttribute("message");
        if (message != null && !message.isBlank()) {
            return message.trim();
        }
        String text = element.getTextContent();
        if (text != null && !text.isBlank()) {
            return text.trim();
        }
        return null;
    }

    private long parseDurationMs(String timeAttr) {
        if (timeAttr == null || timeAttr.isBlank()) {
            return 0L;
        }
        try {
            return Math.max(0L, Math.round(Double.parseDouble(timeAttr.trim()) * 1000.0));
        } catch (NumberFormatException ex) {
            return 0L;
        }
    }

    public record ParsedTestResult(
        String testName,
        TestResult.Outcome outcome,
        long durationMs,
        String failureMessage
    ) {
    }
}
