package com.spectest.web.importer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.spectest.web.service.ValidationException;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SafeZipImportServiceTest {

    @TempDir
    Path tempDir;

    private byte[] buildZip(String... entries) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(bos)) {
            for (int i = 0; i < entries.length; i += 2) {
                zos.putNextEntry(new ZipEntry(entries[i]));
                zos.write(entries[i + 1].getBytes(StandardCharsets.UTF_8));
                zos.closeEntry();
            }
        }
        return bos.toByteArray();
    }

    @Test
    void importsSingleModuleMavenProjectAndComputesSha256() throws Exception {
        SafeZipImportService service = new SafeZipImportService(tempDir.toString(), 1_000_000, 1_000_000, 100);
        byte[] zipBytes = buildZip(
            "demo/pom.xml", "<project/>",
            "demo/src/main/java/App.java", "public class App {}"
        );
        SafeZipImportService.ImportResult result = service.importProjectZip("demo-proj", zipBytes);
        assertEquals(64, result.sha256Hash().length());
        assertEquals(2, result.entryCount());
        assertTrue(Files.isRegularFile(Path.of(result.rootPath()).resolve("pom.xml")));
    }

    @Test
    void rejectsEmptyOrOversizedZip() {
        SafeZipImportService service = new SafeZipImportService(tempDir.toString(), 20, 1_000, 100);
        assertThrows(ValidationException.class, () -> service.importProjectZip("slug", new byte[0]));
        assertThrows(ValidationException.class, () -> service.importProjectZip("slug", new byte[50]));
    }

    @Test
    void rejectsMissingPomXml() throws Exception {
        SafeZipImportService service = new SafeZipImportService(tempDir.toString(), 1_000_000, 1_000_000, 100);
        byte[] zipBytes = buildZip("src/main/java/App.java", "public class App {}");
        assertThrows(ValidationException.class, () -> service.importProjectZip("no-pom", zipBytes));
    }

    @Test
    void rejectsZipSlipAndEntryLimit() throws Exception {
        SafeZipImportService service = new SafeZipImportService(tempDir.toString(), 1_000_000, 1_000_000, 1);
        byte[] zipSlip = buildZip("../evil.txt", "boom");
        assertThrows(ValidationException.class, () -> service.importProjectZip("evil", zipSlip));

        byte[] tooMany = buildZip("pom.xml", "<project/>", "README.md", "hi");
        assertThrows(ValidationException.class, () -> service.importProjectZip("many", tooMany));
    }
}
