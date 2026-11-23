package com.spectest.web.importer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.spectest.web.service.ValidationException;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Characterisation + fault tests for the salvaged legacy ZIP extractor. */
class LegacyZipExtractorCharacterizationTest {

    @TempDir
    Path tmp;

    private byte[] zip(String... nameContentPairs) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(bos)) {
            for (int i = 0; i < nameContentPairs.length; i += 2) {
                zos.putNextEntry(new ZipEntry(nameContentPairs[i]));
                zos.write(nameContentPairs[i + 1].getBytes(StandardCharsets.UTF_8));
                zos.closeEntry();
            }
        }
        return bos.toByteArray();
    }

    @Test
    void extractsFilesAndNestedDirectories() throws Exception {
        var ex = new LegacyZipExtractor(1_000_000, 100);
        var summary = ex.extract(new ByteArrayInputStream(zip("pom.xml", "<project/>", "src/A.java", "class A{}")), tmp);
        assertEquals(2, summary.entryCount());
        assertTrue(Files.exists(tmp.resolve("src/A.java")));
        assertEquals("<project/>", Files.readString(tmp.resolve("pom.xml")));
    }

    @Test
    void blocksZipSlip() throws Exception {
        var ex = new LegacyZipExtractor(1_000_000, 100);
        assertThrows(ValidationException.class,
            () -> ex.extract(new ByteArrayInputStream(zip("../evil.txt", "x")), tmp.resolve("out")));
    }

    @Test
    void enforcesEntryLimit() throws Exception {
        var ex = new LegacyZipExtractor(1_000_000, 1);
        assertThrows(ValidationException.class,
            () -> ex.extract(new ByteArrayInputStream(zip("a", "1", "b", "2")), tmp));
    }

    @Test
    void enforcesExtractedSizeLimit() throws Exception {
        var ex = new LegacyZipExtractor(5, 10);
        assertThrows(ValidationException.class,
            () -> ex.extract(new ByteArrayInputStream(zip("a", "0123456789")), tmp));
    }
}
