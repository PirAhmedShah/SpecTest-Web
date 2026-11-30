package com.spectest.web.importer;

import com.spectest.web.service.SpecTestException;
import com.spectest.web.service.ValidationException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Validates and imports a single-module Java 21 Maven project ZIP into a workspace snapshot
 * with SHA-256 hashing (FR-03).
 */
@Service
public class SafeZipImportService {

    private static final Logger log = LoggerFactory.getLogger(SafeZipImportService.class);

    private final Path workspacesDir;
    private final long maxZipBytes;
    private final LegacyZipExtractor extractor;

    public SafeZipImportService(
            @Value("${spectest.storage.workspaces-dir:./data/workspaces}") String workspacesDir,
            @Value("${spectest.storage.max-zip-bytes:26214400}") long maxZipBytes,
            @Value("${spectest.storage.max-extracted-bytes:104857600}") long maxExtractedBytes,
            @Value("${spectest.storage.max-zip-entries:2000}") int maxZipEntries) {
        this.workspacesDir = Path.of(workspacesDir).toAbsolutePath().normalize();
        this.maxZipBytes = maxZipBytes;
        this.extractor = new LegacyZipExtractor(maxExtractedBytes, maxZipEntries);
    }

    public ImportResult importProjectZip(String workspaceSlug, byte[] zipBytes) {
        validateRawArchive(zipBytes);

        String safeSlug = slugifyWorkspaceName(workspaceSlug);
        String sha256 = computeSha256(zipBytes);
        Path targetDir = workspacesDir.resolve(safeSlug + "-" + sha256.substring(0, 12)).normalize();
        if (!targetDir.startsWith(workspacesDir)) {
            throw new ValidationException("Invalid workspace target directory.");
        }

        try {
            LegacyZipExtractor.ExtractionSummary summary =
                extractor.extract(new ByteArrayInputStream(zipBytes), targetDir);
            Path projectRoot = locateMavenRoot(summary.rootDirectory());
            log.info("Imported Maven workspace slug={} entries={} bytes={} sha256={}",
                safeSlug, summary.entryCount(), summary.totalBytes(), sha256);
            return new ImportResult(projectRoot.toString(), sha256, summary.entryCount());
        } catch (ValidationException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new SpecTestException("ZIP_IMPORT_ERROR", "Failed to extract uploaded ZIP archive.", ex);
        }
    }

    void validateRawArchive(byte[] zipBytes) {
        if (zipBytes == null || zipBytes.length == 0) {
            throw new ValidationException("Uploaded ZIP file is empty.");
        }
        if (zipBytes.length > maxZipBytes) {
            throw new ValidationException("ZIP file exceeds maximum allowed size of 25 MB.");
        }
    }

    String slugifyWorkspaceName(String rawName) {
        if (rawName == null || rawName.isBlank()) {
            return "workspace";
        }
        String slug = rawName.trim()
            .toLowerCase(Locale.ROOT)
            .replaceAll("[^a-z0-9]+", "-")
            .replaceAll("^-+|-+$", "");
        return slug.isEmpty() ? "workspace" : slug;
    }

    /**
     * Locates pom.xml either at the root or inside a single top-level directory.
     */
    private Path locateMavenRoot(Path extractedRoot) throws IOException {
        if (Files.isRegularFile(extractedRoot.resolve("pom.xml"))) {
            return extractedRoot;
        }
        try (var stream = Files.list(extractedRoot)) {
            var subDirs = stream.filter(Files::isDirectory).toList();
            if (subDirs.size() == 1 && Files.isRegularFile(subDirs.get(0).resolve("pom.xml"))) {
                return subDirs.get(0);
            }
        }
        throw new ValidationException("Uploaded ZIP must contain a single-module Maven project with pom.xml.");
    }

    public String computeSha256(byte[] bytes) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(bytes));
        } catch (NoSuchAlgorithmException ex) {
            throw new SpecTestException("HASH_ERROR", "SHA-256 algorithm unavailable.", ex);
        }
    }

    public record ImportResult(String rootPath, String sha256Hash, int entryCount) {
    }
}
